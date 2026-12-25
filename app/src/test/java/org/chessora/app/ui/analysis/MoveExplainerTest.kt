package org.chessora.app.ui.analysis

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveExplainerTest {

    private fun positionsOf(vararg uci: String): Pair<List<String>, List<String>> {
        val board = Board()
        val fens = mutableListOf(board.fen)
        val list = com.github.bhlangonijr.chesslib.move.MoveList(board.fen)
        for (u in uci) {
            val m = board.legalMoves().first { it.toString() == u }
            list.add(m)
            board.doMove(m)
            fens += board.fen
        }
        return fens to list.toSanArray().toList()
    }

    private fun explain(uci: List<String>, evals: List<WhiteEval?>, best: List<String?>): GameExplanations {
        val (positions, san) = positionsOf(*uci.toTypedArray())
        val judged = judgeMoves(positions, san, evals, best)
        return explainGame(positions, san, evals, best, judged)
    }

    @Test
    fun matto_del_barbiere() {
        val ex = explain(
            listOf("e2e4", "e7e5", "f1c4", "b8c6", "d1h5", "g8f6", "h5f7"),
            listOf(
                WhiteEval(0.3, null), WhiteEval(0.3, null), WhiteEval(0.3, null), WhiteEval(0.2, null),
                WhiteEval(0.3, null), WhiteEval(0.0, null), WhiteEval(null, 1), WhiteEval(100.0, null),
            ),
            listOf("e2e4", "e7e5", "g1f3", "g8f6", "g1f3", "g7g6", "h5f7", null),
        )
        ex.moves.toSortedMap().values.forEach { println("${it.ply} [${it.judgement}] ${it.headline} | ${it.details.joinToString(" ")}\n   VOCE: ${it.spoken}") }
        println("RIASSUNTO: " + ex.summary.joinToString(" "))
        val blunder = ex.moves.getValue(6)
        assertEquals(MoveJudgement.BLUNDER, blunder.judgement)
        assertTrue(blunder.headline + blunder.details, (blunder.headline + blunder.details).contains("matt", ignoreCase = true))
        assertTrue(ex.moves.getValue(7).details.joinToString().contains("matt", ignoreCase = true))
    }

    @Test
    fun donna_in_presa() {
        val ex = explain(
            listOf("e2e4", "e7e5", "d1h5", "b8c6", "h5e5"),
            listOf(
                WhiteEval(0.3, null), WhiteEval(0.3, null), WhiteEval(0.3, null), WhiteEval(-0.2, null),
                WhiteEval(0.0, null), WhiteEval(-8.0, null),
            ),
            listOf("e2e4", "e7e5", "g1f3", "g7g6", "f1c4", "c6e5"),
        )
        ex.moves.toSortedMap().values.forEach { println("${it.ply} [${it.judgement}] ${it.headline} | ${it.details.joinToString(" ")}\n   VOCE: ${it.spoken}") }
        val m = ex.moves.getValue(5)
        assertEquals(MoveJudgement.BLUNDER, m.judgement)
        assertTrue((m.headline + m.details).contains("donna"))
    }

    @Test
    fun lettura_mosse() {
        assertEquals("cavallo prende effe 3, scacco", spokenSan("Nxf3+"))
        assertEquals("arrocco corto", spokenSan("O-O"))
        assertEquals("pedone prende di 5", spokenSan("exd5"))
        assertEquals("e 8, promuove a donna, scacco matto", spokenSan("e8=Q#"))
        assertEquals("torre da a in di 1", spokenSan("Rad1"))
    }
}
