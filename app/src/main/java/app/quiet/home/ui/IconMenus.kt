package app.quiet.home.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.drawable.toBitmap
import app.quiet.home.ui.widgets.DotIcon
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.HomeViewModel
import app.quiet.home.data.Area
import app.quiet.home.data.Look

/** The Quiet icon packs, in the order they're offered. */
val QUIET_PACKS = listOf(
    "app.quiet.icons.halftonemono" to "Halftone mono", "app.quiet.icons.halftone" to "Halftone", "app.quiet.icons.outline" to "Outline",
    "app.quiet.icons" to "Hand-drawn", "app.quiet.icons.original" to "Original dots", "app.quiet.icons.mono" to "Mono dots",
)

/** Installed packs plus the apps' own icons, as (id, name). */
@Composable
fun rememberPackChoices(): List<Pair<String, String>> {
    val ctx = LocalContext.current
    return remember {
        QUIET_PACKS.filter { (p, _) -> runCatching { ctx.packageManager.getPackageInfo(p, 0) }.isSuccess } +
            (app.quiet.home.data.IconPack.NOTHING_MONO to "Nothing monochrome") + (Look.APP_ICONS to "App icons")
    }
}

fun packName(id: String): String = when (id) {
    Look.SAME -> "Same as overall"
    Look.APP_ICONS -> "App icons"
    app.quiet.home.data.IconPack.NOTHING_MONO -> "Nothing monochrome"
    else -> QUIET_PACKS.firstOrNull { it.first == id }?.second ?: id
}

/** Small dark menu used for long-press actions. */
@Composable
fun AppMenu(open: Boolean, onDismiss: () -> Unit, entries: List<Pair<String, () -> Unit>>) {
    DropdownMenu(open, onDismiss, containerColor = Q.plate, shape = RoundedCornerShape(18.dp)) {
        entries.forEach { (label, action) ->
            DropdownMenuItem(
                text = { Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp) },
                onClick = { onDismiss(); action() },
            )
        }
    }
}

/** One row in an app's long-press sheet. */
data class SheetAction(val label: String, val icon: List<String>, val danger: Boolean = false, val run: () -> Unit)

/** 7x7 dot glyphs for the sheet rows */
object MenuIcons {
    val home = listOf("...#...", "..###..", ".#####.", "#######", ".#...#.", ".#.#.#.", ".#.#.#.")
    val dock = listOf(".......", ".......", ".......", "#######", "#.#.#.#", "#######", ".......")
    val undock = listOf("#.....#", ".#...#.", "..#.#..", "...#...", "#######", "#.#.#.#", "#######")
    val brush = listOf("..###..", ".#...#.", "#.#.#.#", "#.....#", "#..#..#", ".#.#.#.", "..#.##.")
    val info = listOf("..###..", ".#.#.#.", "#.....#", "#..#..#", "#..#..#", ".#.#.#.", "..###..")
    val trash = listOf("..###..", "#######", ".#...#.", ".#.#.#.", ".#.#.#.", ".#...#.", "..###..")
    val out = listOf("...#...", "..###..", ".#.#.#.", "...#...", "...#...", ".......", "#######")
    val arrow = listOf("...#...", "....#..", "#######", "....#..", "...#...")
}

/**
 * Long-press sheet for an app: its icon and name, the app's own shortcuts, then large action rows
 * (Uninstall in red). Replaces the small text-only dropdown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(vm: HomeViewModel, component: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    val label = remember(component) { vm.apps.list.value.firstOrNull { it.component == component }?.label ?: component.substringBefore('/') }
    val version = remember(component) { vm.apps.version(component) }
    val shortcuts = remember(component) { vm.apps.shortcuts(component) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); then() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Color(0xFF0F0F0F), contentColor = Q.bone,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(36.dp, 4.dp).background(Q.ash.copy(alpha = 0.4f), RoundedCornerShape(2.dp))) }) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth().padding(4.dp, 8.dp, 4.dp, 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp)) { AppIcon(vm.pack(look.packFor(Area.DRAWER, component)), component, 56.dp) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 19.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Text((version?.let { "Version ${it.take(18)}" } ?: component.substringBefore('/')).uppercase(), color = Q.ash,
                        fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 0.8.sp, maxLines = 1)
                }
            }
            if (shortcuts.isNotEmpty()) {
                SheetGroup {
                    shortcuts.forEachIndexed { i, s ->
                        if (i > 0) RowDivider()
                        SheetRow(s.shortLabel?.toString() ?: s.id, danger = false, onClick = { close { vm.apps.startShortcut(s) } }) {
                            val icon = remember(s.id) { vm.apps.shortcutIcon(s)?.toBitmap(96, 96)?.asImageBitmap() }
                            if (icon != null) Image(BitmapPainter(icon), null, Modifier.size(24.dp))
                            else DotIcon(MenuIcons.arrow, 16.dp, Q.ash)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            SheetGroup {
                actions.forEachIndexed { i, a ->
                    if (i > 0) RowDivider()
                    SheetRow(a.label, a.danger, onClick = { close(a.run) }) { DotIcon(a.icon, 17.dp, if (a.danger) Q.red else Q.bone) }
                }
            }
        }
    }
}

@Composable
private fun SheetGroup(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Q.plate)) { content() }
}

@Composable
private fun RowDivider() {
    Box(Modifier.padding(start = 60.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.05f)))
}

@Composable
private fun SheetRow(label: String, danger: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(58.dp).clickable(onClick = onClick).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(16.dp))
        Text(label, color = if (danger) Q.red else Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** Pick which pack's icon one app uses, everywhere. "Automatic" follows the settings again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeIconSheet(vm: HomeViewModel, component: String, onDismiss: () -> Unit) {
    val look by vm.look.collectAsStateWithLifecycle()
    val choices = rememberPackChoices()
    val current = look.custom[component]
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF0F0F0F), contentColor = Q.bone) {
        Text("CHANGE ICON", color = Q.ash, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
        val options = listOf<String?>(null) + choices.map { it.first }
        LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(options) { id ->
                val selected = id == current
                val shown = id ?: look.packFor(Area.HOME)
                Column(
                    Modifier.clickable {
                        vm.lookStore.update { l -> l.copy(custom = if (id == null) l.custom - component else l.custom + (component to id)) }
                        onDismiss()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(72.dp).border(if (selected) 2.dp else 0.dp, if (selected) Q.bone else Color.Transparent, RoundedCornerShape(22.dp))
                            .background(Q.plate, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) { AppIcon(vm.pack(shown), component, 52.dp) }
                    Spacer(Modifier.height(6.dp))
                    Text(if (id == null) "Automatic" else packName(id), color = if (selected) Q.bone else Q.ash, fontFamily = Inter,
                        fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
