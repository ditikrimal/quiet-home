package app.quiet.home.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MosaicTest {
    private val all: (String) -> String? = { pkg -> "$pkg/.Main" }

    @Test fun items_fitTogetherAndLeaveRows0and8() {
        val items = Mosaic.items(0, all)
        assertEquals(17, items.size)
        val l = Layout(cols = 5, rows = 9, pages = 1, items = items, dock = emptyList())
        items.forEach { assertTrue("${it.id} fits", Grid.fits(l, it)) }
        // the user moved the whole mosaic down one row: row 0 and row 8 stay free
        assertTrue(items.none { it.y == 0 || it.y + it.h > 8 })
    }

    @Test fun items_matchTheSpecCells() {
        val byKind = Mosaic.items(0, all).associateBy { it.kind to it.target }
        assertEquals(Triple(3, 1, 2), byKind.getValue(Kind.MATCH to "").let { Triple(it.x, it.y, it.w) })
        assertEquals(Triple(3, 4, 2), byKind.getValue(Kind.PHOTO to "").let { Triple(it.x, it.y, it.w) })
        assertEquals(Triple(0, 6, 5), byKind.getValue(Kind.MUSIC to "").let { Triple(it.x, it.y, it.w) })
        assertEquals(4 to 3, byKind.getValue(Kind.APP to "com.whatsapp/.Main").let { it.x to it.y })
    }

    @Test fun items_skipAppsThatAreNotInstalled() {
        val items = Mosaic.items(0) { pkg -> if (pkg == "jp.konami.pesam") null else "$pkg/.Main" }
        assertEquals(16, items.size)
    }

    @Test fun apply_movesOldPageRightAndKeepsDock() {
        val old = listOf(
            Item("a", Kind.DATE, 0, 0, 2, 2, 2), Item("b", Kind.CLOCK, 0, 3, 2, 2, 2), Item("c", Kind.MUSIC, 0, 0, 5, 5, 1),
            Item("d", Kind.APP, 1, 0, 0, 1, 1, "x/.Y"),
        )
        val l = Layout(cols = 5, rows = 9, pages = 2, items = old, dock = listOf("phone/.P"))
        val out = Mosaic.apply(l, all)
        assertEquals(3, out.pages)
        assertEquals(listOf("phone/.P"), out.dock)
        assertEquals(17, out.items.count { it.page == 0 })
        assertEquals(setOf("a", "b", "c"), out.items.filter { it.page == 1 }.map { it.id }.toSet())
        assertEquals(2, out.items.first { it.id == "d" }.page)
    }
}
