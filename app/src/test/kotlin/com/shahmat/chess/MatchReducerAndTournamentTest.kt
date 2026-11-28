package com.shahmat.chess

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.GameTermination
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import com.shahmat.chess.core.Square
import com.shahmat.chess.engine.BotConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchReducerAndTournamentTest {

    @Test
    fun `Bug A regression - undo 2 plies vs Bot preserves chronological redo order and replays legally`() {
        val b0 = ChessBoard.standardStartingBoard()
        val e4 = b0.findLegalMoveFromUci("e2e4")!!
        val b1 = b0.makeMove(e4)
        val e5 = b1.findLegalMoveFromUci("e7e5")!!
        val b2 = b1.makeMove(e5)
        val nf3 = b2.findLegalMoveFromUci("g1f3")!!
        val b3 = b2.makeMove(nf3)
        val nc6 = b3.findLegalMoveFromUci("b8c6")!!
        val b4 = b3.makeMove(nc6)

        val stateAtMove2 = ActiveMatchState(
            mode = GameModeType.PLAY_VS_COMPUTER,
            playerColor = PieceColor.WHITE,
            boardHistory = listOf(b0, b1, b2, b3, b4),
            moveHistory = listOf(e4, e5, nf3, nc6),
            sanHistory = listOf("e4", "e5", "Nf3", "Nc6")
        )

        // Undo on White's turn pops BOTH Nf3 and Nc6 in chronological order [Nf3, Nc6]
        val afterUndo1 = MatchHistoryReducer.undo(stateAtMove2)
        assertEquals(listOf(e4, e5), afterUndo1.moveHistory)
        assertEquals(listOf(nf3, nc6), afterUndo1.redoStack)
        assertEquals(PieceColor.WHITE, afterUndo1.currentBoard.sideToMove)

        // Undo again pops [e4, e5], prepending chronologically -> [e4, e5, nf3, nc6]
        val afterUndo2 = MatchHistoryReducer.undo(afterUndo1)
        assertTrue(afterUndo2.moveHistory.isEmpty())
        assertEquals(listOf(e4, e5, nf3, nc6), afterUndo2.redoStack)

        // Redo extracts [e4, e5] legally in exact chronological order!
        val (toReplay1, remRedo1) = MatchHistoryReducer.extractValidRedoMoves(afterUndo2)
        assertEquals(listOf(e4, e5), toReplay1)
        assertEquals(listOf(nf3, nc6), remRedo1)
    }

    @Test
    fun `Bug A regression - 1 ply undo and redo in Local 2 Players updates autoFlip orientation`() {
        val b0 = ChessBoard.standardStartingBoard()
        val e4 = b0.findLegalMoveFromUci("e2e4")!!
        val b1 = b0.makeMove(e4)

        val twoPlayerState = ActiveMatchState(
            mode = GameModeType.LOCAL_2_PLAYERS,
            autoFlipTwoPlayer = true,
            isBoardFlipped = true, // Black to move
            boardHistory = listOf(b0, b1),
            moveHistory = listOf(e4),
            sanHistory = listOf("e4")
        )

        val undone = MatchHistoryReducer.undo(twoPlayerState)
        assertTrue(undone.moveHistory.isEmpty())
        assertFalse("Board should unflip back to White at bottom", undone.isBoardFlipped)
        assertEquals(listOf(e4), undone.redoStack)

        val (replay, rem) = MatchHistoryReducer.extractValidRedoMoves(undone)
        assertEquals(listOf(e4), replay)
        assertTrue(rem.isEmpty())
    }

    @Test
    fun `Bug A regression - illegal stale redo move is safely rejected`() {
        val b0 = ChessBoard.standardStartingBoard()
        val illegalBlackMoveOnWhiteTurn = com.shahmat.chess.core.Move(
            from = Square.fromAlgebraic("e7")!!,
            to = Square.fromAlgebraic("e5")!!
        )
        val corruptedState = ActiveMatchState(
            boardHistory = listOf(b0),
            redoStack = listOf(illegalBlackMoveOnWhiteTurn)
        )
        val (accepted, rem) = MatchHistoryReducer.extractValidRedoMoves(corruptedState)
        assertTrue(accepted.isEmpty())
        assertTrue(rem.isEmpty())
    }

    @Test
    fun `Bug B regression - Local 2P PGN player names never leak Bot name`() {
        val st2P = ActiveMatchState(
            mode = GameModeType.CLASSIC_CHESS,
            isTwoPlayerSubMode = true,
            whitePlayerName = "أحمد",
            blackPlayerName = "يوسف",
            botConfig = BotConfig(targetElo = 1800, botNameEn = "ShouldNotAppear")
        )
        val (w, b) = MatchHistoryReducer.resolvePlayerNames(st2P, "Default", isArabic = true)
        assertEquals("أحمد", w)
        assertEquals("يوسف", b)

        val b0 = ChessBoard.standardStartingBoard()
        val e4 = b0.findLegalMoveFromUci("e2e4")!!
        val pgn = SanPgnCodec.exportPgn(
            white = w,
            black = b,
            date = "2026.11.27",
            moves = listOf(e4),
            termination = GameTermination.ONGOING
        )
        assertTrue(pgn.contains("[White \"أحمد\"]"))
        assertTrue(pgn.contains("[Black \"يوسف\"]"))
        assertFalse(pgn.contains("ShouldNotAppear"))
    }

    @Test
    fun `Part 7 - Classic Chess presets include 30+0 60+0 90+30 120+0 and Custom Classical`() {
        val labels = TimeControlConfig.CLASSICAL_PRESETS.map { it.label }.toSet()
        assertTrue(labels.containsAll(listOf("30+0", "60+0", "90+30", "120+0", "∞")))

        val customClassical = TimeControlConfig.buildCustom(
            minutesWhite = 45,
            minutesBlack = 45,
            incrementSeconds = 15,
            isClassicalCustom = true
        )
        assertEquals(TimeControlCategory.CLASSICAL, customClassical.category)
        assertEquals(2700, customClassical.initialSecondsWhite)
        assertEquals(15, customClassical.incrementSeconds)
    }

    @Test
    fun `Part 13 - Round Robin pairings and Sonneborn-Berger standings work deterministically`() {
        val players = listOf(
            TournamentParticipant(1, "Ali"),
            TournamentParticipant(2, "Sara"),
            TournamentParticipant(3, "Omar"),
            TournamentParticipant(4, "Nour")
        )
        val pairings = OfflineTournamentEngine.generateRoundRobinPairings(players)
        // 4 players => 6 unique games across 3 rounds
        assertEquals(6, pairings.size)

        val scored = pairings.mapIndexed { idx, p ->
            when (idx) {
                0 -> p.copy(resultCode = "1-0")
                1 -> p.copy(resultCode = "1/2-1/2")
                else -> p.copy(resultCode = "0-1")
            }
        }
        val standings = OfflineTournamentEngine.computeStandings(players, scored)
        assertEquals(4, standings.size)
        assertTrue(standings[0].points >= standings[1].points)
        assertEquals(12, standings.sumOf { it.played }) // 6 games * 2 players each
    }

    @Test
    fun `Part 13 - Knockout bracket advances winners to finals and crowns champion`() {
        val players = listOf(
            TournamentParticipant(1, "Seed1"),
            TournamentParticipant(2, "Seed2"),
            TournamentParticipant(3, "Seed3"),
            TournamentParticipant(4, "Seed4")
        )
        val r1 = OfflineTournamentEngine.generateKnockoutInitialPairings(players)
        assertEquals(2, r1.size)

        val r1Done = r1.map { it.copy(resultCode = "1-0") } // Seed1 & Seed2 win semifinals
        val (withFinal, champYet) = OfflineTournamentEngine.advanceKnockoutIfReady(players, r1Done)
        assertEquals(3, withFinal.size)
        assertEquals(null, champYet)

        val allDone = withFinal.map { if (it.round == 2) it.copy(resultCode = "0-1") else it }
        val (_, champion) = OfflineTournamentEngine.advanceKnockoutIfReady(players, allDone)
        assertEquals("Seed2", champion)
    }
}
