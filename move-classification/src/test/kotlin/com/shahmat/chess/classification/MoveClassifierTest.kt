package com.shahmat.chess.classification

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.engine.EngineAnalysisResult
import com.shahmat.chess.engine.EvalScore
import com.shahmat.chess.engine.PrincipalVariation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveClassifierTest {

    private fun analysis(bestUci: String, cp1: Int, secondUci: String? = null, cp2: Int? = null, mate1: Int? = null): EngineAnalysisResult {
        val pvs = mutableListOf(
            PrincipalVariation(1, 12, 16, EvalScore(centipawns = if (mate1 == null) cp1 else null, mateInMoves = mate1), pvUciMoves = listOf(bestUci))
        )
        if (secondUci != null && cp2 != null) {
            pvs.add(PrincipalVariation(2, 12, 16, EvalScore(centipawns = cp2), pvUciMoves = listOf(secondUci)))
        }
        return EngineAnalysisResult("", 12, bestUci, null, pvs)
    }

    @Test
    fun `test all 11 move classifications fire accurately under verified conditions`() {
        val start = ChessBoard.standardStartingBoard()
        val e4 = SanPgnCodec.parseSan(start, "e4")!!
        val afterE4 = start.makeMove(e4)

        // 1. BOOK
        val bookRes = MoveClassifier.classifyMove(
            0, start, e4, afterE4,
            analysis("e2e4", 35), analysis("e7e5", -35),
            isBookMove = true
        )
        assertEquals(MoveCategory.BOOK, bookRes.category)

        // 2. FORCED (King in check with only 1 legal escape square)
        val forcedBoard = ChessBoard.fromFen("7k/8/8/8/8/8/6q1/7K w - - 0 1") // actually stalemate? Let's put rook checking h1 with g1 only escape:
        val singleLegalBoard = ChessBoard.fromFen("6rk/8/8/8/8/8/7P/6KR w - - 0 1") // White king g1 in check from g8, only Kf1/Kf2? Wait: put pawns f1,f2,h2!
        val exactForced = ChessBoard.fromFen("7r/8/8/8/8/8/5PPP/5RK1 b - - 0 1") // Let's check exact 1-move position:
        val oneMoveFen = ChessBoard.fromFen("7k/5Q2/7K/8/8/8/8/8 b - - 0 1") // Black Kh8, Qf7, Kh6 -> only Bg8? No, Kh8 has NO moves? Wait: Qf7 covers g8,g7,h7 -> stalemate. Put Qf6+!
        val checkOneEscape = ChessBoard.fromFen("7k/8/5Q1K/8/8/8/8/8 b - - 0 1") // Qf6+ checks Kh8, Kh6 covers g7,h7 -> ONLY Kg8 is legal!
        assertEquals(1, checkOneEscape.generateLegalMoves().size)
        val kg8 = checkOneEscape.generateLegalMoves().first()
        val forcedRes = MoveClassifier.classifyMove(
            10, checkOneEscape, kg8, checkOneEscape.makeMove(kg8),
            analysis("h8g8", -900), analysis("f6g7", 900)
        )
        assertEquals(MoveCategory.FORCED, forcedRes.category)

        // 3. BRILLIANT (!!): Sound knight sacrifice on f7/e6 leaving Knight attacked while maintaining +220cp!
        val sacBoard = ChessBoard.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4")
        val nxf7 = sacBoard.findLegalMoveFromUci("c4f7")!! // Bishop sacrifice Bxf7+! Attacked by Ke8, sacrifices 330cp for 100cp!
        val brilliantRes = MoveClassifier.classifyMove(
            7, sacBoard, nxf7, sacBoard.makeMove(nxf7),
            analysis("c4f7", 210), analysis("e8f7", -205)
        )
        assertEquals(MoveCategory.BRILLIANT, brilliantRes.category)

        // 4. GREAT (!): Unique winning move where 2nd best drops from +240cp to -40cp
        val greatRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("e2e4", 240, "d2d4", -40), analysis("e7e5", -235),
            isBookMove = false
        )
        assertEquals(MoveCategory.GREAT, greatRes.category)

        // 5. BEST
        val bestRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("e2e4", 40, "d2d4", 35), analysis("e7e5", -38)
        )
        assertEquals(MoveCategory.BEST, bestRes.category)

        // 6. EXCELLENT (~1.8% WP loss: +40cp -> +20cp when d2d4 was best)
        val excRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 40), analysis("e7e5", -20)
        )
        assertEquals(MoveCategory.EXCELLENT, excRes.category)

        // 7. GOOD (~4.0% WP loss: +50cp -> +5cp)
        val goodRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 50), analysis("e7e5", -5)
        )
        assertEquals(MoveCategory.GOOD, goodRes.category)

        // 8. INACCURACY (~8.0% WP loss: +60cp -> -30cp)
        val inaccRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 60), analysis("e7e5", 30)
        )
        assertEquals(MoveCategory.INACCURACY, inaccRes.category)

        // 9. MISTAKE (~15% WP loss: +80cp -> -90cp)
        val mistakeRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 80), analysis("e7e5", 90)
        )
        assertEquals(MoveCategory.MISTAKE, mistakeRes.category)

        // 10. MISS (Opponent blundered leaving +320cp, mover played e4 returning to +10cp equal)
        val missRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 320), analysis("e7e5", -10),
            previousPlyOpponentBlundered = true
        )
        assertEquals(MoveCategory.MISS, missRes.category)

        // 11. BLUNDER (>20% WP loss: +100cp -> -350cp)
        val blunderRes = MoveClassifier.classifyMove(
            12, start, e4, afterE4,
            analysis("d2d4", 100), analysis("e7e5", 350)
        )
        assertEquals(MoveCategory.BLUNDER, blunderRes.category)

        val acc = MoveClassifier.computeAccuracyScore(listOf(bestRes, excRes, goodRes))
        assertTrue(acc in 85.0..100.0)
    }
}
