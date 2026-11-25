package app.quiet.home.data

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

/**
 * What this phone lets Quiet Home do. On a rooted phone with QuietRed everything is on; on a normal phone the
 * root-only pages are hidden and each root shortcut uses its non-root fallback.
 * Testing on a rooted phone: `setprop debug.quiethome.noroot 1` + restart Quiet Home pretends there is no root.
 */
object Caps {
    private fun prop(k: String): String = runCatching {
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, k) as String
    }.getOrDefault("")

    /** su is present (checked by file, so a phone without root never sees a prompt) */
    val root: Boolean by lazy {
        prop("debug.quiethome.noroot") != "1" &&
            listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su").any { File(it).exists() }
    }

    fun secureSettings(c: Context) = c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** QuietRed (the LSPosed module that draws the quick settings deck and the lock screen) is installed */
    fun quietRed(c: Context) = root && runCatching { c.packageManager.getPackageInfo("app.quiet.qsred", 0); true }.getOrDefault(false)

    /** quick settings deck + lock screen pages: need QuietRed and the secure-settings grant */
    fun systemUi(c: Context) = quietRed(c) && secureSettings(c)
}
