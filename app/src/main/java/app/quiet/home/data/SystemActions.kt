package app.quiet.home.data

import android.annotation.SuppressLint
import android.content.Context

/** Small system shortcuts a launcher is expected to offer. */
object SystemActions {
    /** pull down the notification shade (needs EXPAND_STATUS_BAR, a normal permission) */
    @SuppressLint("WrongConstant")
    fun expandNotifications(ctx: Context) {
        runCatching {
            val sb = ctx.getSystemService("statusbar")
            sb.javaClass.getMethod("expandNotificationsPanel").invoke(sb)
        }
    }

    /** lock the screen: root (input keyevent SLEEP), else the accessibility service; asks once to turn it on */
    fun lock(ctx: Context) {
        if (Caps.root) {
            Thread { runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "input keyevent 223")).waitFor() } }.start()
            return
        }
        if (LockService.lock()) return
        android.widget.Toast.makeText(ctx, "Turn on Quiet Home under Installed apps to lock with a double tap", android.widget.Toast.LENGTH_LONG).show()
        runCatching {
            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** make the Nothing launcher the home app again (root), then go home */
    fun useNothingLauncher(ctx: Context) {
        Thread {
            runCatching {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd package set-home-activity com.nothing.launcher/com.android.searchlauncher.SearchLauncher")).waitFor()
            }
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }.start()
    }
}
