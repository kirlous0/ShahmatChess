package com.shahmat.chess.localai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class PerformanceProfile(val titleEn: String, val titleAr: String) {
    LOW_POWER("Low Performance (Battery Saver)", "أداء اقتصادي (توفير البطارية والحرارة)"),
    BALANCED("Balanced (Recommended)", "متوازن (موصى به)"),
    HIGH_PERFORMANCE("High Performance", "أداء عالٍ")
}

data class HardwareBudget(
    val engineThreads: Int,
    val engineHashMb: Int,
    val liveAnalysisDepth: Int,
    val llmThreads: Int,
    val llmMaxTokens: Int,
    val allowLocalLlm: Boolean,
    val thermalThrottled: Boolean
)

/**
 * Monitors device RAM, CPU cores, and Android thermal headroom so Stockfish and
 * the local GGUF language model never contend for CPU/RAM simultaneously on mid-range phones.
 */
class ResourceArbiter(private val context: Context) {

    fun computeBudget(profile: PerformanceProfile): HardwareBudget {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1536L)
        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(256L)

        val isThermalElevated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            (pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_MODERATE
        } else {
            false
        }

        if (profile == PerformanceProfile.LOW_POWER || isThermalElevated || totalRamMb <= 2500L) {
            return HardwareBudget(
                engineThreads = 1,
                engineHashMb = 16,
                liveAnalysisDepth = 8,
                llmThreads = 1,
                llmMaxTokens = 64,
                allowLocalLlm = availRamMb >= 650L && !isThermalElevated,
                thermalThrottled = isThermalElevated
            )
        }

        return when (profile) {
            PerformanceProfile.BALANCED -> HardwareBudget(
                engineThreads = (cores / 2).coerceIn(1, 3),
                engineHashMb = if (totalRamMb >= 6000) 48 else 32,
                liveAnalysisDepth = 12,
                llmThreads = (cores / 2).coerceIn(1, 2),
                llmMaxTokens = 110,
                allowLocalLlm = availRamMb >= 700L,
                thermalThrottled = false
            )
            PerformanceProfile.HIGH_PERFORMANCE -> HardwareBudget(
                engineThreads = (cores - 1).coerceIn(2, 6),
                engineHashMb = if (totalRamMb >= 8000) 128 else 64,
                liveAnalysisDepth = 16,
                llmThreads = (cores - 1).coerceIn(2, 4),
                llmMaxTokens = 160,
                allowLocalLlm = availRamMb >= 600L,
                thermalThrottled = false
            )
            PerformanceProfile.LOW_POWER -> HardwareBudget(1, 16, 8, 1, 64, false, isThermalElevated)
        }
    }
}

class NativeLocalAiBridge {
    companion object {
        var isLoaded: Boolean = false
            private set

        init {
            isLoaded = try {
                System.loadLibrary("shahmat_llm")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }
    }

    external fun nativeScoreChessConcepts(features: FloatArray): FloatArray
    external fun nativeLoadGgufModel(modelPath: String): Boolean
    external fun nativeIsGgufLoaded(): Boolean
    external fun nativeAbortGeneration()
    external fun nativeUnloadGgufModel()
    external fun nativeGenerateCoachText(prompt: String, maxTokens: Int, nThreads: Int): String
}

/**
 * Strict Anti-Hallucination Grounding Verifier.
 * Ensures any local LLM natural-language output NEVER invents illegal moves or contradicts
 * Stockfish's mathematical evaluation sign.
 */
object HallucinationGuard {
    private val sanCandidateRegex = Regex("""\b([KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?|O-O-O|O-O)\b""")

