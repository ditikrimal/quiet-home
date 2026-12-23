package app.quiet.home.ui

import android.app.WallpaperManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.HomeViewModel
import app.quiet.home.data.IconPack
import app.quiet.home.data.Area
import app.quiet.home.data.Look
import app.quiet.home.model.Grid
import app.quiet.home.model.Item
import app.quiet.home.model.Kind
import app.quiet.home.model.Layout
import app.quiet.home.ui.edit.AddSheet
import app.quiet.home.ui.edit.DropGhost
import app.quiet.home.ui.edit.EditBar
import app.quiet.home.ui.edit.EditableItem
import app.quiet.home.ui.edit.onLongPressAnywhere
import app.quiet.home.ui.edit.onCleanTap
import app.quiet.home.ui.widgets.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Transient state of one drag or resize in edit mode. */
private class EditGesture {
    var id by mutableStateOf<String?>(null)
    var dx by mutableStateOf(0f)
    var dy by mutableStateOf(0f)
    var resizing by mutableStateOf(false)
    fun clear() { id = null; dx = 0f; dy = 0f; resizing = false }
}

@Composable
fun HomeScreen(vm: HomeViewModel, onOpenSettings: () -> Unit = {}) {
    val layout by vm.layout.collectAsStateWithLifecycle()
    val look by vm.look.collectAsStateWithLifecycle()
    val dots by app.quiet.home.data.NotificationDots.pkgs.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val pager = rememberPagerState { layout.pages }
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val g = remember { EditGesture() }
    var adding by remember { mutableStateOf(false) }

    // let the wallpaper scroll with the pages
    LaunchedEffect(pager, layout.pages) {
        snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction }.collect { pos ->
            val wm = WallpaperManager.getInstance(ctx)
            val n = layout.pages
            wm.setWallpaperOffsetSteps(if (n > 1) 1f / (n - 1) else 0f, 0f)
            val x = if (n > 1) pos / (n - 1) else 0.5f
            app.quiet.home.data.Backdrop.offsetX.value = x
            view.windowToken?.let { wm.setWallpaperOffsets(it, x, 0.5f) }
        }
    }
    LaunchedEffect(vm) { vm.homePressed.collect { vm.openFolder.value = null; vm.editing.value = false; vm.drawerOpen.value = false; vm.settingsOpen.value = false; pager.animateScrollToPage(0) } }
    val drawerOpen by vm.drawerOpen.collectAsStateWithLifecycle()
    val homeEnter by Motion.homeEnter.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.scrollRequests.collect { pager.animateScrollToPage(it) } }

    // swiping right on the first page pulls in Google Discover
    val feedProgress by (app.quiet.home.data.Feed.current?.progress ?: kotlinx.coroutines.flow.MutableStateFlow(0f)).collectAsStateWithLifecycle()
    val feedPull = remember(pager) { FeedPull(pager) }
    feedPull.enabled = look.feed
    val homeAlpha by androidx.compose.animation.core.animateFloatAsState(
        if (vm.drawerOpen.collectAsStateWithLifecycle().value || vm.settingsOpen.collectAsStateWithLifecycle().value) 0f else 1f, label = "home")
    Box(Modifier.fillMaxSize()) {
    BoxWithConstraints(
        Modifier.fillMaxSize().homeDepth().burnDrift().graphicsLayer { alpha = homeAlpha * (1f - feedProgress); translationX = feedProgress * size.width * 0.25f }.statusBarsPadding().navigationBarsPadding().pointerInput(editing) {
            if (editing) return@pointerInput
            var acc = 0f
            detectVerticalDragGestures(onDragStart = { acc = 0f }, onDragEnd = {
                if (acc < -120f) vm.drawerOpen.value = true
                else if (acc > 120f) app.quiet.home.data.SystemActions.expandNotifications(ctx)
            }) { _, dy -> acc += dy }
        },
    ) {
        val cell = (maxWidth - 24.dp) / layout.cols
        val fullW = maxWidth
        val cellPx = with(LocalDensity.current) { cell.toPx() }
        val edgePx = with(LocalDensity.current) { 28.dp.toPx() }
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(12.dp))
            feedPull.width = widthPx
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().nestedScroll(feedPull), verticalAlignment = Alignment.Top, userScrollEnabled = g.id == null) { page ->
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp)
                        .graphicsLayer {
                            // neighbouring pages shrink and dim as they slide
                            val off = kotlin.math.abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                            val s = 1f - 0.08f * off
                            scaleX = s; scaleY = s; alpha = 1f - 0.45f * off
                        }
                        .pointerInput(Unit) { detectTapGestures(onLongPress = { vm.editing.value = true }, onDoubleTap = { if (!vm.editing.value) app.quiet.home.data.SystemActions.lock(ctx) }) }
                        .onCleanTap { pos ->
                            // only a tap on an empty cell leaves edit mode
                            val cx = (pos.x / cellPx).toInt(); val cy = (pos.y / cellPx).toInt()
                            val onItem = vm.layout.value.items.any { it.page == page && cx in it.x until it.x + it.w && cy in it.y until it.y + it.h }
                            if (vm.editing.value && !onItem) vm.editing.value = false
                        },
                ) {
                    val pageItems = layout.items.filter { it.page == page }
                    val ghost = ghostFor(layout, g, cellPx)
                    val shown = if (ghost != null && ghost.page == page) pageItems + ghost else pageItems
                    CellGrid(layout.cols, layout.rows, cell, cell, shown, raised = g.id) { item ->
                        when {
                            item.id == GHOST -> DropGhost(Grid.fits(layout, ghost!!.copy(id = g.id!!)) || mergeTarget(layout, g.id!!, ghost) != null, item.w, item.h)
                            editing -> EditableItem(
                                item, cellPx,
                                dragOffset = if (g.id == item.id && !g.resizing) IntOffset(g.dx.roundToInt(), g.dy.roundToInt()) else IntOffset.Zero,
                                resizePreview = null,
                                onDrag = { dx, dy ->
                                    g.id = item.id; g.resizing = false; g.dx += dx; g.dy += dy
                                    edgeFlip(item.id, g, cellPx, edgePx, widthPx, vm)
                                },
                                onDragEnd = { commitMove(vm, item.id, g, cellPx); g.clear() },
                                onRemove = { vm.removeItem(item.id) },
                                onResizeDrag = { dx, dy -> g.id = item.id; g.resizing = true; g.dx += dx; g.dy += dy },
                                onResizeEnd = { commitResize(vm, item.id, g, cellPx); g.clear() },
                            ) { HomeItem(vm, item, look, dots, cell, editing = true) }
                            else -> Box(Modifier.staggerIn(homeEnter, item.y + item.x / 2)) { HomeItem(vm, item, look, dots, cell, editing = false) }
                        }
                    }
                }
            }
            PageDots(layout.pages, pager.currentPage)
            if (editing) {
                EditBar(cell + 8.dp,
                    onWidgets = { adding = true },
                    onAddPage = {
                        vm.update(layout.copy(pages = layout.pages + 1))
                        scope.launch { delay(50); pager.animateScrollToPage(layout.pages) }
                    },
                    onSettings = { vm.settingsOpen.value = true },
                    onDone = { vm.editing.value = false },
                    onRemovePage = if (layout.pages > 1) ({
                        val p = pager.currentPage
                        vm.removePage(p)
                        scope.launch { pager.scrollToPage((p - 1).coerceAtLeast(0)) }
                    }) else null,
                    pageHasItems = layout.items.any { it.page == pager.currentPage },
                    currentPage = pager.currentPage)
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(cell + 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // the dock always has dockCount slots; its icons scale with the slot width and the dock size setting
                    val slot = minOf(cell, (fullW - 24.dp) / look.dockCount)
                    val shown = layout.dock.take(look.dockCount)
                    shown.forEachIndexed { i, c -> Box(Modifier.weight(1f).fillMaxHeight().staggerIn(homeEnter, 0)) { DockIcon(vm, c, look, dots, slot) } }
                    repeat(look.dockCount - shown.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (adding) {
            val providers = remember { app.quiet.home.data.HostedWidgets.providers() }
            AddSheet(cell, preview = { WidgetHost(it) }, onDismiss = { adding = false }, onPick = { k ->
                adding = false
                vm.addWidget(k, pager.currentPage)
            }, providers = providers,
                spanOf = { app.quiet.home.data.HostedWidgets.defaultSpan(it, vm.cellDp, layout.cols, layout.rows) },
                onPickProvider = { adding = false; vm.addAppWidget(it, pager.currentPage) })
        }
        val openFolder by vm.openFolder.collectAsStateWithLifecycle()
        androidx.compose.animation.AnimatedVisibility(openFolder != null,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)) +
                androidx.compose.animation.scaleIn(Motion.soft(), initialScale = 0.35f, transformOrigin = Motion.folderOrigin.value),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) +
                androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(180), targetScale = 0.35f, transformOrigin = Motion.folderOrigin.value)) {
            // keep showing the last folder while it fades out
            val last = remember { mutableStateOf("") }
            openFolder?.let { last.value = it }
            FolderOverlay(vm, last.value, cell)
        }
    }
    androidx.compose.animation.AnimatedVisibility(drawerOpen,
        enter = androidx.compose.animation.slideInVertically(Motion.soft()) { it / 4 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
        exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(220)) { it / 4 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))) {
        Drawer(vm) { vm.drawerOpen.value = false }
    }
    val settingsOpen by vm.settingsOpen.collectAsStateWithLifecycle()
    androidx.compose.animation.AnimatedVisibility(settingsOpen,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(Motion.soft(), initialScale = 0.94f),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.96f)) {
        SettingsScreen(vm) { vm.settingsOpen.value = false }
    }
    }
}

