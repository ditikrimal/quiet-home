package app.quiet.home

import app.quiet.home.model.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLayoutTest {
    @Test fun usesTheGivenDockAndApps_noHardcodedComponents() {
        val dock = listOf("a.dialer/.D", "a.browser/.B")
        val apps = listOf("x.one/.Main", "x.two/.Main")
        val l = HomeViewModel.defaultLayout(6, dock, apps)
        assertEquals(dock, l.dock)
        val placed = l.items.filter { it.kind == Kind.APP }
        assertEquals(apps, placed.map { it.target })
        assertTrue(placed.all { it.y == 5 })                       // bottom row
        assertEquals(listOf(0, 1), placed.map { it.x })
    }

    @Test fun neutralWidgets_noMatchCard() {
        val l = HomeViewModel.defaultLayout(6, emptyList(), emptyList())
        assertTrue(l.items.none { it.kind == Kind.MATCH || it.kind == Kind.PHOTO })
        assertTrue(l.items.any { it.kind == Kind.CLOCK })
    }

    @Test fun atMostFiveApps() {
        val apps = (1..8).map { "p$it/.M" }
        assertEquals(5, HomeViewModel.defaultLayout(6, emptyList(), apps).items.count { it.kind == Kind.APP })
    }
}
