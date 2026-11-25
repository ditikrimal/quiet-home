package app.quiet.home.data

import android.content.Context
import org.json.JSONObject

/**
 * Layout of the quick settings deck that QuietRed draws inside Nothing's shade.
 * Stored as JSON in Settings.Global "quiet_qs_deck"; SystemUI watches the key and rebuilds live.
 */
data class QsDeck(
    val on: Boolean = true,
    /** which side the brightness/volume sliders sit on: "left" | "right" */
    val sliders: String = "right",
    val bright: Boolean = true,
    val vol: Boolean = true,
    /** "replace" = the media card takes the pills' place while something plays; "off" */
    val media: String = "replace",
    /** circles in the first-swipe row, 4..6 */
    val quick: Int = 5,
    /** tile icon set: "dotted" (our overlay) | "plain" (Nothing's own) */
    val icons: String = "dotted",
) {
    fun toJson(): String = JSONObject()
        .put("on", on).put("sliders", sliders).put("bright", bright).put("vol", vol)
        .put("media", media).put("quick", quick).put("icons", icons).toString()

    companion object {
        const val KEY = "quiet_qs_deck"

        fun parse(s: String?): QsDeck {
            val o = runCatching { JSONObject(s ?: return QsDeck()) }.getOrNull() ?: return QsDeck()
            val d = QsDeck()
            fun pick(key: String, allowed: Set<String>, def: String) = o.optString(key, def).takeIf { it in allowed } ?: def
            return QsDeck(
                on = o.optBoolean("on", d.on),
                sliders = pick("sliders", setOf("left", "right"), d.sliders),
                bright = o.optBoolean("bright", d.bright),
                vol = o.optBoolean("vol", d.vol),
                media = pick("media", setOf("replace", "off"), d.media),
                quick = o.optInt("quick", d.quick).coerceIn(4, 6),
                icons = pick("icons", setOf("dotted", "plain"), d.icons),
            )
        }
    }
}

/** Reads and writes the deck config; writing also switches the icon overlay when the style changes. */
object QsDeckStore {
    private const val ICON_OVERLAY = "app.quiet.overlay.qsicons"

    fun read(ctx: Context): QsDeck = QsDeck.parse(android.provider.Settings.Global.getString(ctx.contentResolver, QsDeck.KEY))

    private const val BACKUP = "quiet_qs_tiles_backup"
    private val REPLACED = setOf("wifi", "bt", "internet")

    fun write(ctx: Context, d: QsDeck) {
        val cr = ctx.contentResolver
        val old = read(ctx)
        val json = d.toJson()
        val ok = runCatching { android.provider.Settings.Global.putString(cr, QsDeck.KEY, json) }.getOrDefault(false)
        if (!ok) su("settings put global ${QsDeck.KEY} '${json}'")
        // SystemUI caches tile icons and reads the grid layout once, so both changes need it restarted (once)
        val restart = (old.on != d.on && swapTiles(ctx, d.on)) || old.icons != d.icons
        val overlay = if (old.icons != d.icons) "cmd overlay ${if (d.icons == "dotted") "enable" else "disable"} $ICON_OVERLAY; " else ""
        if (restart) su("${overlay}sleep 1; kill \$(pidof com.android.systemui)")
    }

    /**
     * Deck on: keep the user's grid layout aside and write it without Wi-Fi / Bluetooth (the pills replace
     * them), tiles moved up. Deck off: put the kept layout back. Returns true when SystemUI must reload.
     */
    private fun swapTiles(ctx: Context, on: Boolean): Boolean = runCatching {
        val cr = ctx.contentResolver
        val current = android.provider.Settings.Secure.getString(cr, QsTiles.KEY) ?: return false
        if (on) {
            if (android.provider.Settings.Global.getString(cr, BACKUP) == null) android.provider.Settings.Global.putString(cr, BACKUP, current)
            android.provider.Settings.Secure.putString(cr, QsTiles.KEY, QsTiles.pack(current, REPLACED))
        } else {
            val kept = android.provider.Settings.Global.getString(cr, BACKUP) ?: return false
            android.provider.Settings.Secure.putString(cr, QsTiles.KEY, kept)
            android.provider.Settings.Global.putString(cr, BACKUP, null)
        }
        true
    }.onFailure { android.util.Log.w("QH", "qs tiles swap", it) }.getOrDefault(false)

    private fun su(cmd: String) = Thread {
        runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)).waitFor() }
    }.start()
}