private const val GHOST = "\u0000ghost"

/** While dragging/resizing, the cells the item would occupy if released now. */
private fun ghostFor(l: Layout, g: EditGesture, cellPx: Float): Item? {
    val id = g.id ?: return null
    val it = l.items.find { it.id == id } ?: return null
    return if (g.resizing) {
        val (w, h) = Grid.span(it, (g.dx / cellPx).roundToInt(), (g.dy / cellPx).roundToInt(), l.cols, l.rows)
        it.copy(id = GHOST, w = w, h = h)
    } else {
        it.copy(id = GHOST, x = it.x + (g.dx / cellPx).roundToInt(), y = it.y + (g.dy / cellPx).roundToInt())
    }
}

// Edit callbacks live inside long-running gesture detectors, so they always read the CURRENT layout
// from the view model instead of a copy captured when edit mode began.
private fun commitMove(vm: HomeViewModel, id: String, g: EditGesture, cellPx: Float) {
    val l = vm.layout.value
    val item = l.items.find { it.id == id } ?: return
    val nx = item.x + (g.dx / cellPx).roundToInt()
    val ny = item.y + (g.dy / cellPx).roundToInt()
    // app dropped on an app or folder: group them
    mergeTarget(l, id, item.copy(x = nx, y = ny))?.let { t -> Grid.merge(l, id, t.id)?.let(vm::update); return }
    Grid.move(l, item.id, nx, ny, item.page)?.let(vm::update)   // null: doesn't fit, item snaps back
}

