package app.quiet.home.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.HomeViewModel
import app.quiet.home.data.Area
import app.quiet.home.data.Look
import app.quiet.home.data.SystemActions
import app.quiet.home.data.SystemFont
import app.quiet.home.ui.widgets.DotIcon
import kotlin.math.roundToInt

val ACCENTS = listOf(0xFFE5262B, 0xFFECEAE4, 0xFFF6B21A, 0xFF4CC38A, 0xFF4C8DF6)

private enum class Page(val title: String) { WALLPAPER("Wallpaper"), ICONS("Icons"), ICONS_HOME("Home icons"), ICONS_DOCK("Dock icons"), ICONS_DRAWER("Drawer icons"), HOME("Home screen"), DOCK("Dock"), DRAWER("App drawer"), WIDGETS("Widgets"), FOLDERS("Folders"), DOTS("Notifications"), FONT("System font"), LAUNCHER("Launcher"), QS("Quick settings"), LOCK("Lock screen") }

/** apps used in previews */
private val SAMPLE = listOf(
    "com.whatsapp/com.whatsapp.Main", "com.instagram.android/com.instagram.android.activity.MainTabActivity",
    "app.revanced.android.youtube/app.revanced.android.youtube.revanced_rounded_2", "com.android.chrome/com.google.android.apps.chrome.Main",
    "app.tune.music/app.tune.MainActivity",
)
private val BACK = listOf("...#", "..#.", ".#..", "#...", ".#..", "..#.", "...#")
private val NEXT = listOf("#...", ".#..", "..#.", "...#", "..#.", ".#..", "#...")

/** Settings: a short list of categories; each opens one focused page with a live preview. */
@Composable
fun SettingsScreen(vm: HomeViewModel, onClose: () -> Unit) {
    var page by remember { mutableStateOf<Page?>(null) }
    val up = { page = if (page == Page.ICONS_HOME || page == Page.ICONS_DOCK || page == Page.ICONS_DRAWER) Page.ICONS else null }
    BackHandler(enabled = page != null) { up() }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0B))) {
        AnimatedContent(page, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "settings") { p ->
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
                if (p == null) Overview(vm, onOpen = { page = it }, onClose = onClose)
                else {
                    Header(p.title) { up() }
                    when (p) {
                        Page.WALLPAPER -> WallpaperPage()
                        Page.ICONS -> IconsPage(vm) { page = it }
                        Page.ICONS_HOME -> AreaIconsPage(vm, Area.HOME)
                        Page.ICONS_DOCK -> AreaIconsPage(vm, Area.DOCK)
                        Page.ICONS_DRAWER -> AreaIconsPage(vm, Area.DRAWER)
                        Page.HOME -> HomePage(vm) { page = it }
                        Page.DOCK -> DockPage(vm) { page = it }
                        Page.DRAWER -> DrawerPage(vm) { page = it }
                        Page.WIDGETS -> WidgetsPage(vm)
                        Page.FOLDERS -> FoldersPage(vm)
                        Page.DOTS -> DotsPage(vm)
                        Page.QS -> QsPage()
                        Page.LOCK -> LockPage()
                        Page.FONT -> FontPage()
                        Page.LAUNCHER -> LauncherPage(vm)
                    }
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 12.dp, top = 18.dp, end = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Q.plate).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            DotIcon(BACK, 14.dp, Q.bone)
        }
        Spacer(Modifier.width(14.dp))
        Text(title.uppercase(), color = Q.bone, fontFamily = NdotCaps, fontSize = 26.sp)
    }
}

@Composable
internal fun Section(title: String) =
    Text(title, color = Q.ash, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 24.dp, top = 22.dp, bottom = 10.dp))

@Composable
internal fun Hint(text: String) =
    Text(text, color = Q.ash, fontFamily = Inter, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))

@Composable
internal fun Card(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().background(Q.plate, RoundedCornerShape(24.dp)).padding(vertical = 6.dp), content = content)

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(20.dp).border(1.5.dp, if (selected) Q.bone else Q.ash, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(10.dp).background(Q.bone, CircleShape))
        }
    }
}

@Composable
internal fun NavRow(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = Q.ash, fontFamily = Inter, fontSize = 13.sp)
        Spacer(Modifier.width(10.dp))
        DotIcon(NEXT, 10.dp, Q.ash)
    }
}

