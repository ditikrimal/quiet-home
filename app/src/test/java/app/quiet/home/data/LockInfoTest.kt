package app.quiet.home.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LockInfoTest {
    private val now = 1_800_000_000_000L
    private val h = 3_600_000L
    private val wx = WeatherInfo(temp = 20, code = 0, hi = 24, lo = 13, label = "Clear", at = now - 10 * 60_000L)

    @Test fun weatherAndSoonMatch_giveTempLabelAndCountdownInHours() {
        val o = JSONObject(LockInfo.json(wx, Upcoming("Champions League", "Lille", true, now + 15 * h + 17 * 60_000L), now)!!)
        assertEquals(20, o.getInt("temp"))
        assertEquals("Clear", o.getString("label"))
        assertEquals("FCB IN 15H", o.getString("match"))
        assertEquals(wx.at, o.getLong("at"))        // freshness = when the weather was fetched
    }

    @Test fun matchUnderAnHour_keepsMinutes() {
        val o = JSONObject(LockInfo.json(wx, Upcoming("UCL", "Lille", true, now + 9 * 60_000L), now)!!)
        assertEquals("FCB IN 9M", o.getString("match"))
    }

    @Test fun matchMoreThan48hAway_hasNoMatchLine() {
        val o = JSONObject(LockInfo.json(wx, Upcoming("UCL", "Lille", true, now + 72 * h), now)!!)
        assertFalse(o.has("match"))
    }

    @Test fun liveMatch_showsScoreAndMinute() {
        val o = JSONObject(LockInfo.json(wx, Live("UCL", "Lille", true, 2, 1, "67'"), now)!!)
        assertEquals("FCB 2–1 · 67'", o.getString("match"))
    }

    @Test fun finishedMatch_hasNoMatchLine() {
        val o = JSONObject(LockInfo.json(wx, Finished("UCL", "Lille", true, 2, 1, now - h), now)!!)
        assertFalse(o.has("match"))
    }

    @Test fun noWeather_givesNothing() {
        assertNull(LockInfo.json(null, Upcoming("UCL", "Lille", true, now + h), now))
    }
}