private fun commitResize(vm: HomeViewModel, id: String, g: EditGesture, cellPx: Float) {
    val l = vm.layout.value
    val item = l.items.find { it.id == id } ?: return
    val (w, h) = Grid.span(item, (g.dx / cellPx).roundToInt(), (g.dy / cellPx).roundToInt(), l.cols, l.rows)
    Grid.resize(l, item.id, w, h)?.let(vm::update)
}

/** The app or folder a dragged app would join if dropped at [at] (apps only). */
private fun mergeTarget(l: Layout, id: String, at: Item): Item? {
    val dragged = l.items.find { it.id == id }?.takeIf { it.kind == Kind.APP } ?: return null
    return Grid.itemAt(l, at.page, at.x, at.y, ignoreId = dragged.id)?.takeIf { it.kind == Kind.APP || it.kind == Kind.FOLDER }
}

/** Holding a dragged item at the screen edge moves it to the neighbouring page. */
private var edgeSince = 0L
private fun edgeFlip(id: String, g: EditGesture, cellPx: Float, edgePx: Float, widthPx: Float, vm: HomeViewModel) {
    val l = vm.layout.value
    val item = l.items.find { it.id == id } ?: return
    val fingerX = item.x * cellPx + cellPx * item.w / 2 + g.dx
    val dir = when { fingerX < edgePx -> -1; fingerX > widthPx - edgePx -> 1; else -> 0 }
    if (dir == 0) { edgeSince = 0L; return }
    val now = System.currentTimeMillis()
    if (edgeSince == 0L) { edgeSince = now; return }
    if (now - edgeSince < 600) return
    edgeSince = 0L
    val target = item.page + dir
    if (target !in 0 until l.pages) return
    val spot = Grid.firstFree(l, item.w, item.h, target) ?: return
    vm.update(Grid.move(l, item.id, spot.first, spot.second, target) ?: return)
    g.clear()
    vm.scrollRequests.tryEmit(target)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeItem(vm: HomeViewModel, item: Item, look: Look, dots: Set<String>, cell: Dp, editing: Boolean) {
    if (item.kind == Kind.FOLDER) {
        val root = androidx.compose.ui.platform.LocalView.current
        Box(
            Modifier.fillMaxSize().launchable(enabled = !editing,
                track = app.quiet.home.model.Folder.apps(item.target).map { it.substringBefore('/') }, priority = 1,
                iconSize = cell * (item.w - 0.38f) * look.size(Area.HOME),
                onLongClick = { vm.editing.value = true }) { r ->
                // the open folder grows out of this tile
                Motion.folderOrigin.value = androidx.compose.ui.graphics.TransformOrigin(
                    r.exactCenterX() / root.width.coerceAtLeast(1), r.exactCenterY() / root.height.coerceAtLeast(1))
                vm.openFolder.value = item.id
            },
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                // as big as a round widget in the same cell
                val full = minOf(maxWidth, maxHeight)
                FolderIcon(vm, item.target, look, if (item.w == 1) full * look.size(Area.HOME).coerceAtMost(1f) else cell * (item.w - 0.38f) * look.size(Area.HOME), dots, span = item.w,
                    onOpen = { vm.openFolder.value = item.id })
            }
        }
    } else if (item.kind == Kind.APP) {
        val view = androidx.compose.ui.platform.LocalView.current
        Box(
            Modifier.fillMaxSize().launchable(enabled = !editing, track = listOf(item.target.substringBefore('/')),
                iconSize = cell * (item.w - 0.38f) * look.size(Area.HOME),
                onLongClick = { vm.editing.value = true }) { r -> vm.apps.launch(item.target, r, view) },
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                // with a plate, the plate is as big as a round widget in the same cell (torch, DND); no plate: icon size setting
                val size = if (look.bg(Area.HOME) != "none") minOf(maxWidth, maxHeight) * look.size(Area.HOME).coerceAtMost(1f)
                    else cell * (item.w - 0.38f) * look.size(Area.HOME)
                AppIcon(vm.pack(look.packFor(Area.HOME, item.target)), item.target, size,
                    dot = look.dots && item.target.substringBefore('/') in dots, plate = look.bg(Area.HOME), plateStyle = look.style(Area.HOME), plateOpacity = look.opacity(Area.HOME))
            }
        }
    } else {
        Box(Modifier.fillMaxSize().onLongPressAnywhere(!editing) { vm.editing.value = true }) {
            androidx.compose.runtime.CompositionLocalProvider(LocalWidgetPlate provides (look.widgetStyle to look.widgetOpacity)) { WidgetHost(item) }
        }
    }
}

