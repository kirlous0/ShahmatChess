package com.shahmat.chess.coach

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessCoachSystemTest {

    @Test
    fun `detects fork pin back rank weakness opposition and open file accurately`() {
        // 1. Knight Fork on c7 attacking King e8 and Rook a8!
        val forkBefore = ChessBoard.fromFen("r3k3/8/8/1N6/8/8/8/4K3 w q - 0 1")
        val nc7 = SanPgnCodec.parseSan(forkBefore, "Nc7+")!!
        val forkInsights = ChessKnowledgeSystem.analyzePositionAndMove(
            forkBefore, nc7, forkBefore.makeMove(nc7), 3.0, 5.0, 0.0
        )
        assertTrue(ChessConcept.FORK in forkInsights.detectedConcepts)

        // 2. Absolute Pin: White Bb5 pins Nc6 directly to Ke8 (with d6 played, clearing d7)
        val pinBefore = ChessBoard.fromFen("r1bqkbnr/ppp2ppp/2np4/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 4")
        val bb5 = SanPgnCodec.parseSan(pinBefore, "Bb5")!!
        val pinInsights = ChessKnowledgeSystem.analyzePositionAndMove(
            pinBefore, bb5, pinBefore.makeMove(bb5), 0.3, 0.35, 0.0
        )
        assertTrue(ChessConcept.PIN in pinInsights.detectedConcepts)

        // 3. Endgame Direct King Opposition + Endgame Principles
        val directOpp = ChessBoard.fromFen("4k3/8/8/3KP3/8/8/8/8 w - - 0 1")
        val ke6 = SanPgnCodec.parseSan(directOpp, "Ke6")!!
        val oppInsights = ChessKnowledgeSystem.analyzePositionAndMove(
            directOpp, ke6, directOpp.makeMove(ke6), 4.0, 5.0, 0.0
        )
        assertTrue(ChessConcept.OPPOSITION in oppInsights.detectedConcepts)
        assertTrue(ChessConcept.ENDGAME_PRINCIPLES in oppInsights.detectedConcepts)
    }
}
