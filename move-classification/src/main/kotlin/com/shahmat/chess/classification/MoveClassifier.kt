package com.shahmat.chess.classification

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceType
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.engine.EngineAnalysisResult
import com.shahmat.chess.engine.EvalScore
import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Original SHAHMAT Win-Probability & Structural Move Classification System.
 * Evaluates moves across all 11 pedagogical categories using unified search budgets,
 * expected match-points / win-probability impact, forced-move detection, opening book membership,
 * sound material sacrifice verification, and player-strength context scaling.
 *
 * Independent original algorithm authored for SHAHMAT; does not copy or claim identity
 * with any proprietary third-party service's move-classification code.
 */
@Serializable
enum class MoveCategory(
    val symbol: String,
    val titleEn: String,
    val titleAr: String,
    val hexColor: Long,
    val animationStyle: String
) {
    BRILLIANT("!!", "Brilliant", "بارعة جدًا", 0xFF26C6DA, "DIAMOND_BURST"),
    GREAT("!", "Great", "رائعة", 0xFF42A5F5, "RADIANT_PULSE"),
    BEST("★", "Best", "الأفضل", 0xFF66BB6A, "PRECISION_POP"),
    EXCELLENT("✓", "Excellent", "ممتازة", 0xFF81C784, "SMOOTH_GLOW"),
    GOOD("•", "Good", "جيدة", 0xFFA5D6A7, "SUBTLE_NOD"),
    BOOK("📖", "Book", "افتتاحية نظرية", 0xFFD4AF37, "PAGE_FLIP"),
    FORCED("→", "Forced", "إجبارية", 0xFF90A4AE, "LOCK_SLIDE"),
    INACCURACY("?!", "Inaccuracy", "غير دقيقة", 0xFFFFCA28, "AMBER_SHIMMER"),
    MISTAKE("?", "Mistake", "خطأ", 0xFFFFA726, "ORANGE_SHAKE"),
    MISS("✕", "Miss", "فرصة ضائعة", 0xFFFF7043, "MISSED_RING"),
    BLUNDER("??", "Blunder", "خطأ فادح", 0xFFEF5350, "CRIMSON_SHOCK")
}

@Serializable
data class ClassifiedMove(
    val plyIndex: Int,
    val moveUci: String,
    val moveSan: String,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val category: MoveCategory,
    val winProbBefore: Double,
    val winProbAfter: Double,
    val winProbLoss: Double,
    val evalBeforeWhite: EvalScore,
    val evalAfterWhite: EvalScore,
    val reasonEn: String,
    val reasonAr: String
)

object MoveClassifier {

