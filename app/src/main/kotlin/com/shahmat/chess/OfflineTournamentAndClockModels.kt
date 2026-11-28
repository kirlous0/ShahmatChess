package com.shahmat.chess

import com.shahmat.chess.core.ChessBoard
import com.shahmat.chess.core.Move
import com.shahmat.chess.core.PieceColor
import com.shahmat.chess.core.SanPgnCodec
import kotlinx.serialization.Serializable

// ============================================================================
// 1. Deterministic Match History & Player Identity Reducer (Fixes Bugs A, B, C, D, K)
// ============================================================================

object MatchHistoryReducer {

    /**
     * Undoes 1 ply (in Local 2-Player / What-If) or 2 plies (vs Bot on player's turn)
     * while preserving STRICT chronological order in `redoStack` (`[playerMove, botMove]`).
     */
    fun undo(state: ActiveMatchState): ActiveMatchState {
        if (state.moveHistory.isEmpty()) return state
        val pliesToPop = if (!state.isTwoPlayerMatch && !state.whatIfSandboxActive &&
            state.currentBoard.sideToMove == state.playerColor && state.moveHistory.size >= 2
        ) 2 else 1

        val poppedMoves = state.moveHistory.takeLast(pliesToPop) // Chronological order!
        val remainingMoves = state.moveHistory.dropLast(pliesToPop)
        val remainingBoards = state.boardHistory.dropLast(pliesToPop)
        val remainingSans = state.sanHistory.dropLast(pliesToPop)
        val remainingTimes = state.moveTimeSpentMs.dropLast(pliesToPop.coerceAtMost(state.moveTimeSpentMs.size))
        val remainingClass = state.classifications.filterKeys { it < remainingMoves.size }
        val nextBoard = remainingBoards.last()
        val nextFlipped = if (state.isTwoPlayerMatch && state.autoFlipTwoPlayer) {
            nextBoard.sideToMove == PieceColor.BLACK
        } else state.isBoardFlipped

        return state.copy(
            boardHistory = remainingBoards,
            moveHistory = remainingMoves,
            sanHistory = remainingSans,
            moveTimeSpentMs = remainingTimes,
            // CRITICAL FIX (Bug A): Do NOT reverse `poppedMoves`! `takeLast` is already oldest-first.
            redoStack = poppedMoves + state.redoStack,
            classifications = remainingClass,
            manualTermination = null,
            isBotThinking = false,
            awaitingPassAndPlayHandoff = false,
            isBoardFlipped = nextFlipped,
            activeArrows = emptyList(),
            statusBannerMessage = null
        )
    }

    /**
     * Validates legality of the top move(s) in `redoStack` before replaying them.
     * In single-player vs Bot, if `redoStack` holds `[playerMove, botMove]`, replays both atomically
     * so the bot doesn't start thinking over an already-recorded redo move.
     */
    fun extractValidRedoMoves(state: ActiveMatchState): Pair<List<Move>, List<Move>> {
        if (state.redoStack.isEmpty()) return emptyList<Move>() to emptyList()
        val countToRedo = if (!state.isTwoPlayerMatch && !state.whatIfSandboxActive &&
            state.currentBoard.sideToMove == state.playerColor && state.redoStack.size >= 2
        ) 2 else 1

        var curBoard = state.currentBoard
        val accepted = mutableListOf<Move>()
        for (i in 0 until countToRedo) {
            val candidate = state.redoStack.getOrNull(i) ?: break
            val isLegal = curBoard.generateLegalMoves().any { it == candidate }
            if (!isLegal) {
                // Corrupt/incompatible redo stack -> clear safely
                return accepted to emptyList()
            }
            accepted.add(candidate)
            curBoard = curBoard.makeMove(candidate)
        }
        return accepted to state.redoStack.drop(accepted.size)
    }

    /**
     * Resolves canonical White & Black player names consistently across live HUD,
     * PGN export, match checkpointing, and archive persistence (Fixes Bug B).
     */
    fun resolvePlayerNames(
        state: ActiveMatchState,
        defaultSinglePlayerName: String,
        isArabic: Boolean
    ): Pair<String, String> {
        if (state.isTwoPlayerMatch) {
            val w = state.whitePlayerName.ifBlank { if (isArabic) "اللاعب الأبيض" else "White Player" }
            val b = state.blackPlayerName.ifBlank { if (isArabic) "اللاعب الأسود" else "Black Player" }
            return w to b
        }
        val humanName = defaultSinglePlayerName.ifBlank { if (isArabic) "لاعب شهمات" else "Player" }
        val botLabel = "${if (isArabic) state.botConfig.botNameAr else state.botConfig.botNameEn} (${state.botConfig.targetElo})"
        return if (state.playerColor == PieceColor.WHITE) {
            humanName to botLabel
        } else {
            botLabel to humanName
        }
    }
}

