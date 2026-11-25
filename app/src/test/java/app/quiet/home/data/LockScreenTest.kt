package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LockScreenTest {
    @Test fun roundTrip_keepsEveryField() {
        val l = LockScreen(on = false, aodTimeout = 120, tapWake = false, tapSleep = false)
        assertEquals(l, LockScreen.parse(l.toJson()))
    }

    @Test fun parse_missingOrBroken_givesDefaults() {
        assertEquals(LockScreen(), LockScreen.parse(null))
        assertEquals(LockScreen(), LockScreen.parse("on:true"))      // what a mangled shell write looks like
    }

    @Test fun defaults_areOnWith30sAndBothTaps() {
        val d = LockScreen()
        assertEquals(true, d.on); assertEquals(30, d.aodTimeout); assertEquals(true, d.tapWake); assertEquals(true, d.tapSleep)
    }

    @Test fun parse_unknownTimeout_fallsBackTo30() {
        assertEquals(30, LockScreen.parse("{\"aodTimeout\":45}").aodTimeout)
        assertEquals(0, LockScreen.parse("{\"aodTimeout\":0}").aodTimeout)   // always on
    }

    @Test fun json_usesTheKeysQuietRedReads() {
        val j = org.json.JSONObject(LockScreen(tapWake = false).toJson())
        assertEquals(false, j.getBoolean("tapDouble"))
        assertEquals(true, j.getBoolean("tapSleep"))
        assertEquals(30, j.getInt("aodTimeout"))
    }
}
