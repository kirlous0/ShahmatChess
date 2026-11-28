package com.shahmat.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UciParserTest {

    @Test
    fun `parses multipv info line with centipawn wdl and pv accurately`() {
        val line = "info depth 12 seldepth 21 multipv 1 score cp -46 wdl 10 835 155 nodes 91294 nps 1449111 hashfull 29 tbhits 0 time 63 pv b8c6 b1c3 d7d6"
        val pv = UciParser.parseInfoLine(line)
        assertNotNull(pv)
        assertEquals(12, pv!!.depth)
        assertEquals(21, pv.selDepth)
        assertEquals(1, pv.multiPvRank)
        assertEquals(-46, pv.score.centipawns)
        assertEquals(835, pv.wdl?.drawPermille)
        assertEquals(listOf("b8c6", "b1c3", "d7d6"), pv.pvUciMoves)
    }

    @Test
    fun `parses forced mate score and win probability monotonically`() {
        val line = "info depth 15 seldepth 18 multipv 1 score mate 3 nodes 12000 nps 900000 time 14 pv d1h5 g7g6 h5g6"
        val pv = UciParser.parseInfoLine(line)
        assertNotNull(pv)
        assertEquals(3, pv!!.score.mateInMoves)
        assertTrue(pv.score.winProbability() > 0.98)

        val bm = UciParser.parseBestMove("bestmove b8c6 ponder b1c3")
        assertNotNull(bm)
        assertEquals("b8c6", bm!!.first)
        assertEquals("b1c3", bm.second)
    }
}