// ============================================================================
// 2. Offline Tournament Engine (Part 13.1 — Round-Robin & Knockout + Tie-Breaks)
// ============================================================================

@Serializable
enum class TournamentFormat(val titleEn: String, val titleAr: String) {
    ROUND_ROBIN("Round-Robin", "دوري كامل (الكل ضد الكل)"),
    KNOCKOUT("Knockout Bracket", "خروج المغلوب")
}

@Serializable
data class TournamentParticipant(
    val seed: Int,
    val name: String,
    val isBot: Boolean = false,
    val botElo: Int = 1400,
    val localProfileId: Long? = null
)

@Serializable
data class TournamentPairing(
    val matchId: String,
    val round: Int,
    val whiteSeed: Int,
    val blackSeed: Int,
    val whiteName: String,
    val blackName: String,
    val resultCode: String? = null, // "1-0", "0-1", "1/2-1/2"
    val archivedGameId: Long? = null
) {
    val isPlayed: Boolean get() = resultCode != null
}

data class TournamentStandingRow(
    val seed: Int,
    val name: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val points: Double,
    val sonnebornBerger: Double
)

object OfflineTournamentEngine {

    /**
     * Standard Berger Circle Round-Robin pairing generator for 3..8 participants.
     */
    fun generateRoundRobinPairings(participants: List<TournamentParticipant>): List<TournamentPairing> {
        if (participants.size < 2) return emptyList()
        val list = participants.toMutableList()
        val hasBye = list.size % 2 == 1
        if (hasBye) {
            list.add(TournamentParticipant(seed = -1, name = "BYE"))
        }
        val n = list.size
        val rounds = n - 1
        val half = n / 2
        val pairings = mutableListOf<TournamentPairing>()
        val rotating = list.drop(1).toMutableList()

        for (r in 1..rounds) {
            val roundOrder = listOf(list.first()) + rotating
            for (i in 0 until half) {
                val p1 = roundOrder[i]
                val p2 = roundOrder[n - 1 - i]
                if (p1.seed == -1 || p2.seed == -1) continue
                val swapColors = (r % 2 == 0 && i == 0) || (i % 2 == 1)
                val white = if (swapColors) p2 else p1
                val black = if (swapColors) p1 else p2
                pairings.add(
                    TournamentPairing(
                        matchId = "RR_R${r}_M${i + 1}",
                        round = r,
                        whiteSeed = white.seed,
                        blackSeed = black.seed,
                        whiteName = white.name,
                        blackName = black.name
                    )
                )
            }
            // Rotate clockwise keeping index 0 fixed
            val last = rotating.removeAt(rotating.lastIndex)
            rotating.add(0, last)
        }
        return pairings
    }

    /**
     * Generates Round 1 pairings for a Single-Elimination Knockout (4 or 8 players).
     */
    fun generateKnockoutInitialPairings(participants: List<TournamentParticipant>): List<TournamentPairing> {
        val padded = when {
            participants.size <= 2 -> participants.take(2)
            participants.size <= 4 -> participants.take(4)
            else -> participants.take(8)
        }
        val n = padded.size
        val pairings = mutableListOf<TournamentPairing>()
        for (i in 0 until n / 2) {
            val p1 = padded[i]
            val p2 = padded[n - 1 - i]
            pairings.add(
                TournamentPairing(
                    matchId = "KO_R1_M${i + 1}",
                    round = 1,
                    whiteSeed = p1.seed,
                    blackSeed = p2.seed,
                    whiteName = p1.name,
                    blackName = p2.name
                )
            )
        }
        return pairings
    }

    /**
     * Advances a Knockout bracket to the next round once all matches in `currentRound` have results.
     * In Knockout, draws are broken by higher seed advancing (or Armageddon rematch option in UI).
     */
    fun advanceKnockoutIfReady(
        participants: List<TournamentParticipant>,
        existingMatches: List<TournamentPairing>
    ): Pair<List<TournamentPairing>, String?> {
        if (existingMatches.isEmpty()) return existingMatches to null
        val maxRound = existingMatches.maxOf { it.round }
        val roundMatches = existingMatches.filter { it.round == maxRound }
        if (roundMatches.any { !it.isPlayed }) return existingMatches to null

        val winners = roundMatches.map { m ->
            val winnerSeed = when (m.resultCode) {
                "1-0" -> m.whiteSeed
                "0-1" -> m.blackSeed
                else -> minOf(m.whiteSeed, m.blackSeed)
            }
            participants.first { it.seed == winnerSeed }
        }
        if (winners.size == 1) {
            return existingMatches to winners.first().name
        }
        val nextRound = maxRound + 1
        val nextMatches = mutableListOf<TournamentPairing>()
        for (i in 0 until winners.size / 2) {
            val w = winners[i * 2]
            val b = winners[i * 2 + 1]
            nextMatches.add(
                TournamentPairing(
                    matchId = "KO_R${nextRound}_M${i + 1}",
                    round = nextRound,
                    whiteSeed = w.seed,
                    blackSeed = b.seed,
                    whiteName = w.name,
                    blackName = b.name
                )
            )
        }
        return (existingMatches + nextMatches) to null
    }

