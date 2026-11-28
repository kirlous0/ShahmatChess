package com.shahmat.chess.engine

import android.content.Context
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.PieceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * JNI Bridge to the compiled Stockfish 17 C++17 NNUE shared library (`libshahmat_engine.so`).
 */
class NativeStockfishBridge {
    companion object {
        var isNativeLibraryAvailable: Boolean = false
            private set

        init {
            isNativeLibraryAvailable = try {
                System.loadLibrary("shahmat_engine")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }
    }

    @Volatile
    private var sessionHandle: Long = 0L

    external fun nativeCreateSession(nnueDir: String): Long
    external fun nativeSendCommand(handle: Long, cmd: String)
    external fun nativePollLine(handle: Long, timeoutMs: Int): String
    external fun nativeStopSearch(handle: Long)
    external fun nativeDestroySession(handle: Long)

    fun initSession(smallNetPath: String, customBigNetPath: String?): Boolean {
        if (sessionHandle != 0L) return true
        val nnueDir = File(smallNetPath).parent ?: ""
        sessionHandle = nativeCreateSession(nnueDir)
        if (sessionHandle == 0L) return false
        nativeSendCommand(sessionHandle, "uci")
        val uciDeadline = System.nanoTime() + 4_000_000_000L
        while (System.nanoTime() < uciDeadline) {
            val line = nativePollLine(sessionHandle, 40)
            if (line.trim() == "uciok") break
        }
        if (File(smallNetPath).exists()) {
            nativeSendCommand(sessionHandle, "setoption name EvalFileSmall value $smallNetPath")
        }
        if (!customBigNetPath.isNullOrBlank() && File(customBigNetPath).exists() && File(customBigNetPath).length() > 10_000_000L) {
            nativeSendCommand(sessionHandle, "setoption name EvalFile value $customBigNetPath")
        }
        return true
    }

    fun sendCommand(cmd: String) {
        val h = sessionHandle
        if (h != 0L) nativeSendCommand(h, cmd)
    }

    fun pollOutputLine(timeoutMs: Int): String? {
        val h = sessionHandle
        if (h == 0L) return null
        val line = nativePollLine(h, timeoutMs)
        return line.ifEmpty { null }
    }

    fun clearOutputQueue() {
        val h = sessionHandle
        if (h == 0L) return
        while (nativePollLine(h, 0).isNotEmpty()) {
            // Drain stale lines
        }
    }

    fun stopSearch() {
        val h = sessionHandle
        if (h != 0L) nativeStopSearch(h)
    }

    fun shutdownSession() {
        val h = sessionHandle
        sessionHandle = 0L
        if (h != 0L) nativeDestroySession(h)
    }
}

/**
 * Thread-safe, coroutine-based Stockfish 17 NNUE Engine Service.
 * Supports:
 * - MultiPV live streaming analysis with prompt cancellation & stop guarantees
 * - Fixed-depth / fixed-time analysis for Game Review & Move Classification
 * - Calibrated 100–3200 Elo Bot Play with 10 distinct personalities
 * - Chess960 (`UCI_Chess960`), WDL (`UCI_ShowWDL`), and optional local Syzygy Tablebases (`SyzygyPath`)
 * - Graceful JVM fallback evaluator when running pure-JVM unit tests outside Android NDK
 */
class StockfishEngineService(
    private val context: Context? = null
) {
    private val bridge = NativeStockfishBridge()
    private val engineMutex = Mutex()
    private var initialized = false
    private var currentThreads = 2
    private var currentHashMb = 32
    private var currentSyzygyPath: String = ""
    private val json = Json { ignoreUnknownKeys = true }

    private val calibrationReport: EloCalibrationReport? by lazy {
        runCatching {
            val text = context?.assets?.open("engine/elo_calibration_report.json")
                ?.bufferedReader()?.use { it.readText() }
            if (text != null) json.decodeFromString<EloCalibrationReport>(text) else null
        }.getOrNull()
    }

    fun getCalibrationBadge(elo: Int): Pair<RatingConfidenceBadge, CalibratedTierEntry?> {
        val report = calibrationReport ?: return RatingConfidenceBadge.TARGET_STRENGTH to null
        val nearest = report.tiers.minByOrNull { abs(it.targetElo - elo) }
        return if (nearest != null && abs(nearest.targetElo - elo) <= 100) {
            RatingConfidenceBadge.VERIFIED_BENCHMARK to nearest
        } else {
            RatingConfidenceBadge.ESTIMATED_CALIBRATED to nearest
        }
    }

    fun getFullCalibrationReport(): EloCalibrationReport? = calibrationReport

    suspend fun ensureInitialized(
        threads: Int = 2,
        hashMb: Int = 32,
        customBigNetPath: String? = null,
        syzygyPath: String? = null
    ) {
        if (!NativeStockfishBridge.isNativeLibraryAvailable) return
        engineMutex.withLock {
            if (initialized) return@withLock
            withContext(Dispatchers.IO) {
                val smallNetPath = stageBundledNnueAsset("nn-37f18f62d772.nnue")
                initialized = bridge.initSession(smallNetPath, customBigNetPath)
                if (initialized) {
                    currentThreads = threads.coerceIn(1, 8)
                    currentHashMb = hashMb.coerceIn(16, 512)
                    bridge.sendCommand("setoption name Threads value $currentThreads")
                    bridge.sendCommand("setoption name Hash value $currentHashMb")
                    bridge.sendCommand("setoption name UCI_ShowWDL value true")
                    if (!syzygyPath.isNullOrBlank() && File(syzygyPath).exists()) {
                        currentSyzygyPath = syzygyPath
                        bridge.sendCommand("setoption name SyzygyPath value $syzygyPath")
                    }
                    awaitReadyLocked()
                }
            }
        }
    }

    suspend fun configureResources(
        threads: Int,
        hashMb: Int,
        customBigNetPath: String? = null,
        syzygyPath: String? = null
    ) {
        if (!NativeStockfishBridge.isNativeLibraryAvailable) return
        ensureInitialized(threads, hashMb, customBigNetPath, syzygyPath)
        engineMutex.withLock {
            withContext(Dispatchers.IO) {
                if (threads != currentThreads) {
                    currentThreads = threads.coerceIn(1, 8)
                    bridge.sendCommand("setoption name Threads value $currentThreads")
                }
                if (hashMb != currentHashMb) {
                    currentHashMb = hashMb.coerceIn(16, 512)
                    bridge.sendCommand("setoption name Hash value $currentHashMb")
                }
                if (!customBigNetPath.isNullOrBlank() && File(customBigNetPath).exists() && File(customBigNetPath).length() > 10_000_000L) {
                    bridge.sendCommand("setoption name EvalFile value $customBigNetPath")
                }
                val normalizedSyzygy = syzygyPath?.trim().orEmpty()
                if (normalizedSyzygy != currentSyzygyPath) {
                    currentSyzygyPath = normalizedSyzygy
                    if (normalizedSyzygy.isNotEmpty() && File(normalizedSyzygy).exists()) {
                        bridge.sendCommand("setoption name SyzygyPath value $normalizedSyzygy")
                    } else {
                        bridge.sendCommand("setoption name SyzygyPath value <empty>")
                    }
                }
                awaitReadyLocked()
            }
        }
    }

    suspend fun newGame() {
        if (!NativeStockfishBridge.isNativeLibraryAvailable) return
        ensureInitialized()
        engineMutex.withLock {
            withContext(Dispatchers.IO) {
                bridge.stopSearch()
                bridge.sendCommand("ucinewgame")
                awaitReadyLocked()
            }
        }
    }

    fun stopCurrentSearch() {
        if (NativeStockfishBridge.isNativeLibraryAvailable && initialized) {
            bridge.stopSearch()
        }
    }

    /**
     * Streams progressive MultiPV evaluation updates up to [maxDepth].
     * Cancellation-safe: if the collector cancels (e.g. stepping rapidly through moves),
     * `stopSearch()` is invoked immediately in `finally` and drained cleanly before releasing `engineMutex`.
     */
    fun streamPositionAnalysis(
        fen: String,
        maxDepth: Int = 18,
        multiPv: Int = 3,
        isChess960: Boolean = false
    ): Flow<EngineAnalysisResult> = flow {
        if (!NativeStockfishBridge.isNativeLibraryAvailable) {
            emit(fallbackHeuristicAnalysis(fen, multiPv))
            return@flow
        }
        ensureInitialized()
        engineMutex.withLock {
            val pvMap = LinkedHashMap<Int, PrincipalVariation>()
            var reachedDepth = 0
            var bestMove: String? = null
            var ponderMove: String? = null
            var finishedBestMove = false

            bridge.stopSearch()
            bridge.clearOutputQueue()
            bridge.sendCommand("setoption name UCI_Chess960 value $isChess960")
            bridge.sendCommand("setoption name UCI_LimitStrength value false")
            bridge.sendCommand("setoption name MultiPV value ${multiPv.coerceIn(1, 5)}")
            awaitReadyLocked()

            bridge.sendCommand("position fen $fen")
            bridge.sendCommand("go depth ${maxDepth.coerceIn(1, 30)}")

            try {
                val deadline = System.nanoTime() + 25_000_000_000L
                while (System.nanoTime() < deadline) {
                    currentCoroutineContext().ensureActive()
                    val line = bridge.pollOutputLine(45) ?: continue
                    if (line.startsWith("info ")) {
                        val pv = UciParser.parseInfoLine(line)
                        if (pv != null) {
                            pvMap[pv.multiPvRank] = pv
                            if (pv.depth > reachedDepth) reachedDepth = pv.depth
                            emit(
                                EngineAnalysisResult(
                                    fen = fen,
                                    depthReached = reachedDepth,
                                    bestMoveUci = pvMap[1]?.pvUciMoves?.firstOrNull(),
                                    ponderMoveUci = pvMap[1]?.pvUciMoves?.getOrNull(1),
                                    lines = pvMap.values.sortedBy { it.multiPvRank }
                                )
                            )
                        }
                    } else if (line.startsWith("bestmove ")) {
                        val parsed = UciParser.parseBestMove(line)
                        bestMove = parsed?.first
                        ponderMove = parsed?.second
                        finishedBestMove = true
                        break
                    }
                }
                emit(
                    EngineAnalysisResult(
                        fen = fen,
                        depthReached = reachedDepth,
                        bestMoveUci = bestMove ?: pvMap[1]?.pvUciMoves?.firstOrNull(),
                        ponderMoveUci = ponderMove,
                        lines = pvMap.values.sortedBy { it.multiPvRank }
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                if (!finishedBestMove) {
                    bridge.stopSearch()
                    drainUntilBestMoveOrReadyLocked()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Runs a complete fixed-depth or fixed-movetime analysis and returns the final MultiPV result.
     */
    suspend fun analyzeFixed(
        fen: String,
        depth: Int = 12,
        moveTimeMs: Int? = null,
        multiPv: Int = 2,
        isChess960: Boolean = false
    ): EngineAnalysisResult = withContext(Dispatchers.IO) {
        if (!NativeStockfishBridge.isNativeLibraryAvailable) {
            return@withContext fallbackHeuristicAnalysis(fen, multiPv)
        }
        ensureInitialized()
        engineMutex.withLock {
            val pvMap = LinkedHashMap<Int, PrincipalVariation>()
            var reachedDepth = 0
            var bestMove: String? = null
            var ponderMove: String? = null
            var finishedBestMove = false

            bridge.stopSearch()
            bridge.clearOutputQueue()
            bridge.sendCommand("setoption name UCI_Chess960 value $isChess960")
            bridge.sendCommand("setoption name UCI_LimitStrength value false")
            bridge.sendCommand("setoption name MultiPV value ${multiPv.coerceIn(1, 5)}")
            awaitReadyLocked()

            bridge.sendCommand("position fen $fen")
            if (moveTimeMs != null) {
                bridge.sendCommand("go movetime ${moveTimeMs.coerceIn(30, 10_000)}")
            } else {
                bridge.sendCommand("go depth ${depth.coerceIn(1, 24)}")
            }

            try {
                val timeoutNs = ((moveTimeMs ?: 12_000) + 4_000).toLong() * 1_000_000L
                val deadline = System.nanoTime() + timeoutNs
                while (System.nanoTime() < deadline) {
                    currentCoroutineContext().ensureActive()
                    val line = bridge.pollOutputLine(40) ?: continue
                    if (line.startsWith("info ")) {
                        val pv = UciParser.parseInfoLine(line)
                        if (pv != null) {
                            pvMap[pv.multiPvRank] = pv
                            if (pv.depth > reachedDepth) reachedDepth = pv.depth
                        }
                    } else if (line.startsWith("bestmove ")) {
                        val parsed = UciParser.parseBestMove(line)
                        bestMove = parsed?.first
                        ponderMove = parsed?.second
                        finishedBestMove = true
                        break
                    }
                }
            } finally {
                if (!finishedBestMove) {
                    bridge.stopSearch()
                    drainUntilBestMoveOrReadyLocked()
                }
            }

            EngineAnalysisResult(
                fen = fen,
                depthReached = reachedDepth,
                bestMoveUci = bestMove ?: pvMap[1]?.pvUciMoves?.firstOrNull(),
                ponderMoveUci = ponderMove,
                lines = pvMap.values.sortedBy { it.multiPvRank }
            )
        }
    }

    /**
     * Selects a calibrated, natural bot move for any strength from 100 to 3200 Elo and any of the 10 personalities!
     */
    suspend fun chooseBotMove(
        board: ChessBoard,
        botConfig: BotConfig,
        bookMoveCandidatesUci: List<String> = emptyList(),
        adaptiveEloOffset: Int = 0
    ): Move? = withContext(Dispatchers.IO) {
        val legalMoves = board.generateLegalMoves()
        if (legalMoves.isEmpty()) return@withContext null
        if (legalMoves.size == 1) return@withContext legalMoves.first()

        val effectiveElo = (botConfig.targetElo + adaptiveEloOffset).coerceIn(100, 3200)

        // Opening Specialist / high-rated bots prioritize verified ECO book moves in the opening
        if (bookMoveCandidatesUci.isNotEmpty() && board.fullMoveNumber <= 10) {
            val bookProb = when {
                botConfig.personality == BotPersonality.OPENING_SPECIALIST -> 0.96
                effectiveElo >= 1600 -> 0.75
                effectiveElo >= 1000 -> 0.45
                else -> 0.15
            }
            if (Random.nextDouble() < bookProb) {
                val chosenUci = bookMoveCandidatesUci.random()
                board.findLegalMoveFromUci(chosenUci)?.let { return@withContext it }
            }
        }

        // Sub-1320 Human-Calibrated Play: MultiPV candidate scoring with controlled human error temperature
        if (effectiveElo < 1320 || botConfig.personality == BotPersonality.RANDOMIZED_BEGINNER) {
            val searchDepth = when {
                effectiveElo < 400 -> 2
                effectiveElo < 750 -> 4
                effectiveElo < 1050 -> 5
                else -> 7
            }
            val multiAnalysis = analyzeFixed(
                fen = board.toFen(),
                depth = searchDepth,
                multiPv = 5,
                isChess960 = board.isChess960
            )
            return@withContext pickHumanCalibratedMove(board, legalMoves, multiAnalysis, effectiveElo, botConfig.personality)
        }

        // 1320–3200 Elo: Native Stockfish UCI_LimitStrength + Personality bias across top candidate lines
        if (!NativeStockfishBridge.isNativeLibraryAvailable) {
            return@withContext pickHumanCalibratedMove(
                board, legalMoves, fallbackHeuristicAnalysis(board.toFen(), 4), effectiveElo, botConfig.personality
            )
        }

        ensureInitialized()
        val uciMoveStr: String? = engineMutex.withLock {
            var finishedBestMove = false
            bridge.stopSearch()
            bridge.clearOutputQueue()
            bridge.sendCommand("setoption name UCI_Chess960 value ${board.isChess960}")

            if (effectiveElo >= 3050) {
                bridge.sendCommand("setoption name UCI_LimitStrength value false")
                bridge.sendCommand("setoption name Skill Level value 20")
            } else {
                val sfElo = effectiveElo.coerceIn(1320, 3190)
                bridge.sendCommand("setoption name UCI_LimitStrength value true")
                bridge.sendCommand("setoption name UCI_Elo value $sfElo")
            }

            val useMultiPvForStyle = botConfig.personality != BotPersonality.BALANCED && effectiveElo < 2750
            val mpv = if (useMultiPvForStyle) 3 else 1
            bridge.sendCommand("setoption name MultiPV value $mpv")
            awaitReadyLocked()

            bridge.sendCommand("position fen ${board.toFen()}")
            val thinkMs = botConfig.thinkTimeMs.coerceIn(150, 5000)
            bridge.sendCommand("go movetime $thinkMs")

            val pvMap = LinkedHashMap<Int, PrincipalVariation>()
            var bestMoveUci: String? = null
            try {
                val deadline = System.nanoTime() + (thinkMs + 3500L) * 1_000_000L
                while (System.nanoTime() < deadline) {
                    currentCoroutineContext().ensureActive()
                    val line = bridge.pollOutputLine(40) ?: continue
                    if (line.startsWith("info ")) {
                        UciParser.parseInfoLine(line)?.let { pvMap[it.multiPvRank] = it }
                    } else if (line.startsWith("bestmove ")) {
                        bestMoveUci = UciParser.parseBestMove(line)?.first
                        finishedBestMove = true
                        break
                    }
                }
            } finally {
                if (!finishedBestMove) {
                    bridge.stopSearch()
                    drainUntilBestMoveOrReadyLocked()
                }
            }

            if (useMultiPvForStyle && pvMap.size >= 2) {
                selectPersonalityBiasedCandidate(board, pvMap.values.toList(), botConfig.personality) ?: bestMoveUci
            } else {
                bestMoveUci
            }
        }

        uciMoveStr?.let { board.findLegalMoveFromUci(it) } ?: legalMoves.first()
    }

    private fun pickHumanCalibratedMove(
        board: ChessBoard,
        legalMoves: List<Move>,
        analysis: EngineAnalysisResult,
        effectiveElo: Int,
        personality: BotPersonality
    ): Move {
        val topCp = analysis.lines.firstOrNull()?.score?.centipawns ?: 0
        val pvScores = analysis.lines.mapNotNull { pv ->
            val uci = pv.pvUciMoves.firstOrNull() ?: return@mapNotNull null
            val mv = board.findLegalMoveFromUci(uci) ?: return@mapNotNull null
            val cp = pv.score.mateInMoves?.let { if (it > 0) 3000 else -3000 } ?: (pv.score.centipawns ?: 0)
            mv to cp
        }.toMap()

        val noiseSpreadCp = when {
            personality == BotPersonality.RANDOMIZED_BEGINNER -> 360
            effectiveElo < 300 -> 340
            effectiveElo < 550 -> 240
            effectiveElo < 850 -> 150
            effectiveElo < 1100 -> 90
            else -> 48
        }

        return legalMoves.maxByOrNull { mv ->
            val baseCp = pvScores[mv] ?: (topCp - 140 + heuristicMoveScore(board, mv))
            val styleBonus = personalityMoveBonusCp(board, mv, personality)
            val humanNoise = Random.nextInt(-noiseSpreadCp, noiseSpreadCp + 1)
            baseCp + styleBonus + humanNoise
        } ?: legalMoves.random()
    }

    private fun selectPersonalityBiasedCandidate(
        board: ChessBoard,
        pvs: List<PrincipalVariation>,
        personality: BotPersonality
    ): String? {
        val bestPv = pvs.minByOrNull { it.multiPvRank } ?: return null
        val bestCp = bestPv.score.centipawns ?: return bestPv.pvUciMoves.firstOrNull()

        var bestChoiceUci = bestPv.pvUciMoves.firstOrNull()
        var highestAdjusted = Int.MIN_VALUE

        for (pv in pvs) {
            val uci = pv.pvUciMoves.firstOrNull() ?: continue
            val cp = pv.score.centipawns ?: continue
            if (bestCp - cp > 55) continue
            val mv = board.findLegalMoveFromUci(uci) ?: continue
            val adjusted = cp + personalityMoveBonusCp(board, mv, personality)
            if (adjusted > highestAdjusted) {
                highestAdjusted = adjusted
                bestChoiceUci = uci
            }
        }
        return bestChoiceUci
    }

    private fun personalityMoveBonusCp(board: ChessBoard, move: Move, personality: BotPersonality): Int {
        val captured = board.pieceAt(move.to)
        val moving = board.pieceAt(move.from)
        val after = board.makeMove(move)
        val givesCheck = after.isInCheck()
        val centerSq = move.to.file in 2..5 && move.to.rank in 2..5

        return when (personality) {
            BotPersonality.AGGRESSIVE_ATTACKER ->
                (if (givesCheck) 42 else 0) + (if (captured != null) 28 else 0) +
                    (if (move.to.rank in (if (board.sideToMove == PieceColor.WHITE) 4..7 else 0..3)) 15 else 0)
            BotPersonality.DEFENSIVE_PLAYER ->
                (if (move.isCastling) 45 else 0) + (if (moving?.type == PieceType.PAWN && centerSq) 12 else 0) -
                    (if (after.isSquareAttacked(move.to, board.sideToMove.opposite) && captured == null) 25 else 0)
            BotPersonality.POSITIONAL_PLAYER ->
                (if (centerSq) 24 else 0) + (if (move.isCastling) 30 else 0) +
                    (if (moving?.type in setOf(PieceType.KNIGHT, PieceType.BISHOP) && move.from.rank in listOf(0, 7)) 22 else 0)
            BotPersonality.TACTICAL_MASTER ->
                (if (givesCheck) 38 else 0) + (if (captured != null) 32 else 0) + (if (move.promotion != null) 60 else 0)
            BotPersonality.ENDGAME_SPECIALIST ->
                (if (captured != null && moving != null && captured.type.materialCp >= moving.type.materialCp) 36 else 0)
            BotPersonality.HUMAN_LIKE_OPPONENT ->
                (if (move.isCastling) 25 else 0) + (if (centerSq) 12 else 0)
            else -> 0
        }
    }

    private fun heuristicMoveScore(board: ChessBoard, move: Move): Int {
        val cap = board.pieceAt(move.to)?.type?.materialCp ?: 0
        val promo = move.promotion?.materialCp ?: 0
        val center = if (move.to.file in 2..5 && move.to.rank in 2..5) 18 else 0
        return (cap / 4) + (promo / 3) + center + (if (move.isCastling) 35 else 0)
    }

    private fun fallbackHeuristicAnalysis(fen: String, multiPv: Int): EngineAnalysisResult {
        val board = runCatching { ChessBoard.fromFen(fen) }.getOrElse { ChessBoard.standardStartingBoard() }
        val legal = board.generateLegalMoves()
        val scored = legal.map { mv ->
            val next = board.makeMove(mv)
            val mat = -next.materialBalanceCp(next.sideToMove)
            val bonus = heuristicMoveScore(board, mv)
            mv to (mat + bonus)
        }.sortedByDescending { it.second }

        val pvs = scored.take(multiPv.coerceAtLeast(1)).mapIndexed { index, (mv, cp) ->
            val wdlWin = (EvalScore(centipawns = cp).winProbability() * 1000).roundToInt().coerceIn(0, 1000)
            val wdlLoss = 1000 - wdlWin
            PrincipalVariation(
                multiPvRank = index + 1,
                depth = 6,
                selDepth = 8,
                score = EvalScore(centipawns = cp),
                wdl = WdlProbabilities(wdlWin, 0, wdlLoss),
                pvUciMoves = listOf(mv.toUci(board.isChess960))
            )
        }
        return EngineAnalysisResult(
            fen = fen,
            depthReached = 6,
            bestMoveUci = pvs.firstOrNull()?.pvUciMoves?.firstOrNull(),
            ponderMoveUci = null,
            lines = pvs
        )
    }

    private fun awaitReadyLocked() {
        bridge.sendCommand("isready")
        val deadline = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < deadline) {
            val line = bridge.pollOutputLine(50) ?: continue
            if (line.trim() == "readyok") return
        }
    }

    private fun drainUntilBestMoveOrReadyLocked() {
        bridge.sendCommand("isready")
        val deadline = System.nanoTime() + 2_000_000_000L
        while (System.nanoTime() < deadline) {
            val line = bridge.pollOutputLine(35) ?: continue
            if (line.startsWith("bestmove ") || line.trim() == "readyok") return
        }
    }

    private fun stageBundledNnueAsset(assetFileName: String): String {
        val ctx = context ?: return assetFileName
        val outDir = File(ctx.filesDir, "engine_nets").apply { mkdirs() }
        val outFile = File(outDir, assetFileName)
        if (!outFile.exists() || outFile.length() < 1_000_000L) {
            ctx.assets.open("engine/$assetFileName").use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        return outFile.absolutePath
    }

    fun shutdown() {
        if (NativeStockfishBridge.isNativeLibraryAvailable && initialized) {
            bridge.shutdownSession()
            initialized = false
        }
    }
}
