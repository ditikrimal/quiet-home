package app.quiet.home.data

import android.content.Context
import org.json.JSONObject

/**
 * What the Quiet lock screen (QuietRed in SystemUI) shows in its weather pill: Settings.Global "quiet_lock_info"
 * = {"temp","label","match"?,"at"}. SystemUI never goes online itself; "at" is when the weather was fetched
 * (the lock screen hides the pill once that is 6 h old).
 */
object LockInfo {
    const val KEY = "quiet_lock_info"
    private const val MATCH_WINDOW_MS = 48 * 3_600_000L
    private var last: String? = null

    fun json(w: WeatherInfo?, m: MatchInfo?, nowMs: Long): String? {
        if (w == null) return null
        val o = JSONObject().put("temp", w.temp).put("label", w.label).put("at", w.at)
        matchLine(m, nowMs)?.let { o.put("match", it) }
        return o.toString()
    }

    /** "FCB IN 15H" (minutes only under an hour), "FCB 2–1 · 67'" while live, nothing otherwise */
    private fun matchLine(m: MatchInfo?, nowMs: Long): String? = when (m) {
        is Upcoming -> if (m.kickoffUtcMs - nowMs in 0..MATCH_WINDOW_MS) {
            val c = MatchText.countdown(m.kickoffUtcMs, nowMs)
            "FCB " + if (c.contains('H')) c.substringBefore('H') + "H" else c
        } else null
        is Live -> "FCB ${m.us}–${m.them} · ${m.minute}"
        else -> null
    }

    /** writes the key when it changed (Quiet Home holds WRITE_SECURE_SETTINGS) */
    fun publish(ctx: Context, w: WeatherInfo?, m: MatchInfo?, nowMs: Long = System.currentTimeMillis()) {
        val j = json(w, m, nowMs) ?: return
        if (j == last) return
        if (runCatching { android.provider.Settings.Global.putString(ctx.contentResolver, KEY, j) }.getOrDefault(false)) last = j
    }
}
