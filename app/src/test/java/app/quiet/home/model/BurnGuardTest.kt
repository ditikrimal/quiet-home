package app.quiet.home.model

import org.junit.Assert.*
import org.junit.Test

class BurnGuardTest {
    @Test fun inUse_nothingChanges() {
        assertEquals(BurnGuard.Stage.CLEAR, BurnGuard.stage(0))
        assertEquals(BurnGuard.Stage.CLEAR, BurnGuard.stage(BurnGuard.DIM_AFTER - 1))
    }

    @Test fun leftAlone_dimsThenGoesBlack() {
        assertEquals(BurnGuard.Stage.DIM, BurnGuard.stage(BurnGuard.DIM_AFTER))
        assertEquals(BurnGuard.Stage.DIM, BurnGuard.stage(BurnGuard.BLACK_AFTER - 1))
        assertEquals(BurnGuard.Stage.BLACK, BurnGuard.stage(BurnGuard.BLACK_AFTER))
        assertEquals(BurnGuard.Stage.BLACK, BurnGuard.stage(8 * 3_600_000L))
    }

    @Test fun black_isReallyBlack() { assertEquals(1f, BurnGuard.Stage.BLACK.veil, 0f) }

    @Test fun drift_staysSmall_andKeepsMoving() {
        val spots = (0L until 64).map { BurnGuard.drift(it) }
        assertTrue(spots.all { (x, y) -> x in -BurnGuard.REACH..BurnGuard.REACH && y in -BurnGuard.REACH..BurnGuard.REACH })
        assertTrue(spots.zipWithNext().all { (a, b) -> a != b })
        assertTrue("covers many places", spots.toSet().size >= 16)
        // one step is too small to notice
        assertTrue(spots.zipWithNext().all { (a, b) -> kotlin.math.abs(a.first - b.first) <= 1 && kotlin.math.abs(a.second - b.second) <= 1 })
    }
}
