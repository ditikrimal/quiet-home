package app.quiet.home.model

import org.junit.Assert.*
import org.junit.Test

class GridTest {
    private fun layout(vararg items: Item, dock: List<String> = emptyList()) =
        Layout(cols = 5, rows = 7, pages = 2, items = items.toList(), dock = dock)

    @Test fun fits_rejectsOverlap() {
        val l = layout(Item("a", Kind.DATE, 0, 0, 0, 2, 2))
        assertFalse(Grid.fits(l, Item("b", Kind.CLOCK, 0, 1, 1, 2, 2)))
        assertTrue(Grid.fits(l, Item("b", Kind.CLOCK, 0, 2, 0, 2, 2)))
    }

    @Test fun fits_sameCellsOtherPage_ok() {
        val l = layout(Item("a", Kind.DATE, 0, 0, 0, 2, 2))
        assertTrue(Grid.fits(l, Item("b", Kind.CLOCK, 1, 0, 0, 2, 2)))
    }

    @Test fun fits_rejectsOutOfBounds() {
        val l = layout()
        assertFalse(Grid.fits(l, Item("b", Kind.DATE, 0, 4, 0, 2, 2)))
        assertFalse(Grid.fits(l, Item("b", Kind.DATE, 0, 0, 6, 2, 2)))
        assertFalse(Grid.fits(l, Item("b", Kind.DATE, 0, -1, 0, 2, 2)))
        assertFalse(Grid.fits(l, Item("b", Kind.DATE, 2, 0, 0, 2, 2)))
    }

    @Test fun firstFree_findsFirstGap() {
        val l = layout(Item("a", Kind.DATE, 0, 0, 0, 2, 2))
        assertEquals(2 to 0, Grid.firstFree(l, 2, 2, 0))
        assertNull(Grid.firstFree(l, 6, 1, 0))
    }

    @Test fun resize_belowMin_rejected() {
        val l = layout(Item("m", Kind.MUSIC, 0, 0, 2, 5, 1))
        assertNull(Grid.resize(l, "m", 2, 1))
        assertEquals(4, Grid.resize(l, "m", 4, 1)!!.items.single().w)
    }

    @Test fun move_ontoOccupied_rejected() {
        val l = layout(Item("a", Kind.DATE, 0, 0, 0, 2, 2), Item("b", Kind.TORCH, 0, 4, 0, 1, 1))
        assertNull(Grid.move(l, "b", 1, 1, 0))
        val moved = Grid.move(l, "b", 4, 5, 0)!!
        assertEquals(4 to 5, moved.items.first { it.id == "b" }.let { it.x to it.y })
    }

    @Test fun move_toOtherPage_ok() {
        val l = layout(Item("a", Kind.DATE, 0, 0, 0, 2, 2))
        assertEquals(1, Grid.move(l, "a", 0, 0, 1)!!.items.single().page)
    }

    @Test fun removeMissingApps_dropsUninstalled() {
        val l = layout(Item("x", Kind.APP, 0, 0, 0, 1, 1, "a/b"), Item("y", Kind.APP, 0, 1, 0, 1, 1, "c/d"),
            Item("w", Kind.DATE, 0, 2, 0, 2, 2), dock = listOf("a/b", "c/d"))
        val r = Grid.removeMissingApps(l, setOf("c/d"))
        assertEquals(listOf("y", "w"), r.items.map { it.id })
        assertEquals(listOf("c/d"), r.dock)
    }

    @Test fun removePage_dropsItsItemsAndShiftsLaterPages() {
        val l = Layout(5, 7, 3, listOf(
            Item("a", Kind.DATE, 0, 0, 0, 2, 2), Item("b", Kind.CLOCK, 1, 0, 0, 2, 2), Item("c", Kind.CLOCK, 2, 1, 1, 2, 2),
        ), dock = listOf("x/y"))
        val r = Grid.removePage(l, 1)
        assertEquals(2, r.pages)
        assertEquals(listOf("a" to 0, "c" to 1), r.items.map { it.id to it.page })
        assertEquals(listOf("x/y"), r.dock)
    }

    @Test fun removePage_keepsLastPage() {
        val l = layout().copy(pages = 1)
        assertSame(l, Grid.removePage(l, 0))
    }

    @Test fun span_appsAndFoldersStaySquare() {
        val app = Item("a", Kind.APP, 0, 0, 0, 1, 1, "x/y")
        assertEquals(2 to 2, Grid.span(app, 1, 0, 5, 9))       // dragged right only -> 2x2
        assertEquals(3 to 3, Grid.span(app, 1, 2, 5, 9))       // larger drag wins
        assertEquals(4 to 4, Grid.span(app, 7, 7, 5, 9))       // capped at 4
        assertEquals(2 to 2, Grid.span(app.copy(x = 3), 3, 3, 5, 9))  // only 2 columns left
        assertEquals(1 to 1, Grid.span(app.copy(w = 2, h = 2), -3, -3, 5, 9))
    }

    @Test fun span_widgetsFree() {
        val d = Item("d", Kind.DATE, 0, 0, 0, 2, 2)
        assertEquals(4 to 2, Grid.span(d, 2, 0, 5, 9))
        assertEquals(2 to 2, Grid.span(d, -1, -1, 5, 9))       // min size
    }
}
