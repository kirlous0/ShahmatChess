package com.shahmat.chess.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRulesCoreTest {

    @Test
    fun `standard perft depth 1 to 3 matches exact FIDE node counts`() {
        val board = ChessBoard.standardStartingBoard()
        assertEquals(20L, board.perft(1))
        assertEquals(400L, board.perft(2))
        assertEquals(8902L, board.perft(3))
    }

    @Test
    fun `kiwipete tactical position perft depth 2 matches 2039 nodes`() {
        val kiwipete = ChessBoard.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        assertEquals(48L, kiwipete.perft(1))
        assertEquals(2039L, kiwipete.perft(2))
    }

    @Test
    fun `castling blocked when in check or passing through attacked square`() {
        // White king e1, rook h1, black rook attacks f1 -> O-O illegal, O-O-O legal
        val board = ChessBoard.fromFen("4k3/8/8/8/8/5r2/8/R3K2R w KQ - 0 1")
        val legals = board.generateLegalMoves()
        assertFalse(legals.any { it.isCastling && it.isKingsideCastling })
        assertTrue(legals.any { it.isCastling && !it.isKingsideCastling })

        // In check on e1 -> neither castling allowed
        val checked = ChessBoard.fromFen("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertFalse(checked.generateLegalMoves().any { it.isCastling })
    }

    @Test
    fun `en passant capture AND horizontal pin illegality enforced`() {
        // Legal en passant: White e5, Black plays d7-d5
        var b = ChessBoard.fromFen("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1")
        b = b.makeMove(b.findLegalMoveFromUci("d7d5")!!)
        val epMove = b.findLegalMoveFromUci("e5d6")
        assertNotNull(epMove)
        assertTrue(epMove!!.isEnPassant)
        val afterEp = b.makeMove(epMove)
        assertNull(afterEp.pieceAt(Square.fromAlgebraic("d5")!!))
        assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), afterEp.pieceAt(Square.fromAlgebraic("d6")!!))

        // Illegal horizontal-pin en passant: White Ka5, Pe5; Black Pd5, Rh5, Ke8 -> exd6 exposes Ka5 to Rh5!
        val pinnedEp = ChessBoard.fromFen("4k3/8/8/K2pP2r/8/8/8/8 w - d6 0 1")
        assertNull(pinnedEp.findLegalMoveFromUci("e5d6"))
    }

    @Test
    fun `pawn promotion generates all four piece types`() {
        val board = ChessBoard.fromFen("7k/4P3/8/8/8/8/8/4K3 w - - 0 1")
        val promos = board.generateLegalMoves().filter { it.from == Square.fromAlgebraic("e7") }
        assertEquals(4, promos.size)
        val types = promos.mapNotNull { it.promotion }.toSet()
        assertEquals(setOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT), types)
    }

    @Test
    fun `scholars mate and stalemate and insufficient material and 50 move and threefold`() {
        // Fool's mate
        var b = ChessBoard.standardStartingBoard()
        for (san in listOf("f3", "e5", "g4", "Qh4#")) {
            b = b.makeMove(SanPgnCodec.parseSan(b, san)!!)
        }
        assertEquals(GameTermination.CHECKMATE_BLACK_WINS, b.gameTermination())

        // Stalemate
        val stale = ChessBoard.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameTermination.STALEMATE, stale.gameTermination())

        // Insufficient material (K+B vs K+B on same color)
        val insuff = ChessBoard.fromFen("4k3/8/8/3b4/8/5B2/8/4K3 w - - 0 1")
        assertEquals(GameTermination.DRAW_INSUFFICIENT_MATERIAL, insuff.gameTermination())

        // 50-move rule (100 half-moves)
        val fifty = ChessBoard.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 100 60")
        assertEquals(GameTermination.DRAW_FIFTY_MOVE_RULE, fifty.gameTermination())

        // Threefold repetition
        var rep = ChessBoard.standardStartingBoard()
        val cycle = listOf("Nf3", "Nf6", "Ng1", "Ng8", "Nf3", "Nf6", "Ng1", "Ng8")
        for (san in cycle) {
            rep = rep.makeMove(SanPgnCodec.parseSan(rep, san)!!)
        }
        assertEquals(GameTermination.DRAW_THREEFOLD_REPETITION, rep.gameTermination())
    }

    @Test
    fun `chess960 scharnagl 518 equals standard startpos and arbitrary chess960 castling works`() {
        val b518 = ChessBoard.chess960Board(518)
        assertTrue(b518.toFen().startsWith("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w "))

        // Chess960 corner castling: King on b1, Rook on a1 -> O-O-O lands King on c1 and Rook on d1!
        val c960 = ChessBoard.fromFen("4k3/8/8/8/8/8/8/RK5R w AH - 0 1", isChess960 = true)
        val qCastle = SanPgnCodec.parseSan(c960, "O-O-O")
        assertNotNull(qCastle)
        val after = c960.makeMove(qCastle!!)
        assertEquals(Piece(PieceColor.WHITE, PieceType.KING), after.pieceAt(Square.fromAlgebraic("c1")!!))
        assertEquals(Piece(PieceColor.WHITE, PieceType.ROOK), after.pieceAt(Square.fromAlgebraic("d1")!!))
    }

    @Test
    fun `pgn export and import roundtrip preserves moves accurately`() {
        var b = ChessBoard.standardStartingBoard()
        val moves = mutableListOf<Move>()
        for (san in listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6")) {
            val mv = SanPgnCodec.parseSan(b, san)!!
            moves.add(mv)
            b = b.makeMove(mv)
        }
        val pgn = SanPgnCodec.exportPgn("Player", "SHAHMAT Bot", "2026.11.27", moves = moves, termination = GameTermination.ONGOING)
        val parsed = SanPgnCodec.parsePgn(pgn)
        assertEquals(10, parsed.moves.size)
        assertEquals(moves, parsed.moves)
    }
}
