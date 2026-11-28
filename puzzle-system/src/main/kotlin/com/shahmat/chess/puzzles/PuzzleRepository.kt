package com.shahmat.chess.puzzles

import android.content.Context
import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.engine.StockfishEngineService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlin.math.abs

@Serializable
enum class PuzzleCategory(val titleEn: String, val titleAr: String) {
    MATE_IN_1("Mate in 1", "مات في نقلة واحدة"),
    MATE_IN_2("Mate in 2", "مات في نقلتين"),
    MATE_IN_3("Mate in 3", "مات في 3 نقلات"),
    MATE_IN_4_PLUS("Mate in 4+", "مات في 4 نقلات فأكثر"),
    FORK("Fork", "الشوكة التكتيكية"),
    PIN("Pin", "الربط التكتيكي"),
    SKEWER("Skewer", "السيخ التكتيكي"),
    DISCOVERED_ATTACK("Discovered Attack", "الهجوم المكشوف"),
    DEFLECTION("Deflection", "الإلهاء والإبعاد"),
    ATTRACTION("Attraction", "الاستدراج"),
    SACRIFICE("Sacrifice", "التضحية التكتيكية"),
    DEFENSIVE_TACTICS("Defensive Tactics", "التكتيك الدفاعي"),
    ENDGAME_PUZZLES("Endgame Puzzles", "ألغاز النهايات"),
    POSITIONAL_PUZZLES("Positional Puzzles", "ألغاز استراتيجية"),
    ADVANCED_COMBINATIONS("Advanced Combinations", "تركيبات متقدمة")
}

@Serializable
enum class PuzzlePlaySubMode(val titleEn: String, val titleAr: String) {
    STANDARD("Rated Puzzles", "حل الألغاز المصنفة"),
    PUZZLE_RUSH("Puzzle Rush (3 Min)", "سباق الألغاز السريع (3 دقائق)"),
    PUZZLE_SURVIVAL("Puzzle Survival (3 Lives)", "تحدي البقاء (3 محاولات)"),
    PUZZLE_STREAK("Puzzle Streak", "سلسلة الحل المتصاعدة"),
    DAILY_OFFLINE("Daily Offline Puzzle", "لغز اليوم دون إنترنت")
}

@Serializable
data class ChessPuzzle(
    val id: String,
    val fen: String,
    val moves: List<String>, // moves[0] = opponent setup move, moves[1], moves[3]... = player's required solution
    val rating: Int,
    val category: String,
    val themes: List<String> = emptyList(),
    val xp: Int = 20,
    val explainAr: String,
    val explainEn: String
) {
    fun parsedCategory(): PuzzleCategory =
        runCatching { PuzzleCategory.valueOf(category) }.getOrDefault(PuzzleCategory.FORK)

    fun playerTargetLevel(isArabic: Boolean): String = when {
        rating < 1100 -> if (isArabic) "مبتدئ (800–1100)" else "Beginner (800–1100)"
        rating < 1550 -> if (isArabic) "متوسط (1100–1550)" else "Intermediate (1100–1550)"
        rating < 2000 -> if (isArabic) "متقدم (1550–2000)" else "Advanced (1550–2000)"
        else -> if (isArabic) "خبير / ماستر (2000+)" else "Master (2000+)"
    }
}

