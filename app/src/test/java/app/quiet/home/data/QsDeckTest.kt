package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Test

class QsDeckTest {
    @Test fun roundTrip_keepsEveryField() {
        val d = QsDeck(on = false, sliders = "left", bright = false, vol = true, media = "off", quick = 4, icons = "plain")
        assertEquals(d, QsDeck.parse(d.toJson()))
    }

    @Test fun parse_missingOrBroken_givesDefaults() {
        assertEquals(QsDeck(), QsDeck.parse(null))
        assertEquals(QsDeck(), QsDeck.parse(""))
        assertEquals(QsDeck(), QsDeck.parse("garbage"))
    }

    @Test fun parse_clampsCircleCount() {
        assertEquals(6, QsDeck.parse("{\"quick\":9}").quick)
        assertEquals(4, QsDeck.parse("{\"quick\":1}").quick)
    }

    @Test fun parse_unknownChoices_fallBack() {
        val d = QsDeck.parse("{\"sliders\":\"middle\",\"media\":\"x\",\"icons\":\"y\"}")
        assertEquals("right", d.sliders); assertEquals("replace", d.media); assertEquals("dotted", d.icons)
    }
}
