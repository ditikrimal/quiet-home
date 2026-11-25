package app.quiet.home.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Where an icon is shown; each place can use its own pack and size. */
enum class Area { HOME, DOCK, DRAWER }

/**
 * Everything the user can tune about how icons and the drawer look.
 * Pack ids: a package name, [APP_ICONS] for the apps' own icons, or [SAME] for "same as overall".
 */
data class Look(
    val pack: String = "app.quiet.icons.halftone",
    val packHome: String = SAME,
    val packDock: String = SAME,
    val packDrawer: String = SAME,
    val sizeAll: Float = 1f,
    val sizeHome: Float = 1f,
    val sizeDock: Float = 1f,
    val sizeDrawer: Float = 1f,
    val dockCount: Int = 5,
    val drawerCols: Int = 5,
    val drawerOpacity: Float = 0.94f,
    val dots: Boolean = true,
    /** Google Discover to the left of the first page */
    val feed: Boolean = true,
    /** drawer spacing: 0 compact, 1 normal, 2 roomy */
    val drawerSpacing: Int = 1,
    /** plate drawn behind every icon: none, circle, squircle, square */
    val iconBg: String = "none",
    /** plate look: "solid" graphite or "glass" frosted wallpaper */
    val plateStyle: String = "solid",
    /** plate opacity (solid) or frost strength (glass), 0.1..1 */
    val plateOpacity: Float = 1f,
    /** widget background: "solid" | "glass" | "tint", and its opacity / frost / darkness */
    val widgetStyle: String = "solid",
    val widgetOpacity: Float = 1f,
    /** folder background (home folder tile and the open folder card): style + opacity */
    val folderStyle: String = "solid",
    val folderOpacity: Float = 1f,
    /** per place: plate shape / style ([SAME] = as all icons) and opacity (< 0 = as all icons) */
    val bgHome: String = SAME, val bgDock: String = SAME, val bgDrawer: String = SAME,
    val styleHome: String = SAME, val styleDock: String = SAME, val styleDrawer: String = SAME,
    val opacityHome: Float = -1f, val opacityDock: Float = -1f, val opacityDrawer: Float = -1f,
    /** component -> pack id chosen for that one app */
    val custom: Map<String, String> = emptyMap(),
) {
    fun packFor(area: Area): String = when (area) {
        Area.HOME -> packHome
        Area.DOCK -> packDock
        Area.DRAWER -> packDrawer
    }.let { if (it == SAME) pack else it }

    /** pack actually used for [component] shown in [area]: a per-app choice wins */
    fun packFor(area: Area, component: String): String = custom[component] ?: packFor(area)

    fun bg(area: Area): String = when (area) { Area.HOME -> bgHome; Area.DOCK -> bgDock; Area.DRAWER -> bgDrawer }.let { if (it == SAME) iconBg else it }
    fun style(area: Area): String = when (area) { Area.HOME -> styleHome; Area.DOCK -> styleDock; Area.DRAWER -> styleDrawer }.let { if (it == SAME) plateStyle else it }
    fun opacity(area: Area): Float = when (area) { Area.HOME -> opacityHome; Area.DOCK -> opacityDock; Area.DRAWER -> opacityDrawer }.let { if (it < 0f) plateOpacity else it }

    fun size(area: Area): Float = sizeAll * when (area) {
        Area.HOME -> sizeHome
        Area.DOCK -> sizeDock
        Area.DRAWER -> sizeDrawer
    }

    companion object {
        const val SAME = "same"
        const val APP_ICONS = "app"
    }
}

/** Persists [Look] in shared preferences. */
class LookStore(ctx: Context, systemPack: String) {
    private val p = ctx.getSharedPreferences("look", 0)
    private val _look = MutableStateFlow(read(systemPack))
    val look: StateFlow<Look> = _look

