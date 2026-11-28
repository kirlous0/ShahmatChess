package com.shahmat.chess.engine

/**
 * Pure Kotlin parser for Stockfish 17 UCI output lines (`info ...` and `bestmove ...`).
 * Unit-tested standalone without requiring Android runtime.
 */
object UciParser {

    fun parseInfoLine(line: String): PrincipalVariation? {
        if (!line.startsWith("info ") || !line.contains(" pv ") || !line.contains(" score ")) {
            return null
        }
        val tokens = line.trim().split(Regex("\\s+"))
        var depth = 1
        var selDepth = 1
        var multiPv = 1
        var cp: Int? = null
        var mate: Int? = null
        var wdl: WdlProbabilities? = null
        var nodes = 0L
        var nps = 0L
        var timeMs = 0L
        var pvStart = -1

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> depth = tokens.getOrNull(++i)?.toIntOrNull() ?: depth
                "seldepth" -> selDepth = tokens.getOrNull(++i)?.toIntOrNull() ?: selDepth
                "multipv" -> multiPv = tokens.getOrNull(++i)?.toIntOrNull() ?: multiPv
                "nodes" -> nodes = tokens.getOrNull(++i)?.toLongOrNull() ?: nodes
                "nps" -> nps = tokens.getOrNull(++i)?.toLongOrNull() ?: nps
                "time" -> timeMs = tokens.getOrNull(++i)?.toLongOrNull() ?: timeMs
                "score" -> {
                    val kind = tokens.getOrNull(++i)
                    val value = tokens.getOrNull(++i)?.toIntOrNull()
                    if (kind == "cp" && value != null) cp = value
                    else if (kind == "mate" && value != null) mate = value
                }
                "wdl" -> {
                    val w = tokens.getOrNull(++i)?.toIntOrNull()
                    val d = tokens.getOrNull(++i)?.toIntOrNull()
                    val l = tokens.getOrNull(++i)?.toIntOrNull()
                    if (w != null && d != null && l != null) {
                        wdl = WdlProbabilities(w, d, l)
                    }
                }
                "pv" -> {
                    pvStart = i + 1
                    break
                }
            }
            i++
        }

        if (pvStart == -1 || pvStart >= tokens.size) return null
        val pvMoves = tokens.subList(pvStart, tokens.size).filter { it.length in 4..5 }
        if (pvMoves.isEmpty()) return null

        return PrincipalVariation(
            multiPvRank = multiPv,
            depth = depth,
            selDepth = selDepth,
            score = EvalScore(centipawns = cp, mateInMoves = mate),
            wdl = wdl,
            pvUciMoves = pvMoves,
            nodes = nodes,
            nps = nps,
            timeMs = timeMs
        )
    }

    fun parseBestMove(line: String): Pair<String?, String?>? {
        if (!line.startsWith("bestmove")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        val best = tokens.getOrNull(1)?.takeIf { it != "(none)" && it != "0000" }
        val ponderIdx = tokens.indexOf("ponder")
        val ponder = if (ponderIdx != -1) tokens.getOrNull(ponderIdx + 1)?.takeIf { it != "(none)" } else null
        return best to ponder
    }
}
