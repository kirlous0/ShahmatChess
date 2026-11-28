package com.shahmat.chess.ui

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardBadgeAnchorCalculatorTest {

    @Test
    fun `badge stays strictly inside board bounds on all 64 squares across compact and tablet sizes`() {
        for (boardSize in listOf(280f, 360f, 720f)) {
            val cellPx = boardSize / 8f
            val badgeDiameter = (cellPx * 0.36f).coerceIn(18f, 34f)
            val radius = badgeDiameter * 0.5f

            for (idx in 0..63) {
                val sq = Square(idx)
                val cx = sq.file * cellPx + cellPx * 0.5f
                val cy = (7 - sq.rank) * cellPx + cellPx * 0.5f
                val (bx, by) = BoardBadgeAnchorCalculator.computeAnchoredBadgeCenter(
                    squareCenterX = cx,
                    squareCenterY = cy,
                    cellPx = cellPx,
                    boardSizePx = boardSize,
                    badgeDiameterPx = badgeDiameter
                )
                assertTrue("Left clip on ${sq.toAlgebraic()}", bx - radius >= 0f)
                assertTrue("Right clip on ${sq.toAlgebraic()}", bx + radius <= boardSize)
                assertTrue("Top clip on ${sq.toAlgebraic()}", by - radius >= 0f)
                assertTrue("Bottom clip on ${sq.toAlgebraic()}", by + radius <= boardSize)
            }
        }
    }

    @Test
    fun `castling badge resolves to king destination square g1 or c1 even in Chess960`() {
        val board = ChessBoard.fromFen("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1")
        val kingSideCastle = Move(from = Square.fromAlgebraic("e1")!!, to = Square.fromAlgebraic("h1")!!, isCastling = true)
        val queenSideCastle = Move(from = Square.fromAlgebraic("e1")!!, to = Square.fromAlgebraic("a1")!!, isCastling = true)

        assertEquals(Square.fromAlgebraic("g1"), BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, kingSideCastle))
        assertEquals(Square.fromAlgebraic("c1"), BoardBadgeAnchorCalculator.resolveBadgeTargetSquare(board, queenSideCastle))
    }
}
