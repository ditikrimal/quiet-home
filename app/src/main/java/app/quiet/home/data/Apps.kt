package app.quiet.home.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AppEntry(val component: String, val label: String, val user: UserHandle)

/** Launchable apps for every profile, kept fresh through LauncherApps callbacks. */
class Apps(private val ctx: Context) {
    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val _list = MutableStateFlow<List<AppEntry>>(emptyList())
    val list: StateFlow<List<AppEntry>> = _list

    /** our own helper packages never show in the drawer */
    private fun hidden(pkg: String) = pkg.startsWith("app.quiet.icons") || pkg == ctx.packageName || pkg == "app.quiet.widgets"

    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** packages that were uninstalled (not merely unavailable) */
    val removed = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8)

    fun refresh() = worker.execute { refreshNow() }

    private fun refreshNow() {
        _list.value = la.profiles.flatMap { u ->
            la.getActivityList(null, u).filterNot { hidden(it.componentName.packageName) }.map {
                AppEntry(it.componentName.flattenToString().let { s -> normalize(s) }, it.label.toString(), u)
            }
        }.sortedBy { it.label.lowercase() }
    }

    private val cb = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) { removed.tryEmit(p); refresh() }
        override fun onPackageAdded(p: String, u: UserHandle) = refresh()
        override fun onPackageChanged(p: String, u: UserHandle) = refresh()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
    }

    init { refresh(); la.registerCallback(cb, Handler(Looper.getMainLooper())) }

    fun close() { la.unregisterCallback(cb); worker.shutdown() }

    /** opens [component]; with [from] (its icon on screen) and [view] the app window grows out of the icon */
    fun launch(component: String, from: Rect? = null, view: android.view.View? = null) {
        val e = _list.value.firstOrNull { it.component == component }
        val cn = ComponentName.unflattenFromString(component) ?: return
        val opts = if (from != null && view != null && !from.isEmpty)
            android.app.ActivityOptions.makeScaleUpAnimation(view, from.left, from.top, from.width(), from.height())
                .also {
                    if (privileged) overrideTask(it)
                    // show the app's icon on its splash while it loads (as the stock launcher does), not a blank window
                    if (android.os.Build.VERSION.SDK_INT >= 33) it.setSplashScreenStyle(android.window.SplashScreen.SPLASH_SCREEN_STYLE_ICON)
                }.toBundle() else null
        if (opts != null) app.quiet.home.ui.Motion.launching.value = true
        val user = e?.user ?: android.os.Process.myUserHandle()
        runCatching {
            if (opts != null && view != null && user == android.os.Process.myUserHandle()) {
                // started from our own activity so the system keeps the grow-from-icon animation
                // (LauncherApps.startMainActivity drops it)
                view.context.startActivity(android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_LAUNCHER).setComponent(cn)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    .apply { sourceBounds = from }, opts)
            } else la.startMainActivity(cn, user, from, opts)
        }.onFailure { app.quiet.home.ui.Motion.launching.value = false }
    }

    /**
     * The system only animates a NEW TASK with the caller's options when the hidden
     * mOverrideTaskTransition flag is set (launchers have it via a system API). Set it directly.
     */
    private fun overrideTask(o: android.app.ActivityOptions) {
        runCatching {
            org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("Landroid/app/ActivityOptions;")
            val cls = Class.forName("android.app." + "ActivityOptions")
            val all = cls.declaredFields
            if (!logged) { logged = true; android.util.Log.i("QH", "AO fields: " + all.filter { "ver" in it.name || "ask" in it.name || "nim" in it.name }.joinToString { it.name }) }
            val f = all.first { it.name == "mOverride" + "TaskTransition" }
            f.isAccessible = true
            f.setBoolean(o, true)
        }.onFailure { android.util.Log.w("QH", "override task transition", it) }
    }
    private var logged = false
    /** only a privileged Quiet Home may override the task animation; otherwise the start is refused */
    private val privileged by lazy {
        ctx.checkSelfPermission("android.permission.START_TASKS_FROM_RECENTS") == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun appInfo(component: String) {
        val e = _list.value.firstOrNull { it.component == component } ?: return
        ComponentName.unflattenFromString(component)?.let { runCatching { la.startAppDetailsActivity(it, e.user, null, null) } }
    }

    /** system uninstall dialog for [component]'s package */
    fun uninstall(component: String) {
        val pkg = component.substringBefore('/')
        runCatching {
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DELETE, android.net.Uri.parse("package:$pkg"))
                .putExtra(android.content.Intent.EXTRA_USER, _list.value.firstOrNull { it.component == component }?.user)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { android.util.Log.w("QH", "uninstall $pkg", it) }
    }

    fun version(component: String): String? = runCatching {
        ctx.packageManager.getPackageInfo(component.substringBefore('/'), 0).versionName
    }.getOrNull()

    /** the app's own long-press shortcuts (static first, then dynamic), up to [max] */
    fun shortcuts(component: String, max: Int = 4): List<android.content.pm.ShortcutInfo> = runCatching {
        if (!la.hasShortcutHostPermission()) return emptyList()
        val e = _list.value.firstOrNull { it.component == component } ?: return emptyList()
        val q = LauncherApps.ShortcutQuery().setPackage(component.substringBefore('/'))
            .setActivity(ComponentName.unflattenFromString(component))
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        (la.getShortcuts(q, e.user) ?: emptyList()).filter { it.isEnabled }
            .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank })).take(max)
    }.getOrDefault(emptyList())

    fun shortcutIcon(s: android.content.pm.ShortcutInfo): android.graphics.drawable.Drawable? =
        runCatching { la.getShortcutIconDrawable(s, ctx.resources.displayMetrics.densityDpi) }.getOrNull()

    fun startShortcut(s: android.content.pm.ShortcutInfo) {
        runCatching { la.startShortcut(s, null, null) }.onFailure { android.util.Log.w("QH", "shortcut ${s.id}", it) }
    }

    companion object {
        /** "pkg/.Cls" → "pkg/pkg.Cls" so layout, icon packs and LauncherApps agree */
        fun normalize(c: String): String {
            val (p, cls) = c.split('/', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            return if (cls.startsWith(".")) "$p/$p$cls" else c
        }
    }
}
