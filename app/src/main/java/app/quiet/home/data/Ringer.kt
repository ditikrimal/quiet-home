package app.quiet.home.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Text helpers for the small widgets. */
object Small {
    /** next alarm as ("07:30", "TUE"), or ("NO ALARM", "") */
    fun alarmText(nextMs: Long?, zone: ZoneId): Pair<String, String> {
        nextMs ?: return "NO ALARM" to ""
        val t = Instant.ofEpochMilli(nextMs).atZone(zone)
        return t.format(DateTimeFormatter.ofPattern("HH:mm")) to t.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)).uppercase()
    }
}

/** Ringer mode for the ringer circle: ring -> vibrate -> silent -> ring. */
object Ringer {
    private val _mode = MutableStateFlow(AudioManager.RINGER_MODE_NORMAL)
    val mode: StateFlow<Int> = _mode
    @Volatile private var started = false

    fun next(mode: Int): Int = when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
        AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
        else -> AudioManager.RINGER_MODE_NORMAL
    }

    fun shellName(mode: Int): String = when (mode) {
        AudioManager.RINGER_MODE_SILENT -> "SILENT"
        AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
        else -> "NORMAL"
    }

    fun start(c: Context) {
        val am = c.getSystemService(AudioManager::class.java)
        _mode.value = am.ringerMode
        if (started) return
        started = true
        c.applicationContext.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) { _mode.value = am.ringerMode }
        }, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION))
    }

    /**
     * Set the next mode the way the quick-settings tile does (`cmd audio set-ringer-mode`, through root):
     * an app's own AudioManager.setRingerMode(SILENT) makes Android switch on Do Not Disturb as well.
     * Falls back to AudioManager without root. Blocking; the shown state is what the system took.
     */
    fun cycle(c: Context) {
        val am = c.getSystemService(AudioManager::class.java)
        val target = next(am.ringerMode)
        val ok = runCatching {
            Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd audio set-ringer-mode " + shellName(target))).waitFor() == 0
        }.getOrDefault(false)
        if (!ok) runCatching { am.ringerMode = target }
        _mode.value = am.ringerMode
    }
}
