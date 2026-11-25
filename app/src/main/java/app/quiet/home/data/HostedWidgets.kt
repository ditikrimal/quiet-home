package app.quiet.home.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup

/**
 * Widgets from other apps. One AppWidgetHost for the whole launcher; host views are cached by
 * widget id so paging, edit mode and recomposition never rebuild (and flicker) a widget.
 */
object HostedWidgets {
    const val HOST_ID = 0x5148 // "QH"
    private lateinit var app: Context
    lateinit var host: AppWidgetHost; private set
    lateinit var awm: AppWidgetManager; private set
    private val views = HashMap<Int, AppWidgetHostView>()
    private val sizes = HashMap<Int, Pair<Int, Int>>()

    fun init(ctx: Context) {
        if (::host.isInitialized) return
        app = ctx.applicationContext
        awm = AppWidgetManager.getInstance(app)
        host = AppWidgetHost(app, HOST_ID)
    }

    fun startListening() = runCatching { host.startListening() }
    fun stopListening() = runCatching { host.stopListening() }

    /** every provider in every profile, sorted by app then widget name */
    fun providers(): List<AppWidgetProviderInfo> {
        val pm = app.packageManager
        val la = app.getSystemService(android.content.pm.LauncherApps::class.java)
        return la.profiles.flatMap { awm.getInstalledProvidersForProfile(it) }
            .filterNot { it.provider.packageName.startsWith("app.quiet.") }
            .sortedWith(compareBy({ appLabel(it.provider.packageName).lowercase() }, { it.loadLabel(pm).lowercase() }))
    }

    fun appLabel(pkg: String): String = runCatching {
        app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { awm.getAppWidgetInfo(id) }.getOrNull()

    /** the cached host view for [id], detached from any old parent; null if the widget is gone */
    fun view(id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        val v = views.getOrPut(id) { host.createView(app, id, info).apply { setPadding(0, 0, 0, 0) } }
        (v.parent as? ViewGroup)?.removeView(v)
        return v
    }

    /** tell the widget how big it is (dp), only when it changed */
    fun setSize(id: Int, wDp: Int, hDp: Int) {
        if (sizes[id] == wDp to hDp) return
        sizes[id] = wDp to hDp
        runCatching { views[id]?.updateAppWidgetSize(Bundle(), listOf(SizeF(wDp.toFloat(), hDp.toFloat()))) }
    }

    fun allocate(): Int = host.allocateAppWidgetId()

    /** bind without a dialog; true when this launcher is allowed to bind widgets */
    fun bind(id: Int, info: AppWidgetProviderInfo): Boolean =
        runCatching { awm.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null) }.getOrDefault(false)

    /** root: allow this launcher to bind widgets without asking (what the system dialog's "always allow" does) */
    fun grantBindWithRoot(): Boolean = runCatching {
        Runtime.getRuntime().exec(arrayOf("su", "-c", "appwidget grantbind --package ${app.packageName} --user 0")).waitFor() == 0
    }.getOrDefault(false)

    fun delete(id: Int) {
        views.remove(id); sizes.remove(id)
        runCatching { host.deleteAppWidgetId(id) }
    }

    /** ids the host holds that the layout no longer uses (left over from crashes or cancelled adds) */
    fun deleteUnused(used: Set<Int>) {
        runCatching { host.appWidgetIds }.getOrNull()?.filter { it !in used }?.forEach(::delete)
    }

    /** default span: the provider's own target cells (Android 12+), else its min size over our cell size */
    fun defaultSpan(info: AppWidgetProviderInfo, cellDp: Float, cols: Int, rows: Int): Pair<Int, Int> {
        val d = app.resources.displayMetrics.density
        fun cells(px: Int) = kotlin.math.ceil(px / d / cellDp).toInt()
        val w = if (info.targetCellWidth > 0) info.targetCellWidth else cells(info.minWidth)
        val h = if (info.targetCellHeight > 0) info.targetCellHeight else cells(info.minHeight)
        return w.coerceIn(1, cols) to h.coerceIn(1, rows)
    }
}
