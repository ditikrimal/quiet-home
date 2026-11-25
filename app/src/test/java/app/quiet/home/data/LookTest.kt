package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LookTest {
    @Test fun packFor_sameFollowsOverall() {
        val l = Look(pack = "p.over")
        assertEquals("p.over", l.packFor(Area.DOCK))
        assertEquals("p.over", l.packFor(Area.DRAWER, "a/b"))
    }

    @Test fun packFor_areaOverrideOnlyThatArea() {
        val l = Look(pack = "p.over", packDock = "p.dock")
        assertEquals("p.dock", l.packFor(Area.DOCK))
        assertEquals("p.over", l.packFor(Area.HOME))
    }

    @Test fun packFor_singleAppChoiceWinsEverywhere() {
        val l = Look(pack = "p.over", packDock = "p.dock", custom = mapOf("a/b" to Look.APP_ICONS))
        assertEquals(Look.APP_ICONS, l.packFor(Area.DOCK, "a/b"))
        assertEquals(Look.APP_ICONS, l.packFor(Area.DRAWER, "a/b"))
        assertEquals("p.dock", l.packFor(Area.DOCK, "c/d"))
    }

    @Test fun size_multipliesOverallAndArea() {
        val l = Look(sizeAll = 1.2f, sizeDrawer = 0.5f)
        assertEquals(0.6f, l.size(Area.DRAWER), 1e-4f)
        assertEquals(1.2f, l.size(Area.HOME), 1e-4f)
    }

    @Test fun plate_areaFollowsAllUnlessSet() {
        val l = Look(iconBg = "circle", plateStyle = "tint", plateOpacity = 0.6f, bgDock = "none", styleDrawer = "glass", opacityDrawer = 0.3f)
        assertEquals("circle", l.bg(Area.HOME)); assertEquals("none", l.bg(Area.DOCK)); assertEquals("circle", l.bg(Area.DRAWER))
        assertEquals("tint", l.style(Area.HOME)); assertEquals("glass", l.style(Area.DRAWER))
        assertEquals(0.6f, l.opacity(Area.HOME), 1e-4f); assertEquals(0.3f, l.opacity(Area.DRAWER), 1e-4f)
    }
}
