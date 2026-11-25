package app.quiet.home.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.quiet.home.ui.Q
import app.quiet.home.ui.widgetPlate

/** Shape for a widget of w x h cells: circle for 1x1, pill for one row, 28dp tile otherwise. */
fun widgetShape(w: Int, h: Int): Shape = when {
    w == 1 && h == 1 -> CircleShape
    h == 1 -> RoundedCornerShape(50)
    else -> RoundedCornerShape(28.dp)
}

@Composable
fun Tile(w: Int, h: Int, onClick: (() -> Unit)? = null, color: Color = Q.plate, content: @Composable BoxScope.() -> Unit) {
    val shape = widgetShape(w, h)
    // the normal graphite tile follows the user's widget style; other colours (a toggle that is on) stay solid
    var m = if (color == Q.plate) Modifier.fillMaxSize().widgetPlate(shape).clip(shape) else Modifier.fillMaxSize().clip(shape).background(color, shape)
    if (onClick != null) m = m.clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
    Box(m, content = content)
}

/** Round tap target, bone when [on]. */
@Composable
fun CircleButton(size: Dp, on: Boolean = false, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(if (on) Q.bone else Color.Transparent)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center, content = content,
    )
}

/** Icons drawn as dot matrices, matching the rest of the theme. '#' = dot. */
object Dots {
    val play = listOf("##.....", "####...", "######.", "#######", "######.", "####...", "##.....")
    val pause = listOf("##...##", "##...##", "##...##", "##...##", "##...##", "##...##", "##...##")
    val prev = listOf("#....##", "#..####", "#.#####", "#######", "#.#####", "#..####", "#....##")
    val next = listOf("##....#", "####..#", "#####.#", "#######", "#####.#", "####..#", "##....#")
    val torch = listOf("#######", "#######", ".#####.", "..###..", "..#.#..", "..###..", "..###..", "..###..")
    /** crescent moon on a 15-dot grid (finer grid keeps the curve round) */
    val moon = listOf("...............", "....##.........", "..###..........", "..###..........", ".####..........",
        ".####..........", "#####..........", "#####..........", "######.........", ".######........", ".#######.......",
        "..###########..", "..###########..", "....#######....", "......###......")
    val note = listOf("....###", "....#.#", "....#.#", "....#..", ".###...", "####...", ".##....")
    val bolt = listOf("....##", "...##.", "..##..", ".#####", "...##.", "..##..", ".##...")
    val sun = listOf("#..#..#", ".#...#.", "..###..", "#.###.#", "..###..", ".#...#.", "#..#..#")
    val cloud = listOf("...##...", ".######.", "########", "########", ".######.")
    val rain = listOf("...##...", ".######.", "########", ".######.", "........", "#..#..#.", ".#..#..#")
    val calendar = listOf("#.....#", "#######", "#.....#", "#.#.#.#", "#.....#", "#.#.#.#", "#######")
}

@Composable
fun DotIcon(rows: List<String>, size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val n = maxOf(rows.size, rows.maxOf { it.length })
        val pitch = this.size.minDimension / n
        val ox = (this.size.width - pitch * rows.maxOf { it.length }) / 2
        val oy = (this.size.height - pitch * rows.size) / 2
        rows.forEachIndexed { y, r ->
            r.forEachIndexed { x, ch ->
                if (ch == '#') drawCircle(color, pitch * 0.42f, Offset(ox + (x + .5f) * pitch, oy + (y + .5f) * pitch))
            }
        }
    }
}

/**
 * Current time, refreshed every [periodMs] (aligned to the period) but only while the home screen is
 * visible: the loop stops on ON_STOP and restarts, with a fresh value, on ON_START.
 */
@Composable
fun rememberTicker(periodMs: Long): Long {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val t by androidx.compose.runtime.produceState(System.currentTimeMillis(), owner, periodMs) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                kotlinx.coroutines.delay(periodMs - value % periodMs)
            }
        }
    }
    return t
}
