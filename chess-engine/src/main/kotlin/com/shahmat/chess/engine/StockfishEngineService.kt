package com.shahmat.chess.engine

import android.content.Context
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

class NativeStockfishBridge {
    companion object {
        var isNativeLoaded: Boolean = false
            private set

        init {
            isNativeLoaded = try {
                System.loadLibrary("shahmat_engine")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }
    }

    external fun nativeCreateSession(nnueDir: String): Long
    external fun nativeSendCommand(handle: Long, command: String)
    external fun nativePollLine(handle: Long, timeoutMs: Int): String
    external fun nativeStopSearch(handle: Long)
    external fun nativeDestroySession(handle: Long)
}

/**
 * Thread-safe Stockfish 17 NNUE Service & Calibrated Bot Decision System (100..3200 Elo).
 */
class StockfishEngineService(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val bridge = NativeStockfishBridge()
    private val mutex = Mutex()
    private var sessionHandle: Long = 0L
    private var extractedNnuePath: String? = null
    private var customBigNnuePath: String? = null
    private var currentThreads: Int = 2
    private var currentHashMb: Int = 32
    private var calibrationReport: EloCalibrationReport? = null

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun ensureInitialized(threads: Int = currentThreads, hashMb: Int = currentHashMb) =
        withContext(ioDispatcher) {
            mutex.withLock {
                initInternalLocked(threads, hashMb)
            }
        }

    private fun initInternalLocked(threads: Int, hashMb: Int) {
        if (!NativeStockfishBridge.isNativeLoaded) return
        val engineDir = File(context.filesDir, "engine").apply { mkdirs() }
        val smallNetFile = File(engineDir, "nn-37f18f62d772.nnue")
        if (!smallNetFile.exists() || smallNetFile.length() < 1_000_000L) {
            context.assets.open("engine/nn-37f18f62d772.nnue").use { input ->
                smallNetFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        extractedNnuePath = smallNetFile.absolutePath

        if (calibrationReport == null) {
            runCatching {
                val txt = context.assets.open("engine/elo_calibration_report.json").bufferedReader().use { it.readText() }
                calibrationReport = json.decodeFromString<EloCalibrationReport>(txt)
            }
        }

        if (sessionHandle == 0L) {
            sessionHandle = bridge.nativeCreateSession(engineDir.absolutePath)
            bridge.nativeSendCommand(sessionHandle, "uci")
            drainUntilLocked("uciok", 4000L)
            bridge.nativeSendCommand(sessionHandle, "setoption name EvalFileSmall value ${smallNetFile.absolutePath}")
            customBigNnuePath?.let { big ->
                if (File(big).exists()) {
                    bridge.nativeSendCommand(sessionHandle, "setoption name EvalFile value $big")
                }
            }
            bridge.nativeSendCommand(sessionHandle, "setoption name UCI_ShowWDL value true")
        }

        currentThreads = threads.coerceIn(1, 8)
        currentHashMb = hashMb.coerceIn(8, 256)
        bridge.nativeSendCommand(sessionHandle, "setoption name Threads value $currentThreads")
        bridge.nativeSendCommand(sessionHandle, "setoption name Hash value $currentHashMb")
        bridge.nativeSendCommand(sessionHandle, "isready")
        drainUntilLocked("readyok", 3000L)
    }

    private fun drainUntilLocked(prefix: String, maxWaitMs: Long): List<String> {
        val collected = mutableListOf<String>()
        val deadline = System.currentTimeMillis() + maxWaitMs
        while (System.currentTimeMillis() < deadline) {
            val line = bridge.nativePollLine(sessionHandle, 60)
            if (line.isNotEmpty()) {
                collected.add(line)
                if (line.startsWith(prefix)) break
            }
        }
        return collected
    }

    suspend fun configureResources(threads: Int, hashMb: Int, customBigNetPath: String? = null) =
        withContext(ioDispatcher) {
            mutex.withLock {
                customBigNnuePath = customBigNetPath
                initInternalLocked(threads, hashMb)
            }
        }

    fun stopCurrentSearch() {
        val h = sessionHandle
        if (h != 0L && NativeStockfishBridge.isNativeLoaded) {
            bridge.nativeStopSearch(h)
        }
    }

    suspend fun newGame() = withContext(ioDispatcher) {
        mutex.withLock {
            if (sessionHandle != 0L) {
                bridge.nativeSendCommand(sessionHandle, "ucinewgame")
                bridge.nativeSendCommand(sessionHandle, "isready")
                drainUntilLocked("readyok", 2500L)
            }
        }
    }

    fun getCalibrationBadge(targetElo: Int): Pair<RatingConfidenceBadge, String> {
        val tiers = calibrationReport?.tiers.orEmpty()
        val exact = tiers.firstOrNull { abs(it.targetElo - targetElo) <= 35 }
        if (exact != null) {
            return RatingConfidenceBadge.VERIFIED_BENCHMARK to "${exact.verifiedElo} ±${exact.ci95} Elo"
        }
        if (tiers.size >= 2) {
            val below = tiers.lastOrNull { it.targetElo <= targetElo }
            val above = tiers.firstOrNull { it.targetElo >= targetElo }
            if (below != null && above != null && below.targetElo != above.targetElo) {
                val ratio = (targetElo - below.targetElo).toDouble() / (above.targetElo - below.targetElo)
                val est = (below.verifiedElo + ratio * (above.verifiedElo - below.verifiedElo)).toInt()
                return RatingConfidenceBadge.ESTIMATED_CALIBRATED to "~$est Elo"
            }
        }
        return RatingConfidenceBadge.TARGET_STRENGTH to "$targetElo Elo"
    }

    fun getFullCalibrationReport(): EloCalibrationReport? = calibrationReport

    /**
     * Streams live Principal Variations as depth progresses (for Analysis Screen & Eval Bar).
     */
    fun streamPositionAnalysis(
        fen: String,
        maxDepth: Int = 16,
        multiPv: Int = 3,
        isChess960: Boolean = false
    ): Flow<EngineAnalysisResult> = flow {
        mutex.withLock {
            initInternalLocked(currentThreads, currentHashMb)
            if (sessionHandle == 0L) return@withLock

            bridge.nativeSendCommand(sessionHandle, "stop")
            bridge.nativeSendCommand(sessionHandle, "setoption name UCI_LimitStrength value false")
            bridge.nativeSendCommand(sessionHandle, "setoption name Skill Level value 20")
            bridge.nativeSendCommand(sessionHandle, "setoption name MultiPV value ${multiPv.coerceIn(1, 10)}")
            bridge.nativeSendCommand(sessionHandle, "setoption name UCI_Chess960 value $isChess960")
            bridge.nativeSendCommand(sessionHandle, "isready")
            drainUntilLocked("readyok", 2000L)

            bridge.nativeSendCommand(sessionHandle, "position fen $fen")
            bridge.nativeSendCommand(sessionHandle, "go depth ${maxDepth.coerceIn(1, 28)}")

            val latestByPv = LinkedHashMap<Int, PrincipalVariation>()
            var highestDepth = 0
            val deadline = System.currentTimeMillis() + 30_000L

            while (System.currentTimeMillis() < deadline) {
                val line = bridge.nativePollLine(sessionHandle, 120)
                if (line.isEmpty()) continue

                val pv = UciParser.parseInfoLine(line)
                if (pv != null) {
                    latestByPv[pv.multiPvRank] = pv
                    if (pv.depth > highestDepth) highestDepth = pv.depth
                    if (pv.multiPvRank == 1 || latestByPv.size >= multiPv) {
                        val sorted = latestByPv.values.sortedBy { it.multiPvRank }
                        emit(
                            EngineAnalysisResult(
                                fen = fen,
                                depthReached = highestDepth,
                                bestMoveUci = sorted.firstOrNull()?.pvUciMoves?.firstOrNull(),
                                ponderMoveUci = sorted.firstOrNull()?.pvUciMoves?.getOrNull(1),
                                lines = sorted
                            )
                        )
                    }
                } else {
                    val bm = UciParser.parseBestMove(line)
                    if (bm != null) {
                        val sorted = latestByPv.values.sortedBy { it.multiPvRank }
                        emit(
                            EngineAnalysisResult(
                                fen = fen,
                                depthReached = highestDepth,
                                bestMoveUci = bm.first ?: sorted.firstOrNull()?.pvUciMoves?.firstOrNull(),
                                ponderMoveUci = bm.second,
                                lines = sorted
                            )
                        )
                        break
                    }
                }
            }
        }
    }.flowOn(ioDispatcher)

    /**
     * One-shot fixed-budget position evaluation (used by Coach, Move Classifier, and Puzzle Generator).
     */
    suspend fun analyzeFixed(
        fen: String,
        depth: Int = 10,
        movetimeMs: Int? = null,
        multiPv: Int = 3,
        isChess960: Boolean = false
    ): EngineAnalysisResult = withContext(ioDispatcher) {
        mutex.withLock {
            initInternalLocked(currentThreads, currentHashMb)
            if (sessionHandle == 0L) {
                return@withLock fallbackHeuristicAnalysis(fen)
            }
            bridge.nativeSendCommand(sessionHandle, "stop")
            bridge.nativeSendCommand(sessionHandle, "setoption name UCI_LimitStrength value false")
            bridge.nativeSendCommand(sessionHandle, "setoption name Skill Level value 20")
            bridge.nativeSendCommand(sessionHandle, "setoption name MultiPV value ${multiPv.coerceIn(1, 24)}")
            bridge.nativeSendCommand(sessionHandle, "setoption name UCI_Chess960 value $isChess960")
            bridge.nativeSendCommand(sessionHandle, "isready")
            drainUntilLocked("readyok", 2000L)

            bridge.nativeSendCommand(sessionHandle, "position fen $fen")
            if (movetimeMs != null) {
                bridge.nativeSendCommand(sessionHandle, "go movetime $movetimeMs depth $depth")
            } else {
                bridge.nativeSendCommand(sessionHandle, "go depth $depth")
            }

            val latestByPv = LinkedHashMap<Int, PrincipalVariation>()
            var highestDepth = 0
            var bestMove: String? = null
            var ponderMove: String? = null
            val waitCap = (movetimeMs ?: 6000) + 4500L
            val deadline = System.currentTimeMillis() + waitCap

            while (System.currentTimeMillis() < deadline) {
                val line = bridge.nativePollLine(sessionHandle, 80)
                if (line.isEmpty()) continue
                val pv = UciParser.parseInfoLine(line)
                if (pv != null) {
                    latestByPv[pv.multiPvRank] = pv
                    if (pv.depth > highestDepth) highestDepth = pv.depth
                } else {
                    val bm = UciParser.parseBestMove(line)
                    if (bm != null) {
                        bestMove = bm.first
                        ponderMove = bm.second
                        break
                    }
                }
            }
            val sorted = latestByPv.values.sortedBy { it.multiPvRank }
            EngineAnalysisResult(
                fen = fen,
                depthReached = highestDepth,
                bestMoveUci = bestMove ?: sorted.firstOrNull()?.pvUciMoves?.firstOrNull(),
                ponderMoveUci = ponderMove ?: sorted.firstOrNull()?.pvUciMoves?.getOrNull(1),
                lines = sorted
            )
        }
    }

    /**
     * Selects a strictly legal move according to BotConfig (100..3200 Elo + 10 Personalities).
     * Mirrors the empirically calibrated Elo Benchmark Suite + Personality Style Scorer.
     */
    suspend fun chooseBotMove(
        board: ChessBoard,
        botConfig: BotConfig,
        bookMoveCandidatesUci: List<String> = emptyList(),
        adaptiveEloOffset: Int = 0
    ): Move? = withContext(ioDispatcher) {
        val legalMoves = board.generateLegalMoves()
        if (legalMoves.isEmpty()) return@withContext null
        if (legalMoves.size == 1) return@withContext legalMoves.first()

        val effectiveElo = (botConfig.targetElo + adaptiveEloOffset).coerceIn(100, 3200)

        // Opening Specialist / high-Elo opening book usage in early plies
        if (board.fullMoveNumber <= 10 && bookMoveCandidatesUci.isNotEmpty()) {
            val bookProb = when {
                botConfig.personality == BotPersonality.OPENING_SPECIALIST -> 0.94
                effectiveElo >= 2000 -> 0.72
                effectiveElo >= 1200 -> 0.45
                effectiveElo >= 600 -> 0.20
                else -> 0.05
            }
            if (Random.nextDouble() < bookProb) {
                val matched = bookMoveCandidatesUci.mapNotNull { board.findLegalMoveFromUci(it) }
                if (matched.isNotEmpty()) return@withContext matched.random()
            }
        }

        val fen = board.toFen()
        // Case 1: Sub-1350 Calibrated Human-Like Cognitive Horizon + Personality Bias
        if (effectiveElo < 1350 || botConfig.personality == BotPersonality.RANDOMIZED_BEGINNER) {
            val depth = if (effectiveElo >= 900 && botConfig.personality != BotPersonality.RANDOMIZED_BEGINNER) 2 else 1
            val res = analyzeFixed(
                fen = fen,
                depth = depth,
                movetimeMs = botConfig.thinkTimeMs.coerceIn(120, 1500),
                multiPv = 24,
                isChess960 = board.isChess960
            )
            val scoredCandidates = res.lines.mapNotNull { pv ->
                val mvUci = pv.pvUciMoves.firstOrNull() ?: return@mapNotNull null
                val mv = board.findLegalMoveFromUci(mvUci) ?: return@mapNotNull null
                val rawCp = pv.score.mateInMoves?.let { m ->
                    if (m > 0) 10000 - m * 100 else -10000 - m * 100
                } ?: (pv.score.centipawns ?: 0)
                val styleBonus = scorePersonalityBias(board, mv, botConfig.personality, effectiveElo)
                mv to (rawCp + styleBonus)
            }
            if (scoredCandidates.isEmpty()) return@withContext legalMoves.random()

            val ordered = scoredCandidates.sortedByDescending { it.second }
            val oversightProb = (0.80 - 0.00062 * effectiveElo).coerceIn(0.08, 0.82)
            val pool = if (ordered.size > 3 && Random.nextDouble() < oversightProb) {
                val cap = when {
                    effectiveElo <= 450 -> 18
                    effectiveElo <= 850 -> 11
                    else -> 6
                }
                ordered.subList(2, minOf(ordered.size, cap))
            } else {
                ordered
            }

            val tempCp = (620.0 - 0.44 * effectiveElo).coerceAtLeast(80.0)
            val refCp = pool.first().second
            val weights = pool.map { (_, cp) -> exp((cp - refCp).coerceAtLeast(-1200).toDouble() / tempCp) }
            val totalW = weights.sum()
            var pick = Random.nextDouble() * totalW
            for ((idx, w) in weights.withIndex()) {
                pick -= w
                if (pick <= 0.0) return@withContext pool[idx].first
            }
            return@withContext pool.first().first
        }

        // Case 2: 1350..3200 Elo — Native Stockfish UCI_LimitStrength / UCI_Elo + Personality MultiPV Window
        if (botConfig.personality == BotPersonality.BALANCED || effectiveElo >= 3050) {
            return@withContext mutex.withLock {
                initInternalLocked(currentThreads, currentHashMb)
                if (sessionHandle == 0L) return@withLock legalMoves.first()
                val limitStrength = effectiveElo < 3050
                val uciElo = effectiveElo.coerceIn(1320, 3190)
                bridge.nativeSendCommand(sessionHandle, "stop")
                bridge.nativeSendCommand(sessionHandle, "setoption name MultiPV value 1")
                bridge.nativeSendCommand(sessionHandle, "setoption name UCI_Chess960 value ${board.isChess960}")
                bridge.nativeSendCommand(sessionHandle, "setoption name UCI_LimitStrength value $limitStrength")
                if (limitStrength) {
                    bridge.nativeSendCommand(sessionHandle, "setoption name UCI_Elo value $uciElo")
                } else {
                    bridge.nativeSendCommand(sessionHandle, "setoption name Skill Level value 20")
                }
                bridge.nativeSendCommand(sessionHandle, "isready")
                drainUntilLocked("readyok", 1500L)
                bridge.nativeSendCommand(sessionHandle, "position fen $fen")
                val depthCap = when {
                    effectiveElo < 1650 -> 5
                    effectiveElo < 2050 -> 7
                    effectiveElo < 2450 -> 9
                    effectiveElo < 2850 -> 12
                    else -> 15
                }
                bridge.nativeSendCommand(
                    sessionHandle,
                    "go movetime ${botConfig.thinkTimeMs.coerceIn(150, 5000)} depth $depthCap"
                )
                var chosenUci: String? = null
                val deadline = System.currentTimeMillis() + botConfig.thinkTimeMs + 3500L
                while (System.currentTimeMillis() < deadline) {
                    val line = bridge.nativePollLine(sessionHandle, 80)
                    if (line.isEmpty()) continue
                    val bm = UciParser.parseBestMove(line)
                    if (bm != null) {
                        chosenUci = bm.first
                        break
                    }
                }
                chosenUci?.let { board.findLegalMoveFromUci(it) } ?: legalMoves.first()
            }
        }

        // Styled 1350..3049 Bot: evaluate top 5 candidate lines and apply bounded personality preference
        val depthCap = when {
            effectiveElo < 1650 -> 5
            effectiveElo < 2050 -> 7
            effectiveElo < 2450 -> 9
            else -> 11
        }
        val multiRes = analyzeFixed(
            fen = fen,
            depth = depthCap,
            movetimeMs = botConfig.thinkTimeMs.coerceIn(150, 4000),
            multiPv = 5,
            isChess960 = board.isChess960
        )
        val candidates = multiRes.lines.mapNotNull { pv ->
            val mvUci = pv.pvUciMoves.firstOrNull() ?: return@mapNotNull null
            val mv = board.findLegalMoveFromUci(mvUci) ?: return@mapNotNull null
            val rawCp = pv.score.mateInMoves?.let { m ->
                if (m > 0) 10000 - m * 100 else -10000 - m * 100
            } ?: (pv.score.centipawns ?: 0)
            Triple(mv, rawCp, scorePersonalityBias(board, mv, botConfig.personality, effectiveElo))
        }
        if (candidates.isEmpty()) return@withContext legalMoves.first()

        val bestRaw = candidates.maxOf { it.second }
        // Higher Elo bots permit narrower centipawn concessions for style
        val maxStyleConcession = ((3100 - effectiveElo) / 18).coerceIn(15, 110)
        val acceptable = candidates.filter { bestRaw - it.second <= maxStyleConcession }
        return@withContext acceptable.maxByOrNull { it.second + it.third }?.first ?: candidates.first().first
    }

    private fun scorePersonalityBias(
        board: ChessBoard,
        move: Move,
        personality: BotPersonality,
        elo: Int
    ): Int {
        val moving = board.pieceAt(move.from) ?: return 0
        val captured = board.pieceAt(move.to)
        val after = runCatching { board.makeMove(move) }.getOrNull() ?: return 0
        val givesCheck = after.isInCheck()
        val centerDist = abs(move.to.file - 3.5) + abs(move.to.rank - 3.5)

        return when (personality) {
            BotPersonality.AGGRESSIVE_ATTACKER -> {
                var bonus = 0
                if (captured != null || move.isEnPassant) bonus += 35
                if (givesCheck) bonus += 45
                val oppKing = board.findKing(board.sideToMove.opposite)
                if (oppKing != null) {
                    val dist = abs(move.to.file - oppKing.file) + abs(move.to.rank - oppKing.rank)
                    if (dist <= 3) bonus += 30
                }
                if (moving.type == PieceType.PAWN && move.from.file in 5..7) bonus += 15
                bonus
            }
            BotPersonality.DEFENSIVE_PLAYER -> {
                var bonus = 0
                if (move.isCastling) bonus += 55
                if (captured != null && board.materialBalanceCp(board.sideToMove) > 100) bonus += 30
                if (givesCheck) bonus -= 5
                bonus
            }
            BotPersonality.POSITIONAL_PLAYER -> {
                var bonus = (28 - (centerDist * 6).toInt())
                if (move.isCastling) bonus += 40
                if ((moving.type == PieceType.KNIGHT || moving.type == PieceType.BISHOP) &&
                    (move.from.rank == 0 || move.from.rank == 7)
                ) {
                    bonus += 32 // Piece development
                }
                bonus
            }
            BotPersonality.TACTICAL_MASTER -> {
                var bonus = 0
                if (givesCheck) bonus += 40
                if (captured != null) bonus += 30 + captured.type.materialCp / 30
                if (move.promotion != null) bonus += 60
                bonus
            }
            BotPersonality.ENDGAME_SPECIALIST -> {
                var bonus = 0
                if (captured != null && captured.type == PieceType.QUEEN) bonus += 55 // Trade queens into endgame!
                if (captured != null && captured.type == moving.type) bonus += 25
                if (moving.type == PieceType.PAWN && (move.to.rank in 5..6 || move.to.rank in 1..2)) bonus += 25
                bonus
            }
            BotPersonality.RANDOMIZED_BEGINNER -> Random.nextInt(-140, 140)
            BotPersonality.HUMAN_LIKE_OPPONENT -> {
                var bonus = 0
                if (move.isCastling) bonus += 35
                if (elo < 1000 && moving.type == PieceType.QUEEN && board.fullMoveNumber <= 6) bonus += 25
                bonus + Random.nextInt(-18, 18)
            }
            else -> 0
        }
    }

    private fun fallbackHeuristicAnalysis(fen: String): EngineAnalysisResult {
        val board = ChessBoard.fromFen(fen)
        val legals = board.generateLegalMoves()
        val scored = legals.map { mv ->
            val after = board.makeMove(mv)
            val mat = -after.materialBalanceCp(after.sideToMove)
            mv to mat
        }.sortedByDescending { it.second }
        val pvs = scored.take(3).mapIndexed { idx, (mv, cp) ->
            PrincipalVariation(
                multiPvRank = idx + 1,
                depth = 1,
                selDepth = 1,
                score = EvalScore(centipawns = cp),
                pvUciMoves = listOf(mv.toUci(board.isChess960))
            )
        }
        return EngineAnalysisResult(
            fen = fen,
            depthReached = 1,
            bestMoveUci = pvs.firstOrNull()?.pvUciMoves?.firstOrNull(),
            ponderMoveUci = null,
            lines = pvs
        )
    }

    fun shutdown() {
        val h = sessionHandle
        sessionHandle = 0L
        if (h != 0L && NativeStockfishBridge.isNativeLoaded) {
            bridge.nativeDestroySession(h)
        }
    }
}