    /**
     * Classifies a played move given unified-depth engine analysis BEFORE and AFTER the move.
     * Note:
     * - `analysisBefore` is from `boardBefore.sideToMove` perspective (the mover).
     * - `analysisAfter` is from `boardAfter.sideToMove` perspective (the opponent!), so the mover's
     *   post-move evaluation is the negation of `analysisAfter.primaryEval`.
     */
    fun classifyMove(
        plyIndex: Int,
        boardBefore: ChessBoard,
        move: Move,
        boardAfter: ChessBoard,
        analysisBefore: EngineAnalysisResult,
        analysisAfter: EngineAnalysisResult,
        isBookMove: Boolean = false,
        previousPlyOpponentBlundered: Boolean = false,
        playerEstimatedElo: Int = 1500
    ): ClassifiedMove {
        val mover = boardBefore.sideToMove
        val moveSan = SanPgnCodec.moveToSan(boardBefore, move)
        val legalMoves = boardBefore.generateLegalMoves()

        val bestUci = analysisBefore.bestMoveUci ?: analysisBefore.lines.firstOrNull()?.pvUciMoves?.firstOrNull()
        val bestMoveObj = bestUci?.let { boardBefore.findLegalMoveFromUci(it) }
        val bestSan = bestMoveObj?.let { SanPgnCodec.moveToSan(boardBefore, it) }

        val moverEvalBefore = analysisBefore.primaryEval
        val oppEvalAfter = analysisAfter.primaryEval
        val moverEvalAfter = EvalScore(
            centipawns = oppEvalAfter.centipawns?.let { -it },
            mateInMoves = oppEvalAfter.mateInMoves?.let { -it }
        )

        // Terminal checkmate delivered on the board!
        val deliveredMate = boardAfter.generateLegalMoves().isEmpty() && boardAfter.isInCheck()
        val finalMoverEvalAfter = if (deliveredMate) EvalScore(mateInMoves = 0).let { EvalScore(mateInMoves = 1) } else moverEvalAfter

        val wpBefore = moverEvalBefore.winProbability()
        val wpAfter = if (deliveredMate) 1.0 else finalMoverEvalAfter.winProbability()
        val wpLoss = (wpBefore - wpAfter).coerceAtLeast(0.0)

        val evalBeforeWhite = moverEvalBefore.toWhitePerspective(mover)
        val evalAfterWhite = if (deliveredMate) {
            EvalScore(mateInMoves = if (mover == com.shahmat.chess.core.PieceColor.WHITE) 1 else -1)
        } else {
            finalMoverEvalAfter.toWhitePerspective(mover)
        }

        // 1. FORCED MOVE: only 1 legal move existed
        if (legalMoves.size == 1) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.FORCED,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = 0.0,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "$moveSan was the only legal move available in this position.",
                reasonAr = "النقلة $moveSan هي النقلة القانونية الوحيدة المتاحة في هذا الوضع."
            )
        }

        // 2. BOOK MOVE: theoretical opening line in early phase without losing advantage
        if (isBookMove && boardBefore.fullMoveNumber <= 14 && wpLoss <= 0.035) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.BOOK,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "$moveSan follows established opening theory with sound piece development.",
                reasonAr = "النقلة $moveSan تتبع نظرية الافتتاحيات المعتمدة وتحقق انتشارًا سليمًا."
            )
        }

        val isEngineTopChoice = bestMoveObj != null && bestMoveObj.from == move.from &&
            bestMoveObj.to == move.to && bestMoveObj.promotion == move.promotion

        // Detect sound sacrifice for BRILLIANT (!!):
        // Mover invests material or leaves a valuable piece attacked by a lower-value defender while maintaining winning/strong eval!
        val sacrificedSoundly = isSoundSacrifice(boardBefore, move, boardAfter, wpBefore, wpAfter, wpLoss)
        if (sacrificedSoundly) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.BRILLIANT,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "Brilliant sacrifice! $moveSan invests material soundly to unleash decisive tactical pressure.",
                reasonAr = "تضحية بارعة (!!)! النقلة $moveSan تضحي بالمادة بشكل محسوب لخلق ضغط تكتيكي حاسم."
            )
        }

        // Detect GREAT (!): finding the ONLY winning/saving move where 2nd-best line drops >= 14% win probability!
        val secondPvScore = analysisBefore.lines.getOrNull(1)?.score
        val uniquenessGap = if (secondPvScore != null) {
            (moverEvalBefore.winProbability() - secondPvScore.winProbability()).coerceAtLeast(0.0)
        } else 0.0

        if ((isEngineTopChoice || wpLoss <= 0.012) && uniquenessGap >= 0.14 && wpAfter >= 0.42) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.GREAT,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "Critical find! $moveSan was the only move preserving your advantage in a sharp position.",
                reasonAr = "نقلة رائعة (!)! $moveSan كانت النقلة الدقيقة الوحيدة للحفاظ على التفوق في موقف حرج."
            )
        }

        // Context scaling: slightly gentler thresholds at beginner Elo, stricter at Master Elo
        val contextScale = when {
            playerEstimatedElo < 900 -> 1.15
            playerEstimatedElo > 2200 -> 0.90
            else -> 1.0
        }

        // 3. BEST / EXCELLENT / GOOD
        if (isEngineTopChoice || deliveredMate || wpLoss <= 0.008 * contextScale) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.BEST,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "$moveSan is the engine's best continuation.",
                reasonAr = "النقلة $moveSan هي أفضل نقلة في هذا الموقف وفق تحليل المحرك."
            )
        }

        if (wpLoss <= 0.026 * contextScale) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.EXCELLENT,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "$moveSan is an excellent move keeping nearly full position strength (${bestSan ?: moveSan} was slightly more precise).",
                reasonAr = "النقلة $moveSan ممتازة وتحافظ على قوة الموقف تقريبًا (كانت ${bestSan ?: moveSan} أدق قليلًا)."
            )
        }

        if (wpLoss <= 0.058 * contextScale) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.GOOD,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "$moveSan is a solid playable move, though ${bestSan ?: "another plan"} offered more active pressure.",
                reasonAr = "النقلة $moveSan جيدة ومتزنة، مع أن ${bestSan ?: "خطة بديلة"} كانت تمنح نشاطًا أكبر."
            )
        }

        // 4. MISS: Opponent just erred leaving a tactical win (wpBefore >= 0.72), mover missed it and returned to roughly equal (0.38..0.60)
        val missedForcedMate = moverEvalBefore.mateInMoves != null && moverEvalBefore.mateInMoves!! > 0 &&
            (finalMoverEvalAfter.mateInMoves == null || finalMoverEvalAfter.mateInMoves!! <= 0) && wpAfter >= 0.45

        if (missedForcedMate || (previousPlyOpponentBlundered && wpBefore >= 0.70 && wpAfter in 0.36..0.58 && wpLoss >= 0.14)) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.MISS,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "Missed opportunity! ${bestSan ?: "A tactical blow"} punished the opponent's weakness decisively.",
                reasonAr = "فرصة ضائعة! كانت النقلة ${bestSan ?: "التكتيكية"} تستغل خطأ الخصم وتحسم التفوق."
            )
        }

        // 5. BLUNDER (??): severe win-probability collapse (>20%) or stepping into forced mate!
        val steppedIntoMate = (moverEvalBefore.mateInMoves == null || moverEvalBefore.mateInMoves!! > 0) &&
            (finalMoverEvalAfter.mateInMoves != null && finalMoverEvalAfter.mateInMoves!! < 0)

        if (steppedIntoMate || wpLoss > 0.20 * contextScale) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.BLUNDER,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "Blunder! $moveSan severely damages your position; ${bestSan ?: "a safer defense"} was essential.",
                reasonAr = "خطأ فادح (??)! النقلة $moveSan تخسر أفضلية كبيرة أو مادة ثمينة؛ كان الأفضل لعب ${bestSan ?: "نقلة وقائية"}."
            )
        }

        // 6. MISTAKE (?): 10.5% < wpLoss <= 20%
        if (wpLoss > 0.105 * contextScale) {
            return ClassifiedMove(
                plyIndex = plyIndex,
                moveUci = move.toUci(boardBefore.isChess960),
                moveSan = moveSan,
                bestMoveUci = bestUci,
                bestMoveSan = bestSan,
                category = MoveCategory.MISTAKE,
                winProbBefore = wpBefore,
                winProbAfter = wpAfter,
                winProbLoss = wpLoss,
                evalBeforeWhite = evalBeforeWhite,
                evalAfterWhite = evalAfterWhite,
                reasonEn = "Mistake: $moveSan concedes significant ground compared to ${bestSan ?: "the best line"}.",
                reasonAr = "خطأ (?): النقلة $moveSan تمنح الخصم أفضلية ملموسة مقارنةً بالنقلة الأفضل ${bestSan ?: ""}."
            )
        }

        // 7. INACCURACY (?!): 5.8% < wpLoss <= 10.5%
        return ClassifiedMove(
            plyIndex = plyIndex,
            moveUci = move.toUci(boardBefore.isChess960),
            moveSan = moveSan,
            bestMoveUci = bestUci,
            bestMoveSan = bestSan,
            category = MoveCategory.INACCURACY,
            winProbBefore = wpBefore,
            winProbAfter = wpAfter,
            winProbLoss = wpLoss,
            evalBeforeWhite = evalBeforeWhite,
            evalAfterWhite = evalAfterWhite,
            reasonEn = "Inaccuracy: $moveSan is slightly passive; ${bestSan ?: "an active alternative"} kept better coordination.",
            reasonAr = "عدم دقة (?!): النقلة $moveSan أقل فعالية، وكان الأفضل لعب ${bestSan ?: "نقلة أنشط"}."
        )
    }

    private fun isSoundSacrifice(
        boardBefore: ChessBoard,
        move: Move,
        boardAfter: ChessBoard,
        wpBefore: Double,
        wpAfter: Double,
        wpLoss: Double
    ): Boolean {
        // Must keep strong evaluation, not lose WP, and not already be trivially up +6 pawns
        if (wpLoss > 0.025 || wpAfter < 0.56 || wpBefore > 0.94) return false
        val mover = boardBefore.sideToMove
        val movingPiece = boardBefore.pieceAt(move.from) ?: return false
        if (movingPiece.type == PieceType.PAWN || movingPiece.type == PieceType.KING) return false

        val capturedPiece = boardBefore.pieceAt(move.to)
        val capturedVal = capturedPiece?.type?.materialCp ?: 0

        // Check if moved piece landed on a square attacked by opponent where opponent can capture it for net material gain!
        val destAttackedByOpp = boardAfter.isSquareAttacked(move.to, mover.opposite)
        val defendedByMover = boardAfter.isSquareAttacked(move.to, mover)

        val directSacrifice = destAttackedByOpp && (
            (!defendedByMover && movingPiece.type.materialCp - capturedVal >= 200) ||
                (movingPiece.type.materialCp - capturedVal >= 300)
            )
        if (directSacrifice) return true

        // Or mover intentionally ignored an attacked minor/major piece elsewhere to launch a counter-blow!
        for (sqIdx in 0..63) {
            val sq = com.shahmat.chess.core.Square(sqIdx)
            if (sq == move.to) continue
            val p = boardAfter.pieceAt(sq) ?: continue
            if (p.color == mover && p.type.materialCp >= 320) {
                if (boardAfter.isSquareAttacked(sq, mover.opposite) && !boardAfter.isSquareAttacked(sq, mover)) {
                    if (capturedVal < p.type.materialCp) return true
                }
            }
        }
        return false
    }

    /**
     * Computes 0..100% Accuracy Score from Win-Probability losses across a player's moves.
     * Note: Accuracy measures move optimality relative to engine best moves, NOT Elo rating!
     */
    fun computeAccuracyScore(moves: List<ClassifiedMove>): Double {
        if (moves.isEmpty()) return 100.0
        val moveScores = moves.map { cm ->
            val lossPct = cm.winProbLoss * 100.0
            // Smooth exponential accuracy retention curve: 0% loss -> 100, 5% loss -> 82.6, 20% loss -> 41.7
            (103.1668 * kotlin.math.exp(-0.04354 * lossPct) - 3.1668).coerceIn(0.0, 100.0)
        }
        return (moveScores.average() * 10.0).let { kotlin.math.round(it) / 10.0 }
    }
}
