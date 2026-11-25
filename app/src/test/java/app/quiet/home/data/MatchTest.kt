package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MatchTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private fun t(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test fun next_parsesUpcoming() {
        val m = MatchParser.parse(res("fotmob_team_next.json"), nowMs = t("2026-11-19T12:00:00Z"))
        assertEquals(Upcoming(competition = "Bundesliga", opponent = "Köln", home = true, kickoffUtcMs = t("2026-11-20T19:30:00Z")), m)
    }

    @Test fun live_parsesScoreAndMinute() {
        val m = MatchParser.parse(res("fotmob_team_live.json"), nowMs = t("2026-11-20T20:40:00Z"))
        assertTrue(m is Live)
        m as Live
        assertEquals(2, m.us); assertEquals(1, m.them); assertEquals("67'", m.minute); assertEquals("Köln", m.opponent)
    }

    @Test fun recentLast_isFinished() {
        // last match Mainz 1 - 2 Bayern, kicked off 2026-11-07 14:30Z; Bayern away
        val m = MatchParser.parse(res("fotmob_team_next.json"), nowMs = t("2026-11-07T18:00:00Z"))
        assertTrue(m is Finished)
        m as Finished
        assertEquals(2, m.us); assertEquals(1, m.them); assertEquals(false, m.home); assertEquals("Mainz", m.opponent)
    }

    @Test fun garbage_returnsNull() {
        assertNull(MatchParser.parse("{}", nowMs = 0))
        assertNull(MatchParser.parse("not json", nowMs = 0))
    }

    @Test fun countdown() {
        val now = t("2026-11-19T12:00:00Z")
        val h = 3_600_000L; val mi = 60_000L
        assertEquals("IN 2D 6H", MatchText.countdown(now + 54 * h, now))
        assertEquals("IN 5H 10M", MatchText.countdown(now + 5 * h + 10 * mi, now))
        assertEquals("IN 9M", MatchText.countdown(now + 9 * mi, now))
        assertEquals("NOW", MatchText.countdown(now - mi, now))
    }
}
