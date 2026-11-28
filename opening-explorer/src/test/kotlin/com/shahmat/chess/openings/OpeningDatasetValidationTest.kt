package com.shahmat.chess.openings

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OpeningDatasetValidationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `all 3865 bundled ECO openings replay cleanly as legal SAN moves from standard start`() {
        val assetFile = sequenceOf(
            File("src/main/assets/openings/eco_openings.json"),
            File("opening-explorer/src/main/assets/openings/eco_openings.json")
        ).first { it.exists() }

        val openings = json.decodeFromString<List<EcoOpeningEntry>>(assetFile.readText())
        assertEquals(3865, openings.size)

        for (op in openings) {
            assertTrue("Opening ${op.id} missing ECO code", op.eco.length == 3)
            assertTrue("Opening ${op.id} missing English name", op.nameEn.isNotBlank())
            assertTrue("Opening ${op.id} missing Arabic name", op.nameAr.isNotBlank())
            assertTrue("Opening ${op.id} has empty SAN list", op.sanMoves.isNotEmpty())

            var board = ChessBoard.standardStartingBoard()
            for ((ply, san) in op.sanMoves.withIndex()) {
                val move = SanPgnCodec.parseSan(board, san)
                assertNotNull("Illegal SAN '$san' at ply $ply in opening ${op.id} (${op.nameEn})", move)
                board = board.makeMove(move!!)
            }
        }
    }

    @Test
    fun `all bundled famous opening traps have valid FENs and bilingual lessons`() {
        val trapsFile = sequenceOf(
            File("src/main/assets/openings/opening_traps.json"),
            File("opening-explorer/src/main/assets/openings/opening_traps.json")
        ).first { it.exists() }

        val traps = json.decodeFromString<List<OpeningTrapEntry>>(trapsFile.readText())
        assertTrue(traps.isNotEmpty())
        for (trap in traps) {
            val board = ChessBoard.fromFen(trap.fenAfterSetup)
            assertTrue(trap.lessonEn.isNotBlank() && trap.lessonAr.isNotBlank())
            assertNotNull(board)
        }
    }
}
