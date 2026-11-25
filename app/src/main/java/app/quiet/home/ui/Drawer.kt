package app.quiet.home.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.HomeViewModel
import app.quiet.home.data.AppEntry
import app.quiet.home.data.Area
import app.quiet.home.data.Look
import app.quiet.home.ui.widgets.DotIcon

private val SEARCH = listOf("..###..", ".#...#.", "#.....#", "#.....#", ".#...#.", "..####.", "......#")

/** All apps: search on top, five columns, long-press for actions. Swipe down at the top or Back closes it. */
@Composable
fun Drawer(vm: HomeViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    // when the drawer opened: its first rows slide in, rows scrolled to later just appear
    val opened = remember { android.os.SystemClock.uptimeMillis() }
    val apps by vm.apps.list.collectAsStateWithLifecycle()
    val look by vm.look.collectAsStateWithLifecycle()
    val dots by app.quiet.home.data.NotificationDots.pkgs.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
            .sortedBy { if (it.label.lowercase().startsWith(q)) 0 else 1 }
    }
    val grid = rememberLazyGridState()
    // pulling down past the top of the list (or flinging down from there) closes the drawer
    val closeOnPull = remember {
        object : NestedScrollConnection {
            // a pull only closes the drawer if the finger started while the list was already at the top;
            // a fling from further down just brings the list back to the top and stops there
            var pulled = 0f
            var dragging = false
            var startedAtTop = false
            fun atTop() = grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !dragging) { dragging = true; startedAtTop = atTop(); pulled = 0f }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && startedAtTop && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 180f) { pulled = 0f; startedAtTop = false; onClose() }
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                val close = startedAtTop && atTop() && available.y > 1800f
                dragging = false; startedAtTop = false; pulled = 0f
                if (close) onClose()
                return Velocity.Zero
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0B0B0B).copy(alpha = look.drawerOpacity)).statusBarsPadding().navigationBarsPadding().imePadding()
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(onDragStart = { acc = 0f }, onDragEnd = {
                    if (acc > 160f && grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0) onClose()
                }) { _, dy -> acc += dy }
            },
    ) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth().height(48.dp).background(Q.plate, RoundedCornerShape(50)).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DotIcon(SEARCH, 16.dp, Q.ash)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("SEARCH APPS", color = Q.ash, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
                BasicTextField(query, { query = it }, singleLine = true, cursorBrush = SolidColor(Q.red),
                    textStyle = TextStyle(color = Q.bone, fontFamily = Inter, fontSize = 15.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { shown.firstOrNull()?.let { vm.apps.launch(it.component); onClose() } }),
                    modifier = Modifier.fillMaxWidth())
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val side = listOf(8.dp, 16.dp, 24.dp)[look.drawerSpacing.coerceIn(0, 2)]
            val rowGap = listOf(6.dp, 18.dp, 30.dp)[look.drawerSpacing.coerceIn(0, 2)]
            val cell = (maxWidth - side * 2) / look.drawerCols
            LazyVerticalGrid(GridCells.Fixed(look.drawerCols), state = grid, modifier = Modifier.nestedScroll(closeOnPull), contentPadding = PaddingValues(side, 6.dp, side, 28.dp),
                verticalArrangement = Arrangement.spacedBy(rowGap)) {
                itemsIndexed(shown, key = { _, it -> it.component + it.user.hashCode() }) { i, app ->
                    Box(Modifier.staggerIn(opened, i / look.drawerCols, since = opened, stepMs = 22L, rise = 40f)) {
                        DrawerApp(vm, app, look, look.dots && app.component.substringBefore('/') in dots, cell) { onClose() }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerApp(vm: HomeViewModel, app: AppEntry, look: Look, dot: Boolean, cell: androidx.compose.ui.unit.Dp, onLaunched: () -> Unit) {
    val ctx = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    var menu by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    val icon = cell * 0.6f * look.size(Area.DRAWER)
    Box {
        Column(
            Modifier.fillMaxWidth().launchable(onLongClick = { menu = true }) { r -> vm.apps.launch(app.component, r, view); onLaunched() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(icon * 1.1f)) { AppIcon(vm.pack(look.packFor(Area.DRAWER, app.component)), app.component, icon, dot = dot, plate = look.bg(Area.DRAWER),
                plateStyle = look.style(Area.DRAWER), plateOpacity = look.opacity(Area.DRAWER), cover = Color(0xFF0B0B0B).copy(alpha = look.drawerOpacity)) }
            Spacer(Modifier.height(4.dp))
            Text(app.label, color = Q.bone, fontFamily = Inter, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
    if (menu) {
        val dockFull = vm.layout.value.dock.size >= look.dockCount || app.component in vm.layout.value.dock
        AppSheet(vm, app.component, buildList {
            add(SheetAction("Add to home", MenuIcons.home) { vm.addApp(app.component); onLaunched() })
            if (!dockFull) add(SheetAction("Add to dock", MenuIcons.dock) { vm.addToDock(app.component); onLaunched() })
            add(SheetAction("Change icon", MenuIcons.brush) { changing = true })
            add(SheetAction("App info", MenuIcons.info) { vm.apps.appInfo(app.component) })
            add(SheetAction("Uninstall", MenuIcons.trash, danger = true) { vm.apps.uninstall(app.component) })
        }) { menu = false }
    }
    if (changing) ChangeIconSheet(vm, app.component) { changing = false }
}