/** A labelled percentage slider. */
@Composable
internal fun PercentSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row {
            Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("${(value * 100).roundToInt()}%", color = Q.bone, fontFamily = Ndot, fontSize = 16.sp)
        }
        Slider(value, { onChange((it * 20).roundToInt() / 20f) }, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Q.bone, activeTrackColor = Q.bone, inactiveTrackColor = Q.plate2,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
    }
}

/** Row of numbered pills, e.g. 4 5 6 7. */
@Composable
private fun Steps(label: String, options: List<Int>, value: Int, onPick: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { n ->
                val on = n == value
                Box(Modifier.size(52.dp, 40.dp).clip(RoundedCornerShape(50)).background(if (on) Q.bone else Q.plate2).clickable { onPick(n) },
                    contentAlignment = Alignment.Center) {
                    Text("$n", color = if (on) Q.plate else Q.bone, fontFamily = Ndot, fontSize = 18.sp)
                }
            }
        }
    }
}

/** Row of labelled pills for a small set of named options. */
@Composable
internal fun Options(label: String, options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, name) ->
                val on = id == value
                Box(Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(if (on) Q.bone else Q.plate2).clickable { onPick(id) }
                    .padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(name, color = if (on) Q.plate else Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(detail, color = Q.ash, fontFamily = Inter, fontSize = 12.sp)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedThumbColor = Q.plate, checkedTrackColor = Q.bone,
            uncheckedThumbColor = Q.ash, uncheckedTrackColor = Q.plate2, uncheckedBorderColor = Color.Transparent))
    }
}

@Composable
private fun rememberQsDeck(): androidx.compose.runtime.MutableState<app.quiet.home.data.QsDeck> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember { mutableStateOf(app.quiet.home.data.QsDeckStore.read(ctx)) }
}

@Composable
private fun rememberLockScreen(): androidx.compose.runtime.MutableState<app.quiet.home.data.LockScreen> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember { mutableStateOf(app.quiet.home.data.LockScreenStore.read(ctx)) }
}

private fun timeoutName(s: Int) = when (s) { 0 -> "Always on"; 30 -> "30 s"; 60 -> "1 min"; else -> "${s / 60} min" }

/** Lock screen + always-on display: the home tile clock (QuietRed in SystemUI), AOD timeout, tap gestures. */
@Composable
private fun LockPage() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val state = rememberLockScreen()
    val l = state.value
    fun set(n: app.quiet.home.data.LockScreen) { state.value = n; Thread { app.quiet.home.data.LockScreenStore.write(ctx, n) }.start() }
    Card { Toggle("Quiet lock screen", "Your home date and time tile, battery and weather", l.on) { set(l.copy(on = it)) } }
    Hint(if (l.on) "The always-on display shows the same tile on black, dimmed, and drifts a little every minute so nothing burns in."
        else "Off: Nothing's own lock screen and always-on display, exactly as before.")
    if (l.on) {
        Section("ALWAYS-ON DISPLAY")
        Card {
            Options("Turn screen off after", app.quiet.home.data.LockScreen.TIMEOUTS.map { it.toString() to timeoutName(it) }, l.aodTimeout.toString()) {
                set(l.copy(aodTimeout = it.toInt()))
            }
        }
        Section("GESTURES")
        Card {
            Toggle("Double tap to wake", "On the always-on display and the black screen", l.tapWake) { set(l.copy(tapWake = it)) }
            Toggle("Double tap to sleep", "On an empty part of the lock screen", l.tapSleep) { set(l.copy(tapSleep = it)) }
        }
        Hint("A single tap never wakes the phone, so it can't turn on in a pocket.")
    }
}

