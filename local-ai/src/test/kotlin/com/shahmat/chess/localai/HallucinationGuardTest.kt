package com.shahmat.chess.localai

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.SanPgnCodec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HallucinationGuardTest {

    @Test
    fun `accepts grounded coaching text and rejects hallucinated moves or inverted evaluations`() {
        val before = ChessBoard.standardStartingBoard()
        val e4 = SanPgnCodec.parseSan(before, "e4")!!
        val after = before.makeMove(e4)

        val validText = "Excellent central control with e4! Developing Nf3 next supports d4."
        assertTrue(
            HallucinationGuard.verifyGroundedOutput(
                generatedText = validText,
                boardBefore = before,
                boardAfter = after,
                verifiedAllowedSans = setOf("e4", "d4", "Nf3", "e5", "c5"),
                whiteEvalPawns = 0.35
            )
        )

        // Hallucinated illegal move Qxe8+ on move 1 -> MUST be rejected!
        val hallucinatedMove = "Great move! Now you threaten Qxe8+ immediately."
        assertFalse(
            HallucinationGuard.verifyGroundedOutput(
                generatedText = hallucinatedMove,
                boardBefore = before,
                boardAfter = after,
                verifiedAllowedSans = setOf("e4", "e5"),
                whiteEvalPawns = 0.35
            )
        )

        // Inverted evaluation sign -> MUST be rejected!
        val invertedEval = "الأبيض يكسب بسهولة في هذا الموقف المتفوق تمامًا."
        assertFalse(
            HallucinationGuard.verifyGroundedOutput(
                generatedText = invertedEval,
                boardBefore = before,
                boardAfter = after,
                verifiedAllowedSans = setOf("e4"),
                whiteEvalPawns = -3.5
            )
        )
    }
}
