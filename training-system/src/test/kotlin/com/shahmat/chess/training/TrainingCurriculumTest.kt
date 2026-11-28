package com.shahmat.chess.training

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingCurriculumTest {

    @Test
    fun `all 6 theoretical endgame drills parse to valid legal ChessBoard positions`() {
        val drills = TrainingCurriculumCatalog.endgameDrills
        assertEquals(6, drills.size)
        for (drill in drills) {
            val board = ChessBoard.fromFen(drill.fen)
            assertTrue("Endgame ${drill.id} must have legal moves", board.generateLegalMoves().isNotEmpty())
        }
    }

    @Test
    fun `all analysis practice candidate moves are legal SAN moves in their FENs`() {
        val positions = TrainingCurriculumCatalog.analysisPracticePositions
        assertTrue(positions.isNotEmpty())
        for (pos in positions) {
            val board = ChessBoard.fromFen(pos.fen)
            for (candSan in pos.candidateSans) {
                val mv = SanPgnCodec.parseSan(board, candSan)
                assertNotNull("Candidate $candSan must be legal in ${pos.id}", mv)
            }
            assertTrue(pos.bestSan in pos.candidateSans)
        }
    }

    @Test
    fun `personalized journey highlights recurring player weakness`() {
        val stages = TrainingCurriculumCatalog.buildPersonalizedJourney("ENDGAME")
        assertEquals(6, stages.size)
        val endgameStage = stages.first { it.focusArea == "ENDGAME" }
        assertTrue(endgameStage.titleEn.contains("Priority Focus"))
        assertTrue(endgameStage.titleAr.contains("أولوية"))
    }
}