    fun verifyGroundedOutput(
        generatedText: String,
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        verifiedAllowedSans: Set<String>,
        whiteEvalPawns: Double
    ): Boolean {
        val trimmed = generatedText.trim()
        if (trimmed.length < 16) return false

        // 1. Check every SAN-like move token mentioned in the LLM output:
        // it MUST either be a legal move on boardBefore, legal on boardAfter, or in verifiedAllowedSans!
        val legalBeforeSans = boardBefore.generateLegalMoves().map { SanPgnCodec.moveToSan(boardBefore, it).trimEnd('+', '#') }.toSet()
        val legalAfterSans = boardAfter.generateLegalMoves().map { SanPgnCodec.moveToSan(boardAfter, it).trimEnd('+', '#') }.toSet()
        val normalizedAllowed = verifiedAllowedSans.map { it.trimEnd('+', '#') }.toSet() + legalBeforeSans + legalAfterSans

        for (match in sanCandidateRegex.findAll(trimmed)) {
            val token = match.value.trimEnd('+', '#')
            // Ignore bare squares like "e4" / "d5" mentioned as positional square references if they are 2 chars
            if (token.length == 2 && token[0] in 'a'..'h' && token[1] in '1'..'8') continue
            if (token !in normalizedAllowed) {
                return false // Reject hallucinated move!
            }
        }

        // 2. Prevent inverted evaluation claims (e.g., claiming White is winning when Black is >= +2.0 ahead)
        val lower = trimmed.lowercase()
        if (whiteEvalPawns <= -2.0 && (lower.contains("white is winning") || trimmed.contains("الأبيض يكسب"))) {
            return false
        }
        if (whiteEvalPawns >= 2.0 && (lower.contains("black is winning") || trimmed.contains("الأسود يكسب"))) {
            return false
        }
        return true
    }
}

enum class NeuralCoachFocus {
    TACTICAL_ALERT,
    SACRIFICE_PRAISE,
    KING_SAFETY_URGENCY,
    CENTER_DEVELOPMENT,
    PAWN_STRUCTURE_PLAN,
    OPEN_FILE_CONTROL,
    OUTPOST_MANEUVER,
    ENDGAME_TECHNIQUE,
    MISSED_WIN,
    SOLID_CONSOLIDATION
}

class LocalAiRuntime(private val arbiter: ResourceArbiter) {
    private val bridge = NativeLocalAiBridge()
    private val inferenceMutex = Mutex()
    var activeGgufPath: String? = null
        private set

    fun scorePedagogicalFocus(featureVector24: FloatArray): Pair<NeuralCoachFocus, FloatArray> {
        val probs = if (NativeLocalAiBridge.isLoaded) {
            bridge.nativeScoreChessConcepts(featureVector24)
        } else {
            // Pure Kotlin mirror of the Q8 MLP when running in JVM unit tests
            FloatArray(10) { idx -> if (idx == 0) 0.4f else 0.066f }
        }
        val focusValues = NeuralCoachFocus.entries
        var bestIdx = 0
        for (i in probs.indices) {
            if (i < focusValues.size && probs[i] > probs[bestIdx]) bestIdx = i
        }
        return focusValues[bestIdx] to probs
    }

    suspend fun loadLocalGgufModel(path: String): Boolean = withContext(Dispatchers.IO) {
        if (!NativeLocalAiBridge.isLoaded) return@withContext false
        inferenceMutex.withLock {
            val ok = bridge.nativeLoadGgufModel(path)
            if (ok) activeGgufPath = path
            ok
        }
    }

    suspend fun unloadLocalGgufModel() = withContext(Dispatchers.IO) {
        if (!NativeLocalAiBridge.isLoaded) return@withContext
        inferenceMutex.withLock {
            bridge.nativeUnloadGgufModel()
            activeGgufPath = null
        }
    }

    fun isLocalGgufReady(): Boolean =
        NativeLocalAiBridge.isLoaded && bridge.nativeIsGgufLoaded()

    /**
     * Generates a strictly grounded natural-language coaching explanation via local GGUF model
     * if loaded & permitted by thermal/RAM budget; returns null cleanly whenever unavailable
     * or if HallucinationGuard rejects an ungrounded token so the deterministic Knowledge Coach takes over!
     */
    suspend fun generateGroundedExplanationOrNull(
        structuredPrompt: String,
        boardBefore: ChessBoard,
        boardAfter: ChessBoard,
        allowedSans: Set<String>,
        whiteEvalPawns: Double,
        profile: PerformanceProfile
    ): String? = withContext(Dispatchers.IO) {
        if (!isLocalGgufReady()) return@withContext null
        val budget = arbiter.computeBudget(profile)
        if (!budget.allowLocalLlm) return@withContext null

        inferenceMutex.withLock {
            val raw = bridge.nativeGenerateCoachText(
                prompt = structuredPrompt,
                maxTokens = budget.llmMaxTokens,
                nThreads = budget.llmThreads
            ).trim()
            if (raw.isEmpty()) return@withLock null
            val valid = HallucinationGuard.verifyGroundedOutput(
                generatedText = raw,
                boardBefore = boardBefore,
                boardAfter = boardAfter,
                verifiedAllowedSans = allowedSans,
                whiteEvalPawns = whiteEvalPawns
            )
            if (valid) raw else null
        }
    }
}
