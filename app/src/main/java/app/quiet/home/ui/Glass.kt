package app.quiet.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Backdrop
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Draws the part of the home wallpaper that sits behind this element (as the system draws it:
 * scaled to cover the screen, scrolled by the pager offset). [blurred] picks the frosted copy.
 */
@Composable
fun Modifier.wallpaperBehind(blurred: Boolean, alpha: Float = 1f): Modifier {
    val img by Backdrop.image.collectAsStateWithLifecycle()
    val offX by Backdrop.offsetX.collectAsStateWithLifecycle()
    val root = LocalView.current.rootView
    var pos by remember { mutableStateOf(Offset.Zero) }
    val i = img ?: return this
    return this.onGloballyPositioned { pos = it.positionInWindow() }.drawBehind {
        val sw = root.width.toFloat(); val sh = root.height.toFloat()
        if (sw <= 0f || sh <= 0f) return@drawBehind
        val s = max(sw / i.w, sh / i.h)                    // screen px per wallpaper px
        val dx = (i.w * s - sw) * offX; val dy = (i.h * s - sh) / 2f
        val bmp = if (blurred) i.blur else i.sharp
        val k = bmp.width.toFloat() / i.w                    // bitmap px per wallpaper px
        val sx = (pos.x + dx) / s * k; val sy = (pos.y + dy) / s * k
        val sW = size.width / s * k; val sH = size.height / s * k
        drawImage(bmp, IntOffset(sx.roundToInt(), sy.roundToInt()), IntSize(sW.roundToInt().coerceAtLeast(1), sH.roundToInt().coerceAtLeast(1)),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
    }
}

/** widget background look (style, opacity), provided by the home screen and the settings preview */
val LocalWidgetPlate = androidx.compose.runtime.staticCompositionLocalOf { "solid" to 1f }

/** a widget background in the user's widget style */
@Composable
fun Modifier.widgetPlate(shape: Shape): Modifier {
    val (style, opacity) = LocalWidgetPlate.current
    return iconPlate(style, shape, opacity)
}

/**
 * Plate behind an app icon. "solid": graphite at [opacity]. "glass": frosted wallpaper
 * ([opacity] = how frosted), soft white tint, a diagonal sheen and a fine bright edge.
 * [cover] is whatever this screen paints over the wallpaper (drawer scrim, folder panel), so the glass matches it.
 */
@Composable
fun Modifier.iconPlate(style: String, shape: Shape, opacity: Float, cover: Color = Color.Transparent): Modifier =
    if (style == "glass") this
        .clip(shape)
        .wallpaperBehind(blurred = true, alpha = opacity)
        .background(cover.copy(alpha = cover.alpha * opacity))
        .background(Color.White.copy(alpha = 0.05f + 0.12f * opacity))
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f * opacity + 0.04f), Color.Transparent, Color.White.copy(alpha = 0.04f))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f))), shape)
    else if (style == "tint") this
        // a darker shade of the wallpaper colour behind the icon: smooth, flat, no edge
        .clip(shape)
        .wallpaperBehind(blurred = true)
        .background(cover)
        .background(Color.Black.copy(alpha = 0.08f + 0.6f * opacity))
    else this.background(Q.plate.copy(alpha = opacity), shape)
