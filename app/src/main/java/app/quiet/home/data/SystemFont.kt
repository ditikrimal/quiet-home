package app.quiet.home.data

/**
 * The phone-wide text font, set by the quiet_font Magisk module at boot.
 * The choice lives in /data/adb/quiet_font/choice: inter | instrument | roboto (= stock).
 * Fonts are loaded when the phone starts, so a change only shows after a restart.
 */
object SystemFont {
    const val INTER = "inter"
    const val INSTRUMENT = "instrument"
    const val ROBOTO = "roboto"
    val ALL = listOf(INTER, INSTRUMENT, ROBOTO)

    private const val DIR = "/data/adb/quiet_font"
    private const val MODULE = "/data/adb/modules/quiet_font"

    data class State(val installed: Boolean, val chosen: String, val active: String)

    /** what's chosen and what this boot actually runs (root; blocking - call off the main thread) */
    fun read(): State {
        val out = su("[ -d $MODULE ] && [ ! -f $MODULE/disable ] && echo yes; cat $DIR/choice; cat $DIR/applied")
            ?: return State(false, ROBOTO, ROBOTO)
        val lines = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val installed = lines.firstOrNull() == "yes"
        val rest = if (installed) lines.drop(1) else lines
        val chosen = rest.getOrNull(0)?.takeIf { it in ALL } ?: ROBOTO
        // "applied" is written at boot only when a swap happened; missing = stock Roboto
        val active = rest.getOrNull(1)?.substringBefore(' ')?.takeIf { it in ALL } ?: ROBOTO
        return State(installed, chosen, active)
    }

    /** save the choice and restart the phone (root) */
    fun applyAndRestart(choice: String) {
        require(choice in ALL)
        Thread { su("echo $choice > $DIR/choice && sync && svc power reboot") }.start()
    }

    private fun su(cmd: String): String? = runCatching {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val text = p.inputStream.bufferedReader().readText()
        p.waitFor()
        text
    }.getOrNull()
}
