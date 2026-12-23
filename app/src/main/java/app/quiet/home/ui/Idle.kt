package app.quiet.home.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.Window
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.quiet.home.data.Feed
import app.quiet.home.model.BurnGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/** How long the home screen has been left alone, by real touches on it (see [BurnGuard]). */
object Idle {
    val stage = MutableStateFlow(BurnGuard.Stage.CLEAR)
    val step = MutableStateFlow(0L)
    @Volatile private var since = SystemClock.uptimeMillis()
    @Volatile private var front = true
    private var swallowing = false

    private fun used() { since = SystemClock.uptimeMillis(); stage.value = BurnGuard.Stage.CLEAR }

    /** True: this touch only woke the screen. */
    fun touch(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) swallowing = stage.value == BurnGuard.Stage.BLACK
        used()
        return swallowing
    }

    /** Behind the shade, a menu or a dialog the touches go elsewhere: the time starts over. */
    fun inFront(has: Boolean) { front = has; used() }
    fun shown() = used()

    fun tick() {
        step.value = SystemClock.elapsedRealtime() / 60_000
        // Google Discover lies over the home screen in a window of its own.
        if (!front || (Feed.current?.progress?.value ?: 0f) > 0f) used()
        else stage.value = BurnGuard.stage(SystemClock.uptimeMillis() - since)
    }
}

/** Black over everything once nobody uses the phone; the status bar goes with it. */
@Composable
fun IdleVeil(window: Window) {
    val stage by Idle.stage.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { Idle.shown(); while (true) { Idle.tick(); delay(1_000) } } }
    LaunchedEffect(stage) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (stage == BurnGuard.Stage.BLACK) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
    }
    val veil by animateFloatAsState(stage.veil, tween(if (stage == BurnGuard.Stage.CLEAR) 120 else 1_200), label = "veil")
    if (veil > 0f) Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black, alpha = veil) }
}

/** The tiles never stand in quite the same place for long. */
fun Modifier.burnDrift(): Modifier = composed {
    val step by Idle.step.collectAsStateWithLifecycle()
    val (x, y) = BurnGuard.drift(step)
    graphicsLayer { translationX = x * density; translationY = y * density }
}