/** Quick settings deck: OnePlus-style top block in Nothing's shade, drawn by QuietRed from this config. */
@Composable
private fun QsPage() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val state = rememberQsDeck()
    val d = state.value
    fun set(n: app.quiet.home.data.QsDeck) { state.value = n; Thread { app.quiet.home.data.QsDeckStore.write(ctx, n) }.start() }
    QsPreview(d)
    Card { Toggle("Quiet layout", "Wi-Fi and Bluetooth pills, big sliders and music on top", d.on) { set(d.copy(on = it)) } }
    Hint(if (d.on) "Wi-Fi and Bluetooth leave the tile grid while this is on; switching it off puts your old grid back. The shade restarts once."
        else "Off: Nothing's own quick settings, exactly as before.")
    if (d.on) {
        Section("LAYOUT")
        Card {
            Options("Sliders", listOf("right" to "On the right", "left" to "On the left"), d.sliders) { set(d.copy(sliders = it)) }
            Toggle("Brightness slider", "Tall slider next to the pills", d.bright) { set(d.copy(bright = it)) }
            Toggle("Volume slider", "Media volume", d.vol) { set(d.copy(vol = it)) }
            Options("While music plays", listOf("replace" to "Music card on top", "off" to "Keep pills"), d.media) { set(d.copy(media = it)) }
            Steps("Round tiles on first swipe", listOf(4, 5, 6), d.quick) { set(d.copy(quick = it)) }
        }
    }
    Section("TILE ICONS")
    Card { Options("Style", listOf("dotted" to "Dotted", "plain" to "Plain"), d.icons) { set(d.copy(icons = it)) } }
    Hint("Layout changes show the next time you pull the shade down. Switching the layout or the icon style restarts the shade once.")
}

@Composable
private fun PreviewSlider(fill: Float) {
    Box(Modifier.width(46.dp).height(120.dp).clip(RoundedCornerShape(23.dp)).background(Q.plate2), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxWidth().height(120.dp * fill).background(Q.bone))
    }
}

/** Sketch of the deck in the chosen arrangement (shapes only). */
@Composable
private fun QsPreview(d: app.quiet.home.data.QsDeck) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.Black).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!d.on) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text("NOTHING LAYOUT", color = Q.ash, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 1.sp)
            }
        } else {
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (d.sliders == "left") { if (d.bright) PreviewSlider(0.7f); if (d.vol) PreviewSlider(0.4f) }
                Column(Modifier.weight(1f).height(120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.media == "replace") Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(18.dp)).background(Q.plate2), contentAlignment = Alignment.Center) {
                        Text("MUSIC", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp)
                    } else {
                        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50)).background(Q.bone))
                        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50)).background(Q.plate2))
                    }
                }
                if (d.sliders == "right") { if (d.bright) PreviewSlider(0.7f); if (d.vol) PreviewSlider(0.4f) }
            }
            if (d.media == "replace") Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(50)).background(Q.bone))
                Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(50)).background(Q.plate2))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(d.quick) { Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Q.plate2)) }
            }
        }
    }
}

/** Live preview: sample apps with the given pack and size, on a wallpaper-ish strip. */
@Composable
private fun IconPreview(vm: HomeViewModel, area: Area, count: Int = 5, base: Dp = 58.dp, dotOn: Int = -1) {
    val look by vm.look.collectAsStateWithLifecycle()
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(104.dp)
            .clip(RoundedCornerShape(24.dp)).background(Q.plate2).wallpaperBehind(blurred = false).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        SAMPLE.take(count).forEachIndexed { i, c ->
            Box(Modifier.size(base * 1.3f)) { AppIcon(vm.pack(look.packFor(area, c)), c, base * look.size(area), dot = i == dotOn && look.dots, plate = look.bg(area),
                plateStyle = look.style(area), plateOpacity = look.opacity(area)) }
        }
    }
}

// ---------------------------------------------------------------- pages

