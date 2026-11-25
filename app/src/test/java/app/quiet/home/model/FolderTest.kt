package app.quiet.home.model

import org.junit.Assert.*
import org.junit.Test

class FolderTest {
    private fun layout(vararg items: Item) = Layout(cols = 5, rows = 7, pages = 1, items = items.toList(), dock = emptyList())
    private fun app(id: String, x: Int, c: String) = Item(id, Kind.APP, 0, x, 0, 1, 1, c)

    @Test fun encode_roundTrip_andNameSanitised() {
        val t = Folder.encode("Social|;x", listOf("a/b", "c/d"))
        assertEquals("Social x", Folder.name(t))
        assertEquals(listOf("a/b", "c/d"), Folder.apps(t))
        assertEquals(emptyList<String>(), Folder.apps(Folder.encode("Empty", emptyList())))
    }

    @Test fun merge_appOntoApp_makesFolderAtTarget() {
        val l = layout(app("a", 0, "p/A"), app("b", 3, "q/B"))
        val r = Grid.merge(l, "b", "a")!!
        val f = r.items.single()
        assertEquals(Kind.FOLDER, f.kind)
        assertEquals(0 to 0, f.x to f.y)
        assertEquals(listOf("p/A", "q/B"), Folder.apps(f.target))
    }

    @Test fun merge_appOntoFolder_appends_andSkipsDuplicates() {
        val folder = Item("f", Kind.FOLDER, 0, 0, 0, 1, 1, Folder.encode("Folder", listOf("p/A", "q/B")))
        val r = Grid.merge(layout(folder, app("c", 2, "r/C")), "c", "f")!!
        assertEquals(listOf("p/A", "q/B", "r/C"), Folder.apps(r.items.single().target))
        val dup = Grid.merge(layout(folder, app("d", 2, "p/A")), "d", "f")!!
        assertEquals(listOf("p/A", "q/B"), Folder.apps(dup.items.single().target))
    }

    @Test fun merge_widgetOrFolderDragged_rejected() {
        val l = layout(app("a", 0, "p/A"), Item("w", Kind.TORCH, 0, 3, 0, 1, 1))
        assertNull(Grid.merge(l, "w", "a"))
        assertNull(Grid.merge(l, "a", "w"))
        assertNull(Grid.merge(l, "a", "a"))
    }

    @Test fun removeFromFolder_lastButOne_turnsBackIntoApp() {
        val folder = Item("f", Kind.FOLDER, 0, 2, 3, 1, 1, Folder.encode("Folder", listOf("p/A", "q/B")))
        val r = Grid.removeFromFolder(layout(folder), "f", "q/B")
        val left = r.items.first { it.id == "f" }
        assertEquals(Kind.APP, left.kind); assertEquals("p/A", left.target); assertEquals(2 to 3, left.x to left.y)
        val out = r.items.first { it.id != "f" }
        assertEquals("q/B", out.target); assertEquals(Kind.APP, out.kind)
        assertTrue(Grid.fits(r, out))
    }

    @Test fun removeMissingApps_prunesFolders() {
        val folder = Item("f", Kind.FOLDER, 0, 0, 0, 1, 1, Folder.encode("Folder", listOf("p/A", "q/B", "r/C")))
        val r = Grid.removeMissingApps(layout(folder), setOf("p/A", "r/C"))
        assertEquals(listOf("p/A", "r/C"), Folder.apps(r.items.single().target))
        val single = Grid.removeMissingApps(layout(folder), setOf("r/C")).items.single()
        assertEquals(Kind.APP, single.kind); assertEquals("r/C", single.target)
        assertTrue(Grid.removeMissingApps(layout(folder), emptySet()).items.isEmpty())
    }

    @Test fun appWidget_targetRoundTrip() {
        val t = AppWidget.encode(42, "com.x/com.x.Provider")
        assertEquals(42, AppWidget.id(t))
        assertEquals("com.x/com.x.Provider", AppWidget.provider(t))
        assertEquals(-1, AppWidget.id("garbage"))
    }
}
