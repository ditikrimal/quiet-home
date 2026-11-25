package app.quiet.home.ui

import android.graphics.Rect
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as CRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Shared motion state for the home screen. */
object Motion {
    /** bumps each time home comes back into view; home items replay their entrance */
    val homeEnter = MutableStateFlow(0)
    /** true from tapping an app until home is visible again: home sinks back */
    val launching = MutableStateFlow(false)
    /** where the open folder card grows from (fraction of the screen) */
    val folderOrigin = mutableStateOf(TransformOrigin.Center)

    /** soft, slightly bouncy spring used everywhere so things feel related */
    fun <T> soft() = spring<T>(dampingRatio = 0.78f, stiffness = 380f)
    fun <T> snappy() = spring<T>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
}

/**
 * Tap target for an icon: shrinks while pressed and springs back, ticks on tap, buzzes on long-press,
 * and hands [onClick] this element's bounds on screen so an app can grow out of it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.launchable(enabled: Boolean = true, track: List<String> = emptyList(), priority: Int = 3, iconSize: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
                        onLongClick: (() -> Unit)? = null, onClick: (Rect) -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.86f else 1f, Motion.snappy(), label = "press")
    val view = LocalView.current
    var bounds by remember { mutableStateOf(CRect.Zero) }
    // tell the swipe-home animation where these apps' icons are
    val owner = remember { Any() }
    val iconPx = with(LocalDensity.current) { if (iconSize == androidx.compose.ui.unit.Dp.Unspecified) 0f else iconSize.toPx() }
    androidx.compose.runtime.DisposableEffect(track) {
        onDispose { track.forEach { app.quiet.home.data.IconPositions.remove(it, owner) } }
    }
    return this
        .onGloballyPositioned { c ->
            bounds = c.boundsInWindow()
            track.forEach { app.quiet.home.data.IconPositions.put(it, owner, c, priority, iconPx) }
        }
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(src, null, enabled = enabled,
            onLongClick = onLongClick?.let { l -> { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); l() } }) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            onClick(Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt()))
        }
}

/**
 * Entrance for one item: rises a little and fades in, [order] steps after the first.
 * Replays whenever [key] changes; items composed long after [since] (scrolling a list) just appear.
 */
@Composable
fun Modifier.staggerIn(key: Any, order: Int, since: Long = 0L, stepMs: Long = 14L, rise: Float = 22f): Modifier {
    val late = since > 0 && SystemClock.uptimeMillis() - since > 450
    val p = remember(key) { Animatable(if (late) 1f else 0f) }
    val risePx = with(LocalDensity.current) { rise.dp.toPx() }
    LaunchedEffect(key) {
        if (p.value >= 1f) return@LaunchedEffect
        delay(order.coerceIn(0, 8) * stepMs)
        launch { p.animateTo(1f, Motion.soft()) }
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * risePx
        val s = 0.94f + 0.06f * v
        scaleX = s; scaleY = s
    }
}

/** Home sinking back while an app opens, and rising back in when you return. */
@Composable
fun Modifier.homeDepth(): Modifier {
    val launching by Motion.launching.collectAsStateWithLifecycle()
    // gentle: the app window may take a moment to appear, and a strong dim reads as a gap
    val scale by animateFloatAsState(if (launching) 0.96f else 1f,
        if (launching) tween(380) else Motion.soft(), label = "depth")
    val alpha by animateFloatAsState(if (launching) 0.8f else 1f, if (launching) tween(380) else tween(260), label = "depthA")
    val root = LocalView.current
    return graphicsLayer {
        scaleX = scale; scaleY = scale; this.alpha = alpha
        app.quiet.home.data.IconPositions.depthScale = scale
        app.quiet.home.data.IconPositions.screenW = root.width
        app.quiet.home.data.IconPositions.screenH = root.height
    }
}