@Composable
private fun Overview(vm: HomeViewModel, onOpen: (Page) -> Unit, onClose: () -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    Text("SETTINGS", color = Q.bone, fontFamily = NdotCaps, fontSize = 36.sp, modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 12.dp))
    val pct = { f: Float -> "${(f * 100).roundToInt()}%" }
    Card {
        NavRow("Wallpaper", "Arena, Raute, photos") { onOpen(Page.WALLPAPER) }
        NavRow("Icons", packName(look.pack)) { onOpen(Page.ICONS) }
        NavRow("Home screen", "Layout, icons") { onOpen(Page.HOME) }
        NavRow("Dock", "${look.dockCount} icons") { onOpen(Page.DOCK) }
        NavRow("App drawer", "${look.drawerCols} columns") { onOpen(Page.DRAWER) }
        NavRow("Widgets", styleName(look.widgetStyle)) { onOpen(Page.WIDGETS) }
        NavRow("Folders", styleName(look.folderStyle)) { onOpen(Page.FOLDERS) }
        NavRow("Notifications", if (look.dots) "Dots on" else "Dots off") { onOpen(Page.DOTS) }
        val sysUi = app.quiet.home.data.Caps.systemUi(androidx.compose.ui.platform.LocalContext.current)
        if (sysUi) NavRow("Quick settings", if (rememberQsDeck().value.on) "Quiet layout" else "Nothing layout") { onOpen(Page.QS) }
        if (sysUi) NavRow("Lock screen", rememberLockScreen().value.let { if (!it.on) "Nothing lock screen" else "Quiet · AOD " + timeoutName(it.aodTimeout).lowercase() }) { onOpen(Page.LOCK) }
        if (app.quiet.home.data.Caps.root) NavRow("System font", fontName(rememberSystemFont()?.chosen)) { onOpen(Page.FONT) }
        NavRow("Launcher", "Accent, switch") { onOpen(Page.LAUNCHER) }
    }
    Spacer(Modifier.height(20.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(Q.bone).clickable(onClick = onClose).padding(horizontal = 40.dp, vertical = 14.dp)) {
            Text("DONE", color = Q.plate, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
        }
    }
    Hint("Swipe up for apps · swipe down for notifications · double-tap empty space to lock · long-press to edit")
}

private val PLATES = listOf("none" to "None", "circle" to "Circle", "squircle" to "Squircle", "square" to "Square")
private val STYLES = listOf("solid" to "Solid", "glass" to "Glass", "tint" to "Tint")
private fun styleSlider(style: String) = when (style) { "glass" -> "Frost"; "tint" -> "Darkness"; else -> "Opacity" }
private fun areaName(a: Area) = when (a) { Area.HOME -> "Home screen"; Area.DOCK -> "Dock"; Area.DRAWER -> "App drawer" }

/** one line describing what a place changes, or that it follows All icons */
private fun areaSummary(l: Look, a: Area): String {
    val parts = buildList {
        val pack = when (a) { Area.HOME -> l.packHome; Area.DOCK -> l.packDock; Area.DRAWER -> l.packDrawer }
        if (pack != Look.SAME) add(packName(pack))
        if (when (a) { Area.HOME -> l.bgHome; Area.DOCK -> l.bgDock; Area.DRAWER -> l.bgDrawer } != Look.SAME) add(PLATES.first { it.first == l.bg(a) }.second)
        if (when (a) { Area.HOME -> l.styleHome; Area.DOCK -> l.styleDock; Area.DRAWER -> l.styleDrawer } != Look.SAME) add(styleName(l.style(a)))
        val sz = when (a) { Area.HOME -> l.sizeHome; Area.DOCK -> l.sizeDock; Area.DRAWER -> l.sizeDrawer }
        if (kotlin.math.abs(sz - 1f) > 0.01f) add("${(sz * 100).roundToInt()}%")
    }
    return if (parts.isEmpty()) "Same as all icons" else parts.joinToString(" · ")
}

@Composable
private fun PackDialog(title: String, current: String, withSame: Boolean, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val choices = rememberPackChoices()
    AlertDialog(onDismissRequest = onDismiss, confirmButton = {}, containerColor = Q.plate,
        title = { Text(title, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ((if (withSame) listOf(Look.SAME to "Same as all icons") else emptyList()) + choices).forEach { (id, name) ->
                    Choice(name, current == id) { onPick(id); onDismiss() }
                }
            }
        })
}

