package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotosTest {
    private fun r(c: Int) = (c shr 16) and 255
    private fun g(c: Int) = (c shr 8) and 255
    private fun b(c: Int) = c and 255

    @Test fun darkPixel_keepsBayernRed() {
        val c = PhotoMath.darkPixel(200, 20, 20, 0.5f, 0.45f)
        assertTrue("red stays red: ${r(c)} vs ${g(c)}", r(c) > 2 * g(c))
    }

    @Test fun darkPixel_greysOtherColours() {
        val c = PhotoMath.darkPixel(20, 40, 200, 0.5f, 0.45f)
        assertTrue("blue goes grey: ${r(c)} ${b(c)}", kotlin.math.abs(r(c) - b(c)) < 50)   // approved maths keeps 35% of non-red colour
    }

    @Test fun darkPixel_softensWhite() {
        val c = PhotoMath.darkPixel(255, 255, 255, 0.5f, 0.45f)
        assertTrue(r(c) <= 215 && g(c) <= 215 && b(c) <= 215)
    }

    @Test fun darkPixel_cornersDarkerThanCentre() {
        val centre = PhotoMath.darkPixel(180, 180, 180, 0.5f, 0.45f)
        val corner = PhotoMath.darkPixel(180, 180, 180, 0f, 0f)
        assertTrue(g(corner) < g(centre))
    }

    @Test fun next_rotation() {
        val now = 1_000_000L
        assertNull(PhotoMath.next(0, 0, 0, now))
        assertEquals(0, PhotoMath.next(5, 4, 0, now))               // wraps
        assertEquals(2, PhotoMath.next(5, 1, 0, now))               // advances
        assertEquals(1, PhotoMath.next(5, 1, now - 30_000, now))    // too soon: stays
        assertEquals(0, PhotoMath.next(5, 9, now - 30_000, now))    // index out of range (photo removed) -> 0
    }
}
