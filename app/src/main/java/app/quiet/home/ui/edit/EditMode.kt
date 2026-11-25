package app.quiet.home.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.home.model.Item
import app.quiet.home.model.Kind
import app.quiet.home.ui.Inter
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.Q
import app.quiet.home.ui.widgets.DotIcon
import app.quiet.home.ui.widgets.widgetShape
import kotlinx.coroutines.withTimeoutOrNull

/** Long-press that works over children which handle their own taps (watched on the Initial pass). */
fun Modifier.onLongPressAnywhere(enabled: Boolean, onLong: () -> Unit): Modifier = if (!enabled) this else pointerInput(onLong) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val c = e.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                if (!c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
            }
            @Suppress("UNREACHABLE_CODE") true
        }
        if (ended == null) {
            onLong()
            // swallow the rest of this touch so the child doesn't also get a click
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.forEach { it.consume() }
                if (e.changes.none { it.pressed }) break
            }
        }
    }
}

/** A tap that did not move: swipes on empty space must not count. */
fun Modifier.onCleanTap(onTap: (androidx.compose.ui.geometry.Offset) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var moved = false
        while (true) {
            val e = awaitPointerEvent()
            val c = e.changes.firstOrNull { it.id == down.id } ?: break
            if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop || c.isConsumed) moved = true
            if (!c.pressed) { if (!moved && c.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) onTap(down.position); break }
        }
    }
}

private val X = listOf("#...#", ".#.#.", "..#..", ".#.#.", "#...#")

/**
 * An item in edit mode: outlined, draggable, with a remove dot and (widgets) a resize handle.
 * [onMove] gets the drag delta in cells when the finger lifts; [onResize] the new span.
 */
@Composable
fun EditableItem(
    item: Item, cellPx: Float, dragOffset: IntOffset, resizePreview: Pair<Int, Int>?,
    onDrag: (dx: Float, dy: Float) -> Unit, onDragEnd: () -> Unit, onRemove: () -> Unit,
    onResizeDrag: (dx: Float, dy: Float) -> Unit, onResizeEnd: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = widgetShape(resizePreview?.first ?: item.w, resizePreview?.second ?: item.h)
    // gesture detectors below outlive recompositions; always call the latest callbacks
    val drag by rememberUpdatedState(onDrag)
    val dragEnd by rememberUpdatedState(onDragEnd)
    val resizeDrag by rememberUpdatedState(onResizeDrag)
    val resizeEnd by rememberUpdatedState(onResizeEnd)
    Box(Modifier.fillMaxSize().offset { dragOffset }) {
        Box(Modifier.fillMaxSize().graphicsLayer { val s = if (dragOffset != IntOffset.Zero) 1.04f else 0.97f; scaleX = s; scaleY = s }) { content() }
        // gesture layer above the widget so its own buttons don't fire while editing
        Box(
            Modifier.fillMaxSize().border(1.dp, Q.bone.copy(alpha = 0.45f), shape)
                .pointerInput(item.id) {
                    detectDragGestures(onDragEnd = { dragEnd() }, onDragCancel = { dragEnd() }) { ch, d -> ch.consume(); drag(d.x, d.y) }
                },
        )
        Box(
            Modifier.align(Alignment.TopStart).offset(2.dp, 2.dp).size(26.dp).background(Q.plate2, CircleShape)
                .border(1.dp, Q.bone.copy(alpha = 0.5f), CircleShape)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) { DotIcon(X, 9.dp, Q.bone) }
        if (item.kind !in setOf(Kind.TORCH, Kind.DND, Kind.CONTACT, Kind.TEMP, Kind.RINGER)) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset((-2).dp, (-2).dp).size(30.dp).background(Q.bone, CircleShape)
                    .pointerInput(item.id) {
                        detectDragGestures(onDragEnd = { resizeEnd() }, onDragCancel = { resizeEnd() }) { ch, d -> ch.consume(); resizeDrag(d.x, d.y) }
                    },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(8.dp).background(Q.plate, CircleShape)) }
        }
    }
}

/** Where a dragged item would land: bone when it fits, red when it doesn't. */
@Composable
fun DropGhost(fits: Boolean, w: Int, h: Int) {
    val shape = widgetShape(w, h)
    Box(Modifier.fillMaxSize().background((if (fits) Q.bone else Q.red).copy(alpha = if (fits) 0.12f else 0.18f), shape)
        .border(1.dp, (if (fits) Q.bone else Q.red).copy(alpha = 0.6f), shape))
}