@Composable
private fun IconsPage(vm: HomeViewModel, onOpen: (Page) -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    IconPreview(vm, Area.HOME)
    Section("ALL ICONS")
    Card {
        NavRow("Icon pack", packName(look.pack)) { picking = true }
        Options("Plate behind icons", PLATES, look.iconBg) { v -> vm.lookStore.update { it.copy(iconBg = v) } }
        if (look.iconBg != "none") {
            Options("Style", STYLES, look.plateStyle) { v -> vm.lookStore.update { it.copy(plateStyle = v) } }
            PercentSlider(styleSlider(look.plateStyle), look.plateOpacity, 0.1f..1f) { v -> vm.lookStore.update { it.copy(plateOpacity = v) } }
        }
        PercentSlider("Size", look.sizeAll, 0.5f..1.3f) { v -> vm.lookStore.update { it.copy(sizeAll = v) } }
    }
    Hint("Changes every icon at once: home screen, dock and app drawer.")
    Section("EACH PLACE")
    Card {
        NavRow("Home screen", areaSummary(look, Area.HOME)) { onOpen(Page.ICONS_HOME) }
        NavRow("Dock", areaSummary(look, Area.DOCK)) { onOpen(Page.ICONS_DOCK) }
        NavRow("App drawer", areaSummary(look, Area.DRAWER)) { onOpen(Page.ICONS_DRAWER) }
    }
    Hint("Each place follows All icons until you change something there.")
    Section("SINGLE APPS")
    Hint("Long-press an app in the drawer or dock and choose “Change icon” to give just that app a different icon.")
    if (look.custom.isNotEmpty()) Card {
        NavRow("Reset custom icons", "${look.custom.size} apps") { vm.lookStore.update { it.copy(custom = emptyMap()) } }
    }
    if (picking) PackDialog("All icons", look.pack, withSame = false, onPick = { id -> vm.lookStore.update { it.copy(pack = id) } }) { picking = false }
}

/** Every icon option for one place; each starts on "Same as all icons". */
@Composable
private fun AreaIconsPage(vm: HomeViewModel, area: Area) {
    val look by vm.look.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    fun set(f: (Look) -> Look) = vm.lookStore.update(f)
    val pack = when (area) { Area.HOME -> look.packHome; Area.DOCK -> look.packDock; Area.DRAWER -> look.packDrawer }
    val bg = when (area) { Area.HOME -> look.bgHome; Area.DOCK -> look.bgDock; Area.DRAWER -> look.bgDrawer }
    val style = when (area) { Area.HOME -> look.styleHome; Area.DOCK -> look.styleDock; Area.DRAWER -> look.styleDrawer }
    val opacity = when (area) { Area.HOME -> look.opacityHome; Area.DOCK -> look.opacityDock; Area.DRAWER -> look.opacityDrawer }
    val size = when (area) { Area.HOME -> look.sizeHome; Area.DOCK -> look.sizeDock; Area.DRAWER -> look.sizeDrawer }
    IconPreview(vm, area)
    Card {
        NavRow("Icon pack", if (pack == Look.SAME) "Same as all icons" else packName(pack)) { picking = true }
        Options("Plate behind icons", listOf(Look.SAME to "Same") + PLATES, bg) { v ->
            set { when (area) { Area.HOME -> it.copy(bgHome = v); Area.DOCK -> it.copy(bgDock = v); Area.DRAWER -> it.copy(bgDrawer = v) } }
        }
        if (look.bg(area) != "none") {
            Options("Style", listOf(Look.SAME to "Same") + STYLES, style) { v ->
                set { when (area) { Area.HOME -> it.copy(styleHome = v); Area.DOCK -> it.copy(styleDock = v); Area.DRAWER -> it.copy(styleDrawer = v) } }
            }
            PercentSlider(styleSlider(look.style(area)) + if (opacity < 0f) " (same as all)" else "", look.opacity(area), 0.1f..1f) { v ->
                set { when (area) { Area.HOME -> it.copy(opacityHome = v); Area.DOCK -> it.copy(opacityDock = v); Area.DRAWER -> it.copy(opacityDrawer = v) } }
            }
        }
        PercentSlider("Size", size, 0.5f..1.5f) { v ->
            set { when (area) { Area.HOME -> it.copy(sizeHome = v); Area.DOCK -> it.copy(sizeDock = v); Area.DRAWER -> it.copy(sizeDrawer = v) } }
        }
    }
    Hint(when (area) {
        Area.HOME -> "Size works on top of All icons. With a plate, 100% overall makes icons as big as a round widget."
        Area.DOCK -> "Size works on top of All icons."
        Area.DRAWER -> "Size works on top of All icons. Column count and background are under App drawer."
    })
    Card {
        NavRow("Back to all icons", "Undo changes for ${areaName(area).lowercase()}") {
            set {
                when (area) {
                    Area.HOME -> it.copy(packHome = Look.SAME, bgHome = Look.SAME, styleHome = Look.SAME, opacityHome = -1f, sizeHome = 1f)
                    Area.DOCK -> it.copy(packDock = Look.SAME, bgDock = Look.SAME, styleDock = Look.SAME, opacityDock = -1f, sizeDock = 1f)
                    Area.DRAWER -> it.copy(packDrawer = Look.SAME, bgDrawer = Look.SAME, styleDrawer = Look.SAME, opacityDrawer = -1f, sizeDrawer = 1f)
                }
            }
        }
    }
    if (picking) PackDialog("${areaName(area)} icons", pack, withSame = true, onPick = { id ->
        set { when (area) { Area.HOME -> it.copy(packHome = id); Area.DOCK -> it.copy(packDock = id); Area.DRAWER -> it.copy(packDrawer = id) } }
    }) { picking = false }
}

