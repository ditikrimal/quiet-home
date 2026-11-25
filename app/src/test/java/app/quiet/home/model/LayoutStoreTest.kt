package app.quiet.home.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayoutStoreTest {
    private val default = Layout(5, 7, 1, listOf(Item("d", Kind.DATE, 0, 0, 0, 2, 2)), listOf("p/q"))

    @Test fun store_roundTrip() {
        val f = File.createTempFile("layout", ".txt")
        val l = Layout(5, 8, 2, listOf(Item("x", Kind.APP, 1, 3, 4, 1, 1, "com.a/com.a.Main"), Item("m", Kind.MUSIC, 0, 0, 2, 5, 1)), listOf("a/b", "c/d"))
        LayoutStore(f).save(l)
        assertEquals(l, LayoutStore(f).load { default })
    }

    @Test fun store_corruptFile_returnsDefaultAndRewrites() {
        val f = File.createTempFile("layout", ".txt")
        f.writeText("{oops")
        assertEquals(default, LayoutStore(f).load { default })
        assertEquals(default, LayoutStore(f).load { error("should parse now") })
    }

    @Test fun store_missingFile_returnsDefault() {
        val f = File(System.getProperty("java.io.tmpdir"), "nope-${System.nanoTime()}.txt")
        assertEquals(default, LayoutStore(f).load { default })
        assertTrue(f.exists())
    }

    @Test fun store_unknownKindLine_isSkippedNotWholeLayout() {
        val f = File.createTempFile("layout", ".txt")
        f.writeText(listOf("meta|5|7|1", "item|x|APP|0|0|0|1|1|a/b", "item|y|HOLOGRAM|0|1|0|1|1|", "dock|a/b").joinToString("\n"))
        val l = LayoutStore(f).load { default }
        assertEquals(listOf("x"), l.items.map { it.id })
        assertEquals(listOf("a/b"), l.dock)
    }

    @Test fun store_itemOutsideGrid_isDropped() {
        val f = File.createTempFile("layout", ".txt")
        f.writeText(listOf("meta|5|7|1", "item|x|APP|0|4|0|2|1|a/b", "item|y|APP|3|0|0|1|1|c/d", "item|z|APP|0|0|0|1|1|e/f").joinToString("\n"))
        assertEquals(listOf("z"), LayoutStore(f).load { default }.items.map { it.id })
    }

    @Test fun store_unwritableFile_doesNotThrow() {
        val dir = File.createTempFile("dir", "").apply { delete(); mkdirs() }
        val f = File(dir, "missing-subdir/layout.txt")
        assertEquals(default, LayoutStore(f).load { default })   // save fails silently, default still returned
    }
}