    /**
     * Computes tournament standings sorted by Points -> Sonneborn-Berger Tie-Break -> Wins.
     */
    fun computeStandings(
        participants: List<TournamentParticipant>,
        matches: List<TournamentPairing>
    ): List<TournamentStandingRow> {
        val rawPoints = HashMap<Int, Double>()
        val wins = HashMap<Int, Int>()
        val draws = HashMap<Int, Int>()
        val losses = HashMap<Int, Int>()
        val played = HashMap<Int, Int>()

        participants.forEach { p ->
            rawPoints[p.seed] = 0.0
            wins[p.seed] = 0
            draws[p.seed] = 0
            losses[p.seed] = 0
            played[p.seed] = 0
        }

        for (m in matches) {
            val res = m.resultCode ?: continue
            played[m.whiteSeed] = (played[m.whiteSeed] ?: 0) + 1
            played[m.blackSeed] = (played[m.blackSeed] ?: 0) + 1
            when (res) {
                "1-0" -> {
                    rawPoints[m.whiteSeed] = (rawPoints[m.whiteSeed] ?: 0.0) + 1.0
                    wins[m.whiteSeed] = (wins[m.whiteSeed] ?: 0) + 1
                    losses[m.blackSeed] = (losses[m.blackSeed] ?: 0) + 1
                }
                "0-1" -> {
                    rawPoints[m.blackSeed] = (rawPoints[m.blackSeed] ?: 0.0) + 1.0
                    wins[m.blackSeed] = (wins[m.blackSeed] ?: 0) + 1
                    losses[m.whiteSeed] = (losses[m.whiteSeed] ?: 0) + 1
                }
                "1/2-1/2" -> {
                    rawPoints[m.whiteSeed] = (rawPoints[m.whiteSeed] ?: 0.0) + 0.5
                    rawPoints[m.blackSeed] = (rawPoints[m.blackSeed] ?: 0.0) + 0.5
                    draws[m.whiteSeed] = (draws[m.whiteSeed] ?: 0) + 1
                    draws[m.blackSeed] = (draws[m.blackSeed] ?: 0) + 1
                }
            }
        }

        // Sonneborn-Berger: full points of defeated opponents + half points of drawn opponents
        val sbMap = HashMap<Int, Double>()
        participants.forEach { sbMap[it.seed] = 0.0 }
        for (m in matches) {
            val res = m.resultCode ?: continue
            val wPts = rawPoints[m.whiteSeed] ?: 0.0
            val bPts = rawPoints[m.blackSeed] ?: 0.0
            when (res) {
                "1-0" -> sbMap[m.whiteSeed] = (sbMap[m.whiteSeed] ?: 0.0) + bPts
                "0-1" -> sbMap[m.blackSeed] = (sbMap[m.blackSeed] ?: 0.0) + wPts
                "1/2-1/2" -> {
                    sbMap[m.whiteSeed] = (sbMap[m.whiteSeed] ?: 0.0) + 0.5 * bPts
                    sbMap[m.blackSeed] = (sbMap[m.blackSeed] ?: 0.0) + 0.5 * wPts
                }
            }
        }

        return participants.map { p ->
            TournamentStandingRow(
                seed = p.seed,
                name = p.name,
                played = played[p.seed] ?: 0,
                wins = wins[p.seed] ?: 0,
                draws = draws[p.seed] ?: 0,
                losses = losses[p.seed] ?: 0,
                points = rawPoints[p.seed] ?: 0.0,
                sonnebornBerger = sbMap[p.seed] ?: 0.0
            )
        }.sortedWith(
            compareByDescending<TournamentStandingRow> { it.points }
                .thenByDescending { it.sonnebornBerger }
                .thenByDescending { it.wins }
                .thenBy { it.seed }
        )
    }
}

// ============================================================================
// 3. Standalone Over-the-Board Chess Clock State (Part 13.3)
// ============================================================================

data class StandaloneClockState(
    val config: TimeControlConfig = TimeControlConfig("5+3", TimeControlCategory.BLITZ, 300, 300, 3, 0),
    val whiteRemainingMs: Long = 300_000L,
    val blackRemainingMs: Long = 300_000L,
    val activeSide: PieceColor? = null, // null before first tap
    val isRunning: Boolean = false,
    val delayRemainingMs: Long = 0L,
    val whiteMoves: Int = 0,
    val blackMoves: Int = 0,
    val flaggedSide: PieceColor? = null
)
