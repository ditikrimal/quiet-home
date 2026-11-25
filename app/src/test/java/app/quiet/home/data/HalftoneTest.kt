package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HalftoneTest {
    private val n = 120

    /** ARGB pixels: a filled disc of [color] in the middle, transparent elsewhere */
    private fun square(color: Int): IntArray = IntArray(n * n) { k ->
        val x = k % n - n / 2 + 0.5f; val y = k / n - n / 2 + 0.5f
        if (x * x + y * y < (n * 0.3f) * (n * 0.3f)) color else 0
    }

    @Test fun empty_noDots() {
        assertTrue(Halftone.dots(IntArray(n * n), n, mono = false).isEmpty())
    }

    @Test fun solidShape_biggerDotsInTheMiddleThanAtTheEdge() {
        val d = Halftone.dots(square(0xFFE5262B.toInt()), n, mono = false)
        assertTrue(d.isNotEmpty())
        val c = d.minBy { (it.x - 0.5f) * (it.x - 0.5f) + (it.y - 0.5f) * (it.y - 0.5f) }
        val e = d.maxBy { (it.x - 0.5f) * (it.x - 0.5f) + (it.y - 0.5f) * (it.y - 0.5f) }
        assertTrue("centre ${c.r} > edge ${e.r}", c.r > e.r)
    }

    @Test fun colour_keptAndBoosted_monoIsBone() {
        val red = Halftone.dots(square(0xFFE5262B.toInt()), n, mono = false)
        assertTrue(red.all { ((it.color shr 16) and 255) > 2 * ((it.color shr 8) and 255) })
        val mono = Halftone.dots(square(0xFFE5262B.toInt()), n, mono = true)
        assertEquals(setOf(0xFFECEAE4.toInt()), mono.map { it.color }.toSet())
    }

    @Test fun darkGreyLogo_becomesBone() {
        // black/grey logo parts would vanish on a dark plate: the pack turns them bone
        val d = Halftone.dots(square(0xFF202020.toInt()), n, mono = false)
        assertEquals(setOf(0xFFECEAE4.toInt()), d.map { it.color }.toSet())
    }
}
