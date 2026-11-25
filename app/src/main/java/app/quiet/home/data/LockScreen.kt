package app.quiet.home.data

import android.content.Context
import org.json.JSONObject

/**
 * The Quiet lock screen + AOD (drawn by QuietRed in SystemUI). Stored as JSON in Settings.Global "quiet_lock";
 * SystemUI watches the key and applies changes live. A missing key means the stock Nothing lock screen.
 */
data class LockScreen(
    val on: Boolean = true,
    /** seconds the AOD stays before the screen goes fully off; 0 = always on */
    val aodTimeout: Int = 30,
    /** double tap wakes the phone (AOD and black screen) */
    val tapWake: Boolean = true,
    /** double tap on an empty part of the lock screen puts the phone to sleep */
    val tapSleep: Boolean = true,
) {
    fun toJson(): String = JSONObject().put("on", on).put("aodTimeout", aodTimeout)
        .put("tapDouble", tapWake).put("tapSleep", tapSleep).toString()

    companion object {
        const val KEY = "quiet_lock"
        val TIMEOUTS = listOf(30, 60, 120, 0)

        fun parse(s: String?): LockScreen {
            val o = runCatching { JSONObject(s ?: return LockScreen()) }.getOrNull() ?: return LockScreen()
            val d = LockScreen()
            return LockScreen(
                on = o.optBoolean("on", d.on),
                aodTimeout = o.optInt("aodTimeout", d.aodTimeout).takeIf { it in TIMEOUTS } ?: d.aodTimeout,
                tapWake = o.optBoolean("tapDouble", d.tapWake),
                tapSleep = o.optBoolean("tapSleep", d.tapSleep),
            )
        }
    }
}

object LockScreenStore {
    /** missing key = the lock screen is off (stock Nothing) */
    fun read(ctx: Context): LockScreen {
        val s = android.provider.Settings.Global.getString(ctx.contentResolver, LockScreen.KEY)
        return if (s == null) LockScreen(on = false) else LockScreen.parse(s)
    }

    fun write(ctx: Context, l: LockScreen): Boolean =
        runCatching { android.provider.Settings.Global.putString(ctx.contentResolver, LockScreen.KEY, l.toJson()) }.getOrDefault(false)
}