@Composable
private fun BarButton(label: String, modifier: Modifier = Modifier, primary: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).background(if (danger) Q.red else if (primary) Q.bone else Q.plate, RoundedCornerShape(50))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (primary) Q.plate else Q.bone, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 0.8.sp) }
}

/** Replaces the dock while editing. */
@Composable
fun EditBar(
    height: Dp, onWidgets: () -> Unit, onAddPage: () -> Unit, onSettings: () -> Unit, onDone: () -> Unit,
    /** null when there is only one page; [pageHasItems] asks for a second tap first */
    onRemovePage: (() -> Unit)? = null, pageHasItems: Boolean = false, currentPage: Int = 0,
) {
    var confirm by remember(currentPage, pageHasItems) { mutableStateOf(false) }
    LaunchedEffect(confirm) { if (confirm) { kotlinx.coroutines.delay(3000); confirm = false } }
    Row(Modifier.fillMaxWidth().height(height).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        BarButton("WIDGETS", Modifier.weight(1.15f), onClick = onWidgets)
        BarButton("+ PAGE", Modifier.weight(1f), onClick = onAddPage)
        if (onRemovePage != null) BarButton(if (confirm) "SURE?" else "− PAGE", Modifier.weight(1f), danger = confirm) {
            if (pageHasItems && !confirm) confirm = true else { confirm = false; onRemovePage() }
        }
        BarButton("SETTINGS", Modifier.weight(1f), onClick = onSettings)
        BarButton("DONE", Modifier.weight(1f), primary = true, onClick = onDone)
    }
}

/** Every built-in widget with a live preview; tap to add it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(
    cell: Dp, preview: @Composable (Item) -> Unit, onPick: (Kind) -> Unit, onDismiss: () -> Unit,
    /** widgets from other apps, with the span each would get */
    providers: List<android.appwidget.AppWidgetProviderInfo> = emptyList(),
    spanOf: (android.appwidget.AppWidgetProviderInfo) -> Pair<Int, Int> = { 2 to 2 },
    onPickProvider: (android.appwidget.AppWidgetProviderInfo) -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color0D, contentColor = Q.bone, dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(36.dp, 4.dp).background(Q.ash.copy(alpha = 0.5f), RoundedCornerShape(2.dp)))
        }) {
        Text("WIDGETS", color = Q.ash, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            items(Kind.entries.filter { it != Kind.APP && it != Kind.WIDGET && it != Kind.FOLDER }) { k ->
                Row(Modifier.fillMaxWidth().clickable { onPick(k) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val scale = 0.62f
                    Box(Modifier.width(cell * 5 * scale).height(cell * k.defH * scale), contentAlignment = Alignment.CenterStart) {
                        Box(Modifier.width(cell * k.defW * scale).height(cell * k.defH * scale)) {
                            preview(Item("preview-${k.name}", k, 0, 0, 0, k.defW, k.defH))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(k.label, color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                        Text("${k.defW} × ${k.defH}", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp)
                    }
                }
            }
            if (providers.isNotEmpty()) item {
                Text("FROM APPS", color = Q.ash, fontFamily = Lettera, fontSize = 11.sp, letterSpacing = 1.sp,
                    modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp))
            }
            items(providers, key = { it.provider.flattenToString() + it.profile.hashCode() }) { info ->
                ProviderRow(info, cell, spanOf(info)) { onPickProvider(info) }
            }
        }
    }
}

/** One widget from another app: its preview image (or app icon), name, app and size. */
@Composable
private fun ProviderRow(info: android.appwidget.AppWidgetProviderInfo, cell: Dp, span: Pair<Int, Int>, onClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val density = ctx.resources.displayMetrics.densityDpi
    val preview by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, info) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val d = info.loadPreviewImage(ctx, density) ?: info.loadIcon(ctx, density)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 256; val h = d.intrinsicHeight.takeIf { it > 0 } ?: 256
                val s = minOf(1f, 480f / maxOf(w, h))
                d.toBitmap((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(cell * 5 * 0.62f).height(cell * 1.4f), contentAlignment = Alignment.CenterStart) {
            preview?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), alignment = Alignment.CenterStart,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(info.loadLabel(ctx.packageManager), color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 2)
            Text(app.quiet.home.data.HostedWidgets.appLabel(info.provider.packageName), color = Q.ash, fontFamily = Inter, fontSize = 12.sp, maxLines = 1)
            Text("${span.first} × ${span.second}", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp)
        }
    }
}

private val Color0D = androidx.compose.ui.graphics.Color(0xFF0F0F0F)
