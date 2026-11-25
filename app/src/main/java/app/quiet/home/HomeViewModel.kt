package app.quiet.home

import app.quiet.home.data.Match as MatchData

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.quiet.home.data.Apps
import app.quiet.home.data.IconPack
import app.quiet.home.model.Grid
import app.quiet.home.model.Item
import app.quiet.home.model.Kind
import app.quiet.home.model.Layout
import app.quiet.home.model.LayoutStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import app.quiet.home.data.Battery
import app.quiet.home.data.Calendar
import app.quiet.home.data.Media
import app.quiet.home.data.Toggles
import app.quiet.home.data.Weather
import app.quiet.home.data.LockInfo
import java.io.File
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import app.quiet.home.data.HostedWidgets
import app.quiet.home.model.AppWidget
import app.quiet.home.model.Folder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.quiet.home.data.Look
import app.quiet.home.data.LookStore
import app.quiet.home.ui.Q

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("home", 0)
    private val store = LayoutStore(File(app.filesDir, "layout.txt"))
    val apps = Apps(app)

    /** width of one grid cell in dp (5 columns, 12dp side margins) */
    val cellDp: Float = app.resources.displayMetrics.let { (it.widthPixels / it.density - 24) / 5 }

    /** rows that fit this screen: square cells on a 5-column grid, minus status bar, dock and page dots */
    val rows: Int = run {
        val m = app.resources.displayMetrics
        val wDp = m.widthPixels / m.density
        val hDp = m.heightPixels / m.density
        val cell = (wDp - 24) / 5
        ((hDp - 44 - 128 - 24) / cell).toInt().coerceIn(5, 12)
    }

    private val _layout = MutableStateFlow(store.load { defaultLayout(rows, defaultDock(app), defaultApps(app)) })
    val layout: StateFlow<Layout> = _layout
    val editing = MutableStateFlow(false)
    val drawerOpen = MutableStateFlow(false)
    val settingsOpen = MutableStateFlow(false)
    /** id of the folder shown open, or null */
    val openFolder = MutableStateFlow<String?>(null)

    fun setAccent(c: Long) {
        prefs.edit().putLong("accent", c).apply()
        Q.red = androidx.compose.ui.graphics.Color(c)
    }

    /** put an app on the home screen at the first free cell (current page first) */
    fun addApp(component: String, page: Int = 0) {
        val l = _layout.value
        for (p in (listOf(page) + (0 until l.pages)).distinct()) {
            val spot = Grid.firstFree(l, 1, 1, p) ?: continue
            update(l.copy(items = l.items + Item("app-" + System.currentTimeMillis(), Kind.APP, p, spot.first, spot.second, 1, 1, component)))
            return
        }
    }
    /** Home button pressed while we were in front */
    val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** page the pager should scroll to (edge drag in edit mode) */
    val scrollRequests = MutableSharedFlow<Int>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** add a built-in widget at its default size on [page], or the first page with room, or a new page */
    fun addWidget(k: Kind, page: Int) = addItem(k, k.defW, k.defH, "", page)

    private fun addItem(k: Kind, w: Int, h: Int, target: String, page: Int) {
        var l = _layout.value
        val id = k.name.lowercase() + "-" + System.currentTimeMillis()
        val pages = (listOf(page) + (0 until l.pages)).distinct()
        for (p in pages) {
            val spot = Grid.firstFree(l, w, h, p) ?: continue
            update(l.copy(items = l.items + Item(id, k, p, spot.first, spot.second, w, h, target))); return
        }
        l = l.copy(pages = l.pages + 1)
        update(l.copy(items = l.items + Item(id, k, l.pages - 1, 0, 0, w, h, target)))
    }

    /** Removes an item; a third-party widget also gives its id back to the system. */
    fun removeItem(id: String) {
        val l = _layout.value
        l.items.find { it.id == id }?.let { if (it.kind == Kind.WIDGET) HostedWidgets.delete(AppWidget.id(it.target)) }
        update(l.copy(items = l.items.filterNot { it.id == id }))
    }

    fun removePage(page: Int) {
        val l = _layout.value
        if (l.pages < 2) return
        l.items.filter { it.page == page && it.kind == Kind.WIDGET }.forEach { HostedWidgets.delete(AppWidget.id(it.target)) }
        update(Grid.removePage(l, page))
    }

    // ---- widgets from other apps: allocate id -> bind (root grant, else system dialog) -> configure -> place
    sealed interface WidgetRequest {
        data class Bind(val intent: android.content.Intent) : WidgetRequest
        data class Configure(val id: Int) : WidgetRequest
    }
    val widgetRequests = MutableSharedFlow<WidgetRequest>(extraBufferCapacity = 1)
    private data class Pending(val id: Int, val info: AppWidgetProviderInfo, val page: Int)
    private var pending: Pending? = null

    fun addAppWidget(info: AppWidgetProviderInfo, page: Int) {
        cancelPending()
        val id = HostedWidgets.allocate()
        pending = Pending(id, info, page)
        viewModelScope.launch {
            val ok = HostedWidgets.bind(id, info) ||
                (withContext(Dispatchers.IO) { HostedWidgets.grantBindWithRoot() } && HostedWidgets.bind(id, info))
            if (ok) afterBind() else widgetRequests.emit(WidgetRequest.Bind(
                android.content.Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)))
        }
    }

    fun onBindResult(ok: Boolean) { if (ok) afterBind() else cancelPending() }
    fun onConfigureResult(ok: Boolean) { if (ok) placePending() else cancelPending() }

    private fun afterBind() {
        val p = pending ?: return
        val optional = p.info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (p.info.configure != null && !optional) widgetRequests.tryEmit(WidgetRequest.Configure(p.id)) else placePending()
    }

    private fun placePending() {
        val p = pending ?: return
        pending = null
        val l = _layout.value
        val (w, h) = HostedWidgets.defaultSpan(p.info, cellDp, l.cols, l.rows)
        addItem(Kind.WIDGET, w, h, AppWidget.encode(p.id, p.info.provider.flattenToString()), p.page)
    }

    private fun cancelPending() { pending?.let { HostedWidgets.delete(it.id) }; pending = null }

    // ---- folders
    fun removeFromFolder(folderId: String, component: String) = update(Grid.removeFromFolder(_layout.value, folderId, component))
    fun renameFolder(folderId: String, name: String) = update(Grid.renameFolder(_layout.value, folderId, name))

    /** icon packs, sizes, dock, drawer and dot settings */
    val lookStore = LookStore(app, systemPack(app) ?: "app.quiet.icons.halftone")
    val look: StateFlow<Look> = lookStore.look
    private val packs = java.util.concurrent.ConcurrentHashMap<String, IconPack>()

    /** loaded once and reused; [Look.APP_ICONS] means the apps' own icons */
    fun pack(id: String): IconPack = packs.getOrPut(id) { IconPack(getApplication(), id.takeIf { it != Look.APP_ICONS }) }

    fun addToDock(component: String) {
        val l = _layout.value
        if (component in l.dock || l.dock.size >= look.value.dockCount) return
        update(l.copy(dock = l.dock + component))
    }

    fun removeFromDock(component: String) { _layout.value.let { update(it.copy(dock = it.dock - component)) } }

    init {
        if (prefs.contains("accent")) Q.red = androidx.compose.ui.graphics.Color(prefs.getLong("accent", 0xFFE5262B))
        Media.start(app); Toggles.start(app); Battery.start(app); MatchData.start(app)
        HostedWidgets.init(app)
        HostedWidgets.deleteUnused(_layout.value.items.filter { it.kind == Kind.WIDGET }.map { AppWidget.id(it.target) }.toSet())
        viewModelScope.launch {
            while (true) {
                Weather.refresh(app)
                LockInfo.publish(app, Weather.state.value, MatchData.state.value.first)
                Calendar.refresh(app)
                delay(5 * 60_000L)
            }
        }
        // drop apps that were uninstalled while we were not running, and keep doing it
        viewModelScope.launch {
            // only real uninstalls remove items; apps that are briefly unavailable keep their place
            apps.removed.collect { pkg ->
                val l = _layout.value
                val installed = l.items.flatMap { when (it.kind) { Kind.APP -> listOf(it.target); Kind.FOLDER -> Folder.apps(it.target); else -> emptyList() } }
                    .plus(l.dock).filterNot { it.substringBefore('/') == pkg }.toSet()
                // widgets of the removed app go too
                val gone = l.items.filter { it.kind == Kind.WIDGET && AppWidget.provider(it.target).substringBefore('/') == pkg }
                gone.forEach { HostedWidgets.delete(AppWidget.id(it.target)) }
                val cleaned = Grid.removeMissingApps(l.copy(items = l.items - gone.toSet()), installed)
                if (cleaned != l) update(cleaned)
            }
        }
    }

    override fun onCleared() { apps.close() }

    fun update(l: Layout) {
        _layout.value = l
        store.save(l)
    }

    companion object {
        /** the pack chosen in Nothing's icon settings, so both launchers match */
        fun systemPack(app: Application): String? =
            android.provider.Settings.System.getString(app.contentResolver, "nothing_icon_pack")
                ?.let { if (it.startsWith("THEMED_ICONS")) IconPack.NOTHING_MONO else it }
                ?.takeIf { it.startsWith("app.quiet.icons") || it == IconPack.NOTHING_MONO }
                ?: "app.quiet.icons.halftone"

        /** first-run home: neutral widgets, the given apps on the bottom row (max 5), the given dock */
        fun defaultLayout(rows: Int, dock: List<String>, apps: List<String>): Layout {
            val items = listOf(
                Item("date", Kind.DATE, 0, 0, 0, 2, 2), Item("clock", Kind.CLOCK, 0, 2, 0, 2, 2),
                Item("torch", Kind.TORCH, 0, 4, 0, 1, 1), Item("dnd", Kind.DND, 0, 4, 1, 1, 1),
                Item("music", Kind.MUSIC, 0, 0, 2, 5, 1),
                Item("weather", Kind.WEATHER, 0, 0, 3, 2, 1), Item("battery", Kind.BATTERY, 0, 2, 3, 3, 1),
            ) + apps.take(5).mapIndexed { i, c -> Item("app$i", Kind.APP, 0, i, rows - 1, 1, 1, c) }
            return Layout(5, rows, 2, items, dock.take(5))
        }

        /** this phone's own phone / messages / contacts / camera / browser apps (launcher components) */
        fun defaultDock(c: android.content.Context): List<String> {
            fun role(i: android.content.Intent) = runCatching { c.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName }.getOrNull()
            fun cat(category: String) = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(category)
            return listOf(
                role(android.content.Intent(android.content.Intent.ACTION_DIAL)),
                role(cat(android.content.Intent.CATEGORY_APP_MESSAGING)),
                role(cat(android.content.Intent.CATEGORY_APP_CONTACTS)),
                role(android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
                role(cat(android.content.Intent.CATEGORY_APP_BROWSER)),
            ).mapNotNull { launcher(c, it) }.distinct()
        }

        /** a few common apps, if installed */
        fun defaultApps(c: android.content.Context): List<String> = listOf(
            "com.whatsapp", "com.instagram.android", "com.google.android.youtube", "com.spotify.music",
            "com.google.android.apps.photos", "com.google.android.gm", "com.google.android.apps.maps",
        ).mapNotNull { launcher(c, it) }

        private fun launcher(c: android.content.Context, pkg: String?): String? =
            pkg?.takeIf { it != "android" }?.let { runCatching { c.packageManager.getLaunchIntentForPackage(it)?.component?.flattenToString() }.getOrNull() }
    }
}
