package org.chessora.app.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinationTest {

    @Test
    fun simpleCaptureOfHangingPieceIsNotACombination() {
        // Donna nera indifesa in d5: Dxd5 è una semplice presa (svista dell'avversario).
        assertNull(Combination.classify("4k3/8/8/3q4/8/8/8/3QK3 w - - 0 1", listOf("d1d5", "e8f7", "d5d7", "f7f6")))
    }

    @Test
    fun knightForkIsAnEasyCombination() {
        // Cc7+ forchetta re e torre, poi Cxa8.
        val r = Combination.classify("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", listOf("b5c7", "e8d7", "c7a8", "d7c8"))
        assertNotNull(r)
        assertEquals(2, r!!.moves)
        assertEquals(ExerciseLevel.EASY, r.level)
    }

    @Test
    fun mateInOneIsEasy() {
        val r = Combination.classify("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", listOf("h5f7"))
        assertNotNull(r)
        assertTrue(r!!.mate)
        assertEquals(ExerciseLevel.EASY, r.level)
    }

    @Test
    fun quietMoveWithoutGainIsNotACombination() {
        assertNull(Combination.classify("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1", listOf("e1d2", "e8d7", "d2d3", "d7d6")))
    }
}