@Composable
private fun HomePage(vm: HomeViewModel, onOpen: (Page) -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    IconPreview(vm, Area.HOME)
    Card { NavRow("Icons", areaSummary(look, Area.HOME)) { onOpen(Page.ICONS_HOME) } }
    Section("GOOGLE")
    Card { Toggle("Google feed", "Swipe right on the first page for Google Discover", look.feed) { v -> vm.lookStore.update { it.copy(feed = v) } } }
    Section("LAYOUT")
    var confirm by remember { mutableStateOf(false) }
    Card {
        NavRow("Apply Bayern mosaic", if (confirm) "Tap again to apply" else "Page 1") {
            if (!confirm) confirm = true
            else {
                val apps = vm.apps.list.value
                vm.update(app.quiet.home.model.Mosaic.apply(vm.layout.value) { pkg -> apps.firstOrNull { it.component.startsWith("$pkg/") }?.component })
                confirm = false
            }
        }
    }
    Hint(if (confirm) "Your current page 1 moves to page 2, nothing is deleted. Tap again to apply."
        else "Date and time, torch, Bayern match card, weather, battery, photos, music, alarm and ringer, with your apps in between.")
}

@Composable
private fun DockPage(vm: HomeViewModel, onOpen: (Page) -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    IconPreview(vm, Area.DOCK, count = minOf(look.dockCount, SAMPLE.size), base = (300 / look.dockCount).dp.coerceAtMost(58.dp))
    Card {
        Steps("Icons in dock", listOf(4, 5, 6, 7), look.dockCount) { n -> vm.lookStore.update { it.copy(dockCount = n) } }
        NavRow("Icons", areaSummary(look, Area.DOCK)) { onOpen(Page.ICONS_DOCK) }
    }
    Hint("To put an app in the dock: open the drawer, long-press it, Add to dock. Long-press a dock icon to remove it.")
}

@Composable
private fun DrawerPage(vm: HomeViewModel, onOpen: (Page) -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    // preview: a strip of the drawer over a striped stand-in for the wallpaper
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(110.dp).clip(RoundedCornerShape(24.dp))
        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF888888), Color(0xFF222222), Color(0xFFDDDDDD), Color(0xFF333333))))) {
        Row(Modifier.fillMaxSize().background(Color(0xFF0B0B0B).copy(alpha = look.drawerOpacity)), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            SAMPLE.take(look.drawerCols.coerceAtMost(5)).forEach { c ->
                Box(Modifier.size(62.dp)) { AppIcon(vm.pack(look.packFor(Area.DRAWER, c)), c, (300 / look.drawerCols).dp * look.size(Area.DRAWER),
                    plate = look.bg(Area.DRAWER), plateStyle = look.style(Area.DRAWER), plateOpacity = look.opacity(Area.DRAWER)) }
            }
        }
    }
    Card {
        Steps("Columns", listOf(4, 5, 6), look.drawerCols) { n -> vm.lookStore.update { it.copy(drawerCols = n) } }
        Options("Spacing", listOf("0" to "Compact", "1" to "Normal", "2" to "Roomy"), look.drawerSpacing.toString()) { v ->
            vm.lookStore.update { it.copy(drawerSpacing = v.toInt()) }
        }
        NavRow("Icons", areaSummary(look, Area.DRAWER)) { onOpen(Page.ICONS_DRAWER) }
        PercentSlider("Background", look.drawerOpacity, 0.4f..1f) { v -> vm.lookStore.update { it.copy(drawerOpacity = v) } }
    }
    Hint("Lower background lets your wallpaper show through; your home widgets are hidden while the drawer is open.")
}