    private fun read(systemPack: String) = Look(
        pack = p.getString("pack", null) ?: systemPack,
        packHome = p.getString("packHome", Look.SAME)!!, packDock = p.getString("packDock", Look.SAME)!!,
        packDrawer = p.getString("packDrawer", Look.SAME)!!,
        sizeAll = p.getFloat("sizeAll", 1f), sizeHome = p.getFloat("sizeHome", 1f), sizeDock = p.getFloat("sizeDock", 1f),
        sizeDrawer = p.getFloat("sizeDrawer", 1f), dockCount = p.getInt("dockCount", 5), drawerCols = p.getInt("drawerCols", 5),
        drawerOpacity = p.getFloat("drawerOpacity", 0.94f), dots = p.getBoolean("dots", true), feed = p.getBoolean("feed", true),
        drawerSpacing = p.getInt("drawerSpacing", 1), iconBg = p.getString("iconBg", "none")!!,
        plateStyle = p.getString("plateStyle", "solid")!!, plateOpacity = p.getFloat("plateOpacity", 1f),
        bgHome = p.getString("bgHome", Look.SAME)!!, bgDock = p.getString("bgDock", Look.SAME)!!, bgDrawer = p.getString("bgDrawer", Look.SAME)!!,
        styleHome = p.getString("styleHome", Look.SAME)!!, styleDock = p.getString("styleDock", Look.SAME)!!, styleDrawer = p.getString("styleDrawer", Look.SAME)!!,
        opacityHome = p.getFloat("opacityHome", -1f), opacityDock = p.getFloat("opacityDock", -1f), opacityDrawer = p.getFloat("opacityDrawer", -1f),
        widgetStyle = p.getString("widgetStyle", "solid")!!, widgetOpacity = p.getFloat("widgetOpacity", 1f),
        folderStyle = p.getString("folderStyle", "solid")!!, folderOpacity = p.getFloat("folderOpacity", 1f),
        custom = p.getStringSet("custom", emptySet())!!.mapNotNull { e -> e.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap(),
    )

    fun update(f: (Look) -> Look) {
        val l = f(_look.value)
        _look.value = l
        p.edit().putString("pack", l.pack).putString("packHome", l.packHome).putString("packDock", l.packDock)
            .putString("packDrawer", l.packDrawer).putFloat("sizeAll", l.sizeAll).putFloat("sizeHome", l.sizeHome)
            .putFloat("sizeDock", l.sizeDock).putFloat("sizeDrawer", l.sizeDrawer).putInt("dockCount", l.dockCount)
            .putInt("drawerCols", l.drawerCols).putFloat("drawerOpacity", l.drawerOpacity).putBoolean("dots", l.dots).putBoolean("feed", l.feed)
            .putInt("drawerSpacing", l.drawerSpacing).putString("iconBg", l.iconBg)
            .putString("plateStyle", l.plateStyle).putFloat("plateOpacity", l.plateOpacity)
            .putString("bgHome", l.bgHome).putString("bgDock", l.bgDock).putString("bgDrawer", l.bgDrawer)
            .putString("styleHome", l.styleHome).putString("styleDock", l.styleDock).putString("styleDrawer", l.styleDrawer)
            .putFloat("opacityHome", l.opacityHome).putFloat("opacityDock", l.opacityDock).putFloat("opacityDrawer", l.opacityDrawer)
            .putString("widgetStyle", l.widgetStyle).putFloat("widgetOpacity", l.widgetOpacity)
            .putString("folderStyle", l.folderStyle).putFloat("folderOpacity", l.folderOpacity)
            .putStringSet("custom", l.custom.map { "${it.key}=${it.value}" }.toSet()).apply()
    }
}

/** Packages that currently have notifications the user can clear (filled by LiveService). */
object NotificationDots {
    private val _pkgs = MutableStateFlow<Set<String>>(emptySet())
    val pkgs: StateFlow<Set<String>> = _pkgs
    fun set(p: Set<String>) { _pkgs.value = p }
}
