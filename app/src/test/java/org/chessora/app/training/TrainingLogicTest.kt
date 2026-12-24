package org.chessora.app.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingLogicTest {

    @Test
    fun timeSlotsAcrossMidnight() {
        val night = TimeSlot(22, 7)
        assertTrue(night.contains(23))
        assertTrue(night.contains(3))
        assertFalse(night.contains(12))
        assertTrue(TimeSlot(13, 15).contains(14))
        assertFalse(TimeSlot(13, 15).contains(15))
        assertEquals(TimeSlot(22, 7), TimeSlot.decode("22-7"))
    }

    @Test
    fun speedFilter() {
        val s = TrainingSettings(includeBullet = false, includeBlitz = true)
        assertFalse(s.includesSpeed("bullet"))
        assertTrue(s.includesSpeed("blitz"))
        assertTrue(s.includesSpeed("classical"))
    }

    @Test
    fun parsesLichessMoves() {
        val g = candidate(sanMoves = "e4 e5 Nf3 Nc6 Bb5 a6")
        val (positions, san) = GameAnalyzer.positionsOf(g)!!
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6"), san)
        assertEquals(7, positions.size)
    }

    @Test
    fun parsesChessComPgn() {
        val pgn = """
            [Event "Live Chess"]
            [White "me"]
            [Black "you"]
            [Result "1-0"]

            1. e4 {[%clk 0:02:59.9]} 1... e5 {[%clk 0:02:58]} 2. Qh5 {[%clk 0:02:57]} 2... Nc6 3. Bc4 Nf6 4. Qxf7# 1-0
        """.trimIndent()
        val (positions, san) = GameAnalyzer.positionsOf(candidate(pgn = pgn))!!
        assertEquals("Qxf7#", san.last())
        assertEquals(8, positions.size)
    }

    @Test
    fun phases() {
        val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        assertEquals("OPENING", GameAnalyzer.phaseOf(start, 10))
        assertEquals("MIDDLEGAME", GameAnalyzer.phaseOf(start, 30))
        assertEquals("ENDGAME", GameAnalyzer.phaseOf("8/5k2/8/3r4/8/2R5/5K2/8 w - - 0 50", 80))
    }

    @Test
    fun sanOfUci() {
        val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        assertEquals("Nf3", GameAnalyzer.sanOf(start, "g1f3"))
    }

    @Test
    fun openingIssueFromHabitualMove() {
        // Il socio (Bianco) gioca sempre 2.Qh5 e perde valutazione; il motore preferisce 2.Nf3.
        val san = listOf("e4", "e5", "Qh5", "Nc6")
        fun game(id: String) = AnalyzedGame(
            key = "lichess:$id", source = "lichess", sourceId = id, opponent = "x", myColor = "white",
            playedAt = 0, speed = "blitz", result = "loss", san = san,
            evalCp = listOf(30, 30, 30, -60, -60), evalMate = listOf(null, null, null, null, null),
            best = listOf("e2e4", "e7e5", "g1f3", "b8c6", null), analyzedAt = 0, depth = 12,
        )
        val report = OpeningsAnalysis.build(listOf(game("a"), game("b")))
        val issue = report.issues.single()
        assertEquals("Qh5", issue.usual.san)
        assertEquals("Nf3", issue.bestSan)
        assertEquals(2, issue.usual.count)
        assertEquals("1. e4 e5", issue.line)
        assertEquals(1, report.lines.size)
    }

    @Test
    fun parsesLichessPuzzle() {
        val body = """{"game":{"id":"g1","pgn":"e4 e5 Nf3 Nc6 Bc4 Nd4"},"puzzle":{"id":"p1","rating":1500,"plays":10,"solution":["f3e5","d8g5"],"themes":["fork"],"initialPly":5}}"""
        val p = LichessPuzzles.parse(body)
        assertEquals("p1", p.id)
        assertNotNull(p.fen)
        assertTrue(p.fen.contains(" w "))
    }

    @Test
    fun reusesSharedAnalysis() {
        val g = candidate(sanMoves = "e4 e5 Qh5 Nc6")
        val (positions, san) = GameAnalyzer.positionsOf(g)!!
        val shared = SharedEvals(listOf(30, 30, 30, -60, -60), listOf(null, null, null, null, null), listOf("e2e4", "e7e5", "g1f3", "b8c6", null))
        val (analyzed, exercises) = GameAnalyzer.fromShared(g, positions, san, shared, 16)!!
        assertEquals(16, analyzed.depth)
        assertEquals(listOf(30, 30, 30, -60, -60), analyzed.evalCp)
        assertTrue(analyzed.accuracy != null)
        // 2.Qh5 perde circa 17 punti: imprecisione, non ancora un esercizio.
        assertTrue(exercises.isEmpty())
        // Valutazioni di lunghezza sbagliata: si rianalizza.
        assertEquals(null, GameAnalyzer.fromShared(g, positions, san, shared.copy(cp = listOf(1)), 16))
    }

    private fun candidate(sanMoves: String? = null, pgn: String? = null) = CandidateGame(
        key = "k", source = "lichess", sourceId = "k", opponent = "x", myColor = "white", playedAt = 0,
        speed = "blitz", result = null, openingName = null, pgn = pgn, sanMoves = sanMoves,
    )
}
