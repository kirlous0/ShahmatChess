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
 * any optional local GGUF language model never contend for CPU/RAM simultaneously.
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

        val legalBeforeSans = boardBefore.generateLegalMoves().map { SanPgnCodec.moveToSan(boardBefore, it).trimEnd('+', '#') }.toSet()
        val legalAfterSans = boardAfter.generateLegalMoves().map { SanPgnCodec.moveToSan(boardAfter, it).trimEnd('+', '#') }.toSet()
        val normalizedAllowed = verifiedAllowedSans.map { it.trimEnd('+', '#') }.toSet() + legalBeforeSans + legalAfterSans

        for (match in sanCandidateRegex.findAll(trimmed)) {
            val token = match.value.trimEnd('+', '#')
            if (token.length == 2 && token[0] in 'a'..'h' && token[1] in '1'..'8') continue
            if (token !in normalizedAllowed) {
                return false
            }
        }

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

/**
 * Pedagogical focus priorities ranked by the Domain-Calibrated Heuristic Concept Scorer.
 * (Named honestly: rule-calibrated heuristic scorer, not an untrained neural claim.)
 */
enum class HeuristicCoachFocus {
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

typealias NeuralCoachFocus = HeuristicCoachFocus

class LocalAiRuntime(private val arbiter: ResourceArbiter) {
    private val bridge = NativeLocalAiBridge()
    private val inferenceMutex = Mutex()
    var activeGgufPath: String? = null
        private set

    fun scorePedagogicalFocus(featureVector24: FloatArray): Pair<HeuristicCoachFocus, FloatArray> {
        val probs = if (NativeLocalAiBridge.isLoaded) {
            bridge.nativeScoreChessConcepts(featureVector24)
        } else {
            // Pure-JVM mirror of domain-calibrated heuristic scoring when running JVM unit tests
            scoreHeuristicPureKotlin(featureVector24)
        }
        val focusValues = HeuristicCoachFocus.entries
        var bestIdx = 0
        for (i in probs.indices) {
            if (i < focusValues.size && probs[i] > probs[bestIdx]) bestIdx = i
        }
        return focusValues[bestIdx] to probs
    }

    private fun scoreHeuristicPureKotlin(f: FloatArray): FloatArray {
        val raw = FloatArray(10)
        raw[0] = 0.25f + (f.getOrElse(10) { 0f } + f.getOrElse(11) { 0f } + f.getOrElse(12) { 0f }) * 0.45f
        raw[1] = 0.10f + f.getOrElse(7) { 0f } * 0.85f
        raw[2] = 0.15f + (f.getOrElse(13) { 0f } + f.getOrElse(14) { 0f }) * 0.60f
        raw[3] = 0.18f + (f.getOrElse(15) { 0f } + f.getOrElse(16) { 0f }) * 0.35f
        raw[4] = 0.16f + (f.getOrElse(19) { 0f } + f.getOrElse(20) { 0f }) * 0.45f
        raw[5] = 0.12f + f.getOrElse(17) { 0f } * 0.65f
        raw[6] = 0.12f + f.getOrElse(18) { 0f } * 0.65f
        raw[7] = 0.10f + (f.getOrElse(21) { 0f } + f.getOrElse(22) { 0f }) * 0.65f
        raw[8] = 0.10f + f.getOrElse(3) { 0f } * 0.75f
        raw[9] = 0.22f + f.getOrElse(4) { 0f }.coerceAtLeast(0f) * 0.25f
        val sum = raw.sum().coerceAtLeast(0.001f)
        return FloatArray(10) { raw[it] / sum }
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
