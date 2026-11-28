package com.shahmat.chess.openings

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EcoOpeningEntry(
    val id: String,
    val eco: String,
    val nameEn: String,
    val nameAr: String,
    val pgn: String,
    val sanMoves: List<String>,
    val localGamesCount: Int,
    val ideaEn: String,
    val ideaAr: String,
    val strengthsEn: String,
    val strengthsAr: String,
    val weaknessesEn: String,
    val weaknessesAr: String
)

@Serializable
data class OpeningTrapEntry(
    val id: String,
    val eco: String,
    val nameEn: String,
    val nameAr: String,
    val pgn: String,
    val fenAfterSetup: String,
    val lessonEn: String,
    val lessonAr: String
)

data class OpeningContinuationStat(
    val nextSan: String,
    val totalGames: Int,
    val sampleOpeningNameEn: String,
    val sampleOpeningNameAr: String,
    val eco: String
)

class OpeningExplorerRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedOpenings: List<EcoOpeningEntry>? = null

    @Volatile
    private var cachedTraps: List<OpeningTrapEntry>? = null

    suspend fun getAllOpenings(): List<EcoOpeningEntry> = withContext(Dispatchers.IO) {
        cachedOpenings ?: run {
            val raw = context.assets.open("openings/eco_openings.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<EcoOpeningEntry>>(raw).also { cachedOpenings = it }
        }
    }

    suspend fun getFamousTraps(): List<OpeningTrapEntry> = withContext(Dispatchers.IO) {
        cachedTraps ?: run {
            val raw = context.assets.open("openings/opening_traps.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<OpeningTrapEntry>>(raw).also { cachedTraps = it }
        }
    }

    /**
     * Finds the deepest matching ECO opening for the played SAN sequence.
     */
    suspend fun identifyOpening(playedSans: List<String>): EcoOpeningEntry? {
        if (playedSans.isEmpty()) return null
        val all = getAllOpenings()
        var bestMatch: EcoOpeningEntry? = null
        var bestLen = 0
        for (op in all) {
            val len = op.sanMoves.size
            if (len in (bestLen + 1)..playedSans.size) {
                var matches = true
                for (i in 0 until len) {
                    if (op.sanMoves[i].trimEnd('+', '#') != playedSans[i].trimEnd('+', '#')) {
                        matches = false
                        break
                    }
                }
                if (matches) {
                    bestMatch = op
                    bestLen = len
                }
            }
        }
        return bestMatch
    }

    /**
     * Checks whether the exact played SAN sequence (including the latest move) is in our 3,865-line ECO book!
     */
    suspend fun isBookPrefix(playedSans: List<String>): Boolean {
        if (playedSans.isEmpty() || playedSans.size > 24) return false
        val all = getAllOpenings()
        return all.any { op ->
            op.sanMoves.size >= playedSans.size &&
                playedSans.indices.all { i ->
                    op.sanMoves[i].trimEnd('+', '#') == playedSans[i].trimEnd('+', '#')
                }
        }
    }

    /**
     * Returns popular book continuations from the current SAN move prefix, sorted by local master game frequency.
     */
    suspend fun getContinuations(playedSans: List<String>): List<OpeningContinuationStat> {
        val all = getAllOpenings()
        val depth = playedSans.size
        val grouped = LinkedHashMap<String, MutableList<EcoOpeningEntry>>()

        for (op in all) {
            if (op.sanMoves.size <= depth) continue
            var prefixMatch = true
            for (i in 0 until depth) {
                if (op.sanMoves[i].trimEnd('+', '#') != playedSans[i].trimEnd('+', '#')) {
                    prefixMatch = false
                    break
                }
            }
            if (prefixMatch) {
                val nextMove = op.sanMoves[depth]
                grouped.getOrPut(nextMove) { mutableListOf() }.add(op)
            }
        }

        return grouped.entries.map { (san, list) ->
            val top = list.maxByOrNull { it.localGamesCount } ?: list.first()
            OpeningContinuationStat(
                nextSan = san,
                totalGames = list.sumOf { it.localGamesCount.coerceAtMost(80_000) },
                sampleOpeningNameEn = top.nameEn,
                sampleOpeningNameAr = top.nameAr,
                eco = top.eco
            )
        }.sortedByDescending { it.totalGames }.take(10)
    }
}
