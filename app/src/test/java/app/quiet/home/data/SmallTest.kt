package app.quiet.home.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SmallTest {
    private val ktm = ZoneId.of("Asia/Kathmandu")

    @Test fun alarmText_none() {
        assertEquals("NO ALARM" to "", Small.alarmText(null, ktm))
    }

    @Test fun alarmText_timeAndDay() {
        val tue730 = ZonedDateTime.of(2026, 11, 24, 7, 30, 0, 0, ktm).toInstant().toEpochMilli()   // a Tuesday
        assertEquals("07:30" to "TUE", Small.alarmText(tue730, ktm))
    }

    @Test fun ringer_cyclesNormalVibrateSilent() {
        // AudioManager: RINGER_MODE_SILENT 0, VIBRATE 1, NORMAL 2
        assertEquals(1, Ringer.next(2))
        assertEquals(0, Ringer.next(1))
        assertEquals(2, Ringer.next(0))
    }

    @Test fun ringer_shellNames() {
        // the shell path sets the ringer like the quick-settings tile does, without switching on Do Not Disturb
        assertEquals("NORMAL", Ringer.shellName(2))
        assertEquals("VIBRATE", Ringer.shellName(1))
        assertEquals("SILENT", Ringer.shellName(0))
    }
}