class PuzzleRepository(
    private val context: Context,
    private val engineService: StockfishEngineService
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedPuzzles: List<ChessPuzzle>? = null

    suspend fun getAllPuzzles(): List<ChessPuzzle> = withContext(Dispatchers.IO) {
        cachedPuzzles ?: run {
            val txt = context.assets.open("puzzles/verified_puzzles.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<ChessPuzzle>>(txt).also { cachedPuzzles = it }
        }
    }

    suspend fun getPuzzlesByCategory(category: PuzzleCategory?): List<ChessPuzzle> {
        val all = getAllPuzzles()
        return if (category == null) all else all.filter { it.category == category.name }
    }

    suspend fun getDailyOfflinePuzzle(date: LocalDate = LocalDate.now()): ChessPuzzle {
        val all = getAllPuzzles()
        val index = abs(date.toEpochDay().toInt() * 31 + 7) % all.size
        return all[index]
    }

    suspend fun getStreakSequence(): List<ChessPuzzle> {
        return getAllPuzzles().sortedBy { it.rating }.chunked(12).mapNotNull { it.firstOrNull() }
    }

    /**
     * Progressive 3-Stage Hints for a puzzle at `solutionStepIndex` (1, 3, 5...):
     * Stage 1: Tactical Theme Cue
     * Stage 2: Exact Starting Square & Piece to Move
     * Stage 3: Full SAN Move Explanation
     */
    fun getProgressiveHint(
        puzzle: ChessPuzzle,
        currentBoard: ChessBoard,
        solutionMoveIndex: Int,
        hintStage: Int,
        isArabic: Boolean
    ): String {
        val expectedUci = puzzle.moves.getOrNull(solutionMoveIndex) ?: return ""
        val mv = currentBoard.findLegalMoveFromUci(expectedUci) ?: return ""
        val piece = currentBoard.pieceAt(mv.from)
        val san = SanPgnCodec.moveToSan(currentBoard, mv)
        val cat = puzzle.parsedCategory()

        return when (hintStage.coerceIn(1, 3)) {
            1 -> if (isArabic) {
                "تلميح 1 (الفكرة): ابحث عن تكتيك «${cat.titleAr}» — ${puzzle.explainAr}"
            } else {
                "Hint 1 (Theme): Look for a ${cat.titleEn} — ${puzzle.explainEn}"
            }
            2 -> if (isArabic) {
                "تلميح 2 (القطعة): حرّك القطعة الموجودة في المربع ${mv.from.toAlgebraic()} (${piece?.type?.name ?: ""})."
            } else {
                "Hint 2 (Piece): Focus on your ${piece?.type?.name?.lowercase() ?: "piece"} on square ${mv.from.toAlgebraic()}."
            }
            else -> if (isArabic) {
                "تلميح 3 (الحل): النقلة الصحيحة هي $san (${mv.from.toAlgebraic()} ← ${mv.to.toAlgebraic()})."
            } else {
                "Hint 3 (Solution): Play $san (${mv.from.toAlgebraic()} -> ${mv.to.toAlgebraic()})."
            }
        }
    }

    /**
     * Offline Tactical Puzzle Generator:
     * Analyzes legal positions from a game or custom FEN using Stockfish MultiPV=2 and verifies
     * that there is a UNIQUE winning tactic (`PV1 - PV2 >= 210cp`), creating a playable verified puzzle!
     */
    suspend fun generateVerifiedPuzzleFromPosition(
        fenBeforeOpponentMove: String,
        opponentBlunderUci: String
    ): ChessPuzzle? = withContext(Dispatchers.IO) {
        val preBoard = runCatching { ChessBoard.fromFen(fenBeforeOpponentMove) }.getOrNull() ?: return@withContext null
        val oppMove = preBoard.findLegalMoveFromUci(opponentBlunderUci) ?: return@withContext null
        val tacticalBoard = preBoard.makeMove(oppMove)
        if (tacticalBoard.gameTermination().isGameOver) return@withContext null

        val analysis = engineService.analyzeFixed(tacticalBoard.toFen(), depth = 11, multiPv = 2)
        val pv1 = analysis.lines.getOrNull(0) ?: return@withContext null
        val pv2 = analysis.lines.getOrNull(1)

        val cp1 = pv1.score.mateInMoves?.let { if (it > 0) 3000 else -3000 } ?: (pv1.score.centipawns ?: 0)
        val cp2 = pv2?.let { it.score.mateInMoves?.let { m -> if (m > 0) 3000 else -3000 } ?: (it.score.centipawns ?: 0) } ?: -999

        if (cp1 < 200 || (cp1 - cp2) < 200) {
            return@withContext null // Position does not have a unique forced tactical solution
        }

        val solutionMoves = mutableListOf(opponentBlunderUci)
        solutionMoves.addAll(pv1.pvUciMoves.take(3))
        if (solutionMoves.size < 2) return@withContext null

        val cat = if (pv1.score.mateInMoves != null && pv1.score.mateInMoves!! > 0) {
            when (pv1.score.mateInMoves) {
                1 -> PuzzleCategory.MATE_IN_1
                2 -> PuzzleCategory.MATE_IN_2
                3 -> PuzzleCategory.MATE_IN_3
                else -> PuzzleCategory.MATE_IN_4_PLUS
            }
        } else {
            PuzzleCategory.SACRIFICE
        }

        ChessPuzzle(
            id = "gen_${System.currentTimeMillis() % 100000}",
            fen = fenBeforeOpponentMove,
            moves = solutionMoves,
            rating = 1500,
            category = cat.name,
            themes = listOf("generated", "verified"),
            xp = 30,
            explainAr = "لغز مولّد محليًا من موقف حقيقي بتحقق محرك Stockfish (أفضلية وحيدة حاسمة).",
            explainEn = "Locally generated tactical puzzle verified by Stockfish MultiPV uniqueness check."
        )
    }
}