private fun styleName(s: String) = when (s) { "glass" -> "Glass"; "tint" -> "Tint"; else -> "Solid" }

@Composable
private fun WidgetsPage(vm: HomeViewModel) {
    val look by vm.look.collectAsStateWithLifecycle()
    // preview: real date and clock widgets over the wallpaper
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))
            .background(Q.plate2).wallpaperBehind(blurred = false).padding(14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalWidgetPlate provides (look.widgetStyle to look.widgetOpacity)) {
            Box(Modifier.size(140.dp)) { app.quiet.home.ui.widgets.DateWidget(2, 2) }
            Box(Modifier.size(140.dp)) { app.quiet.home.ui.widgets.ClockWidget() }
        }
    }
    Card {
        Options("Style", listOf("solid" to "Solid", "glass" to "Glass", "tint" to "Tint"), look.widgetStyle) { v -> vm.lookStore.update { it.copy(widgetStyle = v) } }
        PercentSlider(when (look.widgetStyle) { "glass" -> "Frost"; "tint" -> "Darkness"; else -> "Opacity" }, look.widgetOpacity, 0.1f..1f) { v ->
            vm.lookStore.update { it.copy(widgetOpacity = v) }
        }
    }
    Hint(when (look.widgetStyle) {
        "glass" -> "Frosted wallpaper behind each widget. Lower frost = clearer glass."
        "tint" -> "Each widget takes the wallpaper colour behind it, darkened."
        else -> "Graphite tiles; lower opacity lets the wallpaper show through."
    } + " Widgets from other apps keep their own look.")
}

@Composable
private fun FoldersPage(vm: HomeViewModel) {
    val look by vm.look.collectAsStateWithLifecycle()
    val sample = app.quiet.home.model.Folder.encode("Preview", SAMPLE)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp))
            .background(Q.plate2).wallpaperBehind(blurred = false).padding(14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(80.dp)) { FolderIcon(vm, sample, look, 62.dp, emptySet()) }
        Box(Modifier.size(150.dp)) { FolderIcon(vm, sample, look, 140.dp, emptySet(), span = 2) }
    }
    Card {
        Options("Style", listOf("solid" to "Solid", "glass" to "Glass", "tint" to "Tint"), look.folderStyle) { v -> vm.lookStore.update { it.copy(folderStyle = v) } }
        PercentSlider(when (look.folderStyle) { "glass" -> "Frost"; "tint" -> "Darkness"; else -> "Opacity" }, look.folderOpacity, 0.1f..1f) { v ->
            vm.lookStore.update { it.copy(folderOpacity = v) }
        }
    }
    Hint("Used for folders on the home screen and the open folder card.")
    Section("BIG FOLDERS AND ICONS")
    Hint("Long-press the home screen, then drag the round handle on an app or folder to make it 2×2, 3×3 or 4×4. " +
        "A big folder shows its apps right on the home screen so they open with one tap.")
}

@Composable
private fun DotsPage(vm: HomeViewModel) {
    val look by vm.look.collectAsStateWithLifecycle()
    IconPreview(vm, Area.HOME, dotOn = 0)
    Card {
        Toggle("Notification dots", "A small dot on apps with unread notifications", look.dots) { v -> vm.lookStore.update { it.copy(dots = v) } }
    }
    Hint("The dot uses your accent colour. It clears when you open or dismiss the app's notifications.")
}

@Composable
private fun LauncherPage(vm: HomeViewModel) {
    val ctx = LocalContext.current
    Section("ACCENT")
    Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ACCENTS.forEach { c ->
            val col = Color(c)
            val on = Q.red == col
            Box(Modifier.size(44.dp).border(if (on) 2.dp else 0.dp, if (on) Q.bone else Color.Transparent, CircleShape).padding(5.dp)
                .clip(CircleShape).background(col).clickable { vm.setAccent(c) })
        }
    }
    Hint("Used for the clock's 12, today's weekday, the play ring and notification dots.")
    Section("SWITCH")
    Card {
        if (app.quiet.home.data.Caps.root) NavRow("Use Nothing launcher", "") { SystemActions.useNothingLauncher(ctx) }
        NavRow("Choose home app", "System") {
            runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
