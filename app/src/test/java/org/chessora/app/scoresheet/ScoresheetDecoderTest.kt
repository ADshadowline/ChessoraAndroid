package org.chessora.app.scoresheet

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stessi casi dei test di ScacchiScan, sul port con chesslib. */
class ScoresheetDecoderTest {
    // Morphy - Duca di Brunswick e conte Isouard, Parigi 1858
    private val operaSan = "e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5 Bc4 Nf6 Qb3 Qe7 Nc3 c6 Bg5 b5 Nxb5 cxb5 " +
        "Bxb5+ Nbd7 O-O-O Rd8 Rxd7 Rxd7 Rd1 Qe6 Bxd7+ Nxd7 Qb8+ Nxb8 Rd8#"
    private val operaIta = "e4 e5 Cf3 d6 d4 Ag4 de5 A:f3 Dxf3 dxe5 Ac4 Cf6 Db3 De7 Cc3 c6 Ag5 b5 Cxb5 cb5 " +
        "Axb5+ Cbd7 0-0-0 Td8 Txd7 Txd7 Td1 De6 Axd7+ Cxd7 Db8+ Cxb8 Td8#"

    private fun plies(moves: String): MutableList<List<String>> =
        moves.split(' ').map { if (it == "?") emptyList() else it.split('|') }.toMutableList()

    private fun join(g: DecodedGame) = g.plies.joinToString(" ") { it.san }
    private fun italian(moves: String) = GameDecoder.decode(plies(moves), Notation.ITALIAN)

    @Test
    fun cleanSheetIsReadExactly() {
        val cases = listOf(
            "italiano" to operaIta,
            "inglese" to operaSan,
            "inglese" to "e2-e4 e7-e5 Ng1-f3 d7-d6 d2-d4 Bc8-g4 d4xe5 Bg4xf3 Qd1xf3 d6xe5 Bf1-c4 Ng8-f6 Qf3-b3 Qd8-e7 Nb1-c3 c7-c6 " +
                "Bc1-g5 b7-b5 Nc3xb5 c6xb5 Bc4xb5+ Nb8-d7 O-O-O Ra8-d8 Rd1xd7 Rd8xd7 Rh1-d1 Qe7-e6 Bb5xd7+ Nf6xd7 Qb3-b8+ Nd7xb8 Rd1-d8#",
        )
        for ((language, moves) in cases) {
            val g = GameDecoder.decode(plies(moves), Notation.find(language)!!)
            assertNull(g.failedAt)
            assertEquals(operaSan, join(g))
            assertFalse(g.plies.any { it.needsReview })
            assertTrue(Board().apply { loadFromFen(g.finalFen) }.isMated)
        }
    }

    @Test
    fun legalButWrongReadingIsRepairedByLaterMoves() {
        val g = italian(operaIta.replace("d6 d4", "d6 a4"))
        assertEquals(operaSan, join(g))
        assertTrue(g.plies[4].needsReview)
    }

    @Test
    fun unreadableCellIsDeducedAndFlagged() {
        val p = plies(operaIta)
        p[21] = emptyList()
        val g = GameDecoder.decode(p, Notation.ITALIAN)
        assertNull(g.failedAt)
        assertTrue(g.plies[21].needsReview)
        assertTrue("Nbd7" in g.plies[21].others + g.plies[21].san)
    }

    @Test
    fun alternativeReadingIsUsed() = assertEquals("e4 e5 Nf3", join(italian("e4 e5 Th7|Cf3")))

    @Test
    fun missingPieceLetterDoesNotDistortEarlierMoves() {
        val g = italian("e4 e5 De2 d6 f4 exf4 exf4|e5 dxe5 Dxe5+ e7")
        assertEquals("Qxe5+", g.plies[8].san)
        assertTrue(g.plies[9].san in listOf("Be7", "Ne7", "Qe7"))
        assertTrue(g.plies[9].needsReview)
    }

    @Test
    fun illegalMoveStopsTheGame() {
        val g = italian("e4 e5 Th5 Cc6")
        assertEquals(2, g.failedAt)
        assertEquals("e4 e5", join(g))
    }

    @Test
    fun nothingIsPlayableAfterCheckmate() =
        assertEquals(4, GameDecoder.decode(plies("f3 e5 g4 Dh4# a3"), Notation.ITALIAN, setOf(0, 1, 2, 3)).failedAt)

    @Test
    fun missingDisambiguationIsFlagged() {
        val g = italian("Cf3 a6 d3 a5 Cd2")
        assertTrue(g.plies[4].needsReview)
        assertEquals(listOf("Nbd2", "Nfd2"), (g.plies[4].others + g.plies[4].san).sorted())
    }

    @Test
    fun languageIsDetectedFromLettersEvenIfReportedWrong() {
        assertEquals("italiano", Notation.detect(plies(operaIta), "inglese").name)
        assertEquals("inglese", Notation.detect(plies(operaSan), "italiano").name)
        assertEquals("tedesco", Notation.detect(plies("e4 e5 Sf3 Sc6 Lb5 a6"), "italiano").name)
    }

    @Test
    fun singleDigitMisreadingsAreMostlyRecovered() {
        val similar = mapOf('1' to "7", '2' to "7", '3' to "58", '4' to "9", '5' to "36", '6' to "58", '7' to "12", '8' to "36")
        val truth = plies(operaIta)
        var total = 0; var exact = 0
        val started = System.currentTimeMillis()
        for (i in truth.indices) for (c in truth[i][0].indices) for (s in similar[truth[i][0][c]].orEmpty()) {
            val p = plies(operaIta)
            p[i] = listOf(truth[i][0].replaceRange(c, c + 1, s.toString()))
            total++
            if (join(GameDecoder.decode(p, Notation.ITALIAN)) == operaSan) exact++
        }
        println("casi $total: recuperati $exact in ${System.currentTimeMillis() - started} ms")
        assertTrue("recuperati $exact/$total", exact >= total * 0.8)
    }

    @Test
    fun transcriptionToPliesFollowsNumbering() {
        val t = ScoresheetTranscription(
            moves = listOf(
                MoveRow(1, CellReading("e4"), CellReading("e5")),
                MoveRow(3, CellReading("Ac4"), CellReading("?")),
            ),
        )
        // La riga 2 manca (due caselle illeggibili); "?" finale illeggibile e scartato.
        assertEquals(listOf(listOf("e4"), listOf("e5"), emptyList(), emptyList(), listOf("Ac4")), t.toPlies())
    }
}