@Composable
fun WidgetHost(item: Item) {
    when (item.kind) {
        Kind.DATE -> DateWidget(item.w, item.h)
        Kind.CLOCK -> ClockWidget()
        Kind.MUSIC -> MusicWidget(item.w, item.h)
        Kind.WEATHER -> WeatherWidget(item.w, item.h)
        Kind.BATTERY -> BatteryWidget(item.w, item.h)
        Kind.TORCH -> ToggleWidget(torch = true)
        Kind.DND -> ToggleWidget(torch = false)
        Kind.EVENT -> EventWidget(item.w, item.h)
        Kind.CONTACT -> ContactWidget(item.target)
        Kind.MATCH -> app.quiet.home.ui.widgets.MatchWidget(item.w, item.h)
        Kind.PHOTO -> app.quiet.home.ui.widgets.PhotoWidget(item.w, item.h)
        Kind.DUAL -> app.quiet.home.ui.widgets.DualWidget(item.w, item.h)
        Kind.TEMP -> app.quiet.home.ui.widgets.TempWidget()
        Kind.ALARM -> app.quiet.home.ui.widgets.AlarmWidget(item.w, item.h)
        Kind.RINGER -> app.quiet.home.ui.widgets.RingerWidget()
        Kind.WIDGET -> HostedWidget(item.target)
        Kind.APP, Kind.FOLDER -> Unit
    }
}

