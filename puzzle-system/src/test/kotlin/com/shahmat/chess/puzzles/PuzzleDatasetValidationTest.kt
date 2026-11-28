package com.shahmat.chess.puzzles

import com.shahmat.chess.core.ChessBoard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PuzzleDatasetValidationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `all 1500 bundled puzzles have legal FENs legal move sequences and bilingual explanations`() {
        val assetFile = sequenceOf(
            File("src/main/assets/puzzles/verified_puzzles.json"),
            File("puzzle-system/src/main/assets/puzzles/verified_puzzles.json")
        ).first { it.exists() }

        val puzzles = json.decodeFromString<List<ChessPuzzle>>(assetFile.readText())
        assertEquals(1500, puzzles.size)

        val seenIds = HashSet<String>()
        for (p in puzzles) {
            assertTrue("Duplicate puzzle id ${p.id}", seenIds.add(p.id))
            assertTrue("Puzzle ${p.id} must have >= 2 moves", p.moves.size >= 2)
            assertTrue("Puzzle ${p.id} missing Arabic explanation", p.explainAr.isNotBlank())
            assertTrue("Puzzle ${p.id} missing English explanation", p.explainEn.isNotBlank())
            assertTrue("Puzzle ${p.id} rating out of range (${p.rating})", p.rating in 300..3300)

            var board = ChessBoard.fromFen(p.fen)
            for ((stepIdx, uci) in p.moves.withIndex()) {
                val legalMove = board.findLegalMoveFromUci(uci)
                assertNotNull("Illegal move $uci at step $stepIdx in puzzle ${p.id} (FEN: ${p.fen})", legalMove)
                board = board.makeMove(legalMove!!)
            }
        }
    }
}