@Composable
private fun PageDots(pages: Int, current: Int) {
    if (pages < 2) {
        Spacer(Modifier.height(16.dp))
        return
    }
    Row(Modifier.fillMaxWidth().height(16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(pages) { i ->
            Box(Modifier.padding(horizontal = 3.dp).size(5.dp).background(if (i == current) Q.bone else Q.ash.copy(alpha = 0.4f), CircleShape))
        }
    }
}

/** Dock icon: tap opens, long-press offers remove / change icon / app info. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockIcon(vm: HomeViewModel, c: String, look: Look, dots: Set<String>, slot: Dp) {
    var menu by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    Box(Modifier.fillMaxSize().launchable(track = listOf(c.substringBefore('/')), iconSize = slot * 0.62f * look.size(Area.DOCK), onLongClick = { menu = true }) { r -> vm.apps.launch(c, r, view) }) {
        AppIcon(vm.pack(look.packFor(Area.DOCK, c)), c, slot * 0.62f * look.size(Area.DOCK), dot = look.dots && c.substringBefore('/') in dots, plate = look.bg(Area.DOCK), plateStyle = look.style(Area.DOCK), plateOpacity = look.opacity(Area.DOCK))
    }
    if (menu) AppSheet(vm, c, listOf(
        SheetAction("Change icon", MenuIcons.brush) { changing = true },
        SheetAction("App info", MenuIcons.info) { vm.apps.appInfo(c) },
        SheetAction("Remove from dock", MenuIcons.undock, danger = true) { vm.removeFromDock(c) },
    )) { menu = false }
    if (changing) ChangeIconSheet(vm, c) { changing = false }
}

/**
 * Turns the leftover rightward drag on the first page into Discover scrolling: the overlay follows the
 * finger, then opens or springs back when the finger lifts (fast flick or past a third opens it).
 */
private class FeedPull(private val pager: androidx.compose.foundation.pager.PagerState) : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
    var width = 1f
    var enabled = true
    private var acc = 0f
    private val feed get() = app.quiet.home.data.Feed.current?.takeIf { enabled && it.available.value }

    override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
        val f = feed ?: return androidx.compose.ui.geometry.Offset.Zero
        if (acc > 0f && available.x < 0f) {
            val use = maxOf(available.x, -acc)
            acc += use
            f.scroll(acc / width)
            return androidx.compose.ui.geometry.Offset(use, 0f)
        }
        return androidx.compose.ui.geometry.Offset.Zero
    }

    override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
        val f = feed ?: return androidx.compose.ui.geometry.Offset.Zero
        if (source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) return androidx.compose.ui.geometry.Offset.Zero
        if (available.x > 0f && pager.currentPage == 0 && pager.currentPageOffsetFraction == 0f) {
            if (acc == 0f) f.startScroll()
            acc += available.x
            f.scroll(acc / width)
            return androidx.compose.ui.geometry.Offset(available.x, 0f)
        }
        return androidx.compose.ui.geometry.Offset.Zero
    }

    override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
        val f = feed ?: return androidx.compose.ui.unit.Velocity.Zero
        if (acc <= 0f) return androidx.compose.ui.unit.Velocity.Zero
        val openIt = available.x > 1200f || (acc / width > 0.33f && available.x > -800f)
        f.endScroll()
        if (openIt) f.open() else f.close()
        acc = 0f
        return available
    }
}
