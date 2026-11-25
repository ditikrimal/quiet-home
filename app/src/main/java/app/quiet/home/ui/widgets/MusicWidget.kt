package app.quiet.home.ui.widgets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Media
import app.quiet.home.data.MediaInfo
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.Inter
import androidx.compose.ui.text.font.FontWeight
import app.quiet.home.ui.Q
import kotlinx.coroutines.delay

/** Now playing for any app. One row: art, text, prev/play/next on one centre line. Two rows: big art + bar. */
@Composable
fun MusicWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val m by Media.state.collectAsStateWithLifecycle()
    val tick = rememberTicker(1000)
    val progress = m?.let { i -> if (i.duration > 0 && tick > 0) (i.positionNow().toFloat() / i.duration).coerceIn(0f, 1f) else 0f } ?: 0f
    Tile(w, h, onClick = { Media.open(ctx) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (h >= 2) Tall(m, progress, maxHeight) else Wide(m, progress, maxHeight)
        }
    }
}

@Composable
private fun Art(m: MediaInfo?, size: Dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    Box(Modifier.size(size).clip(shape).background(Q.plate2), contentAlignment = Alignment.Center) {
        val art = m?.art
        if (art != null) {
            // the record turns slowly, only while something plays; rotation is applied at draw time
            val mod = if (m.playing && shape == CircleShape) {
                val spin = rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f,
                    infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart), label = "deg")
                Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value }
            } else Modifier.fillMaxSize()
            Image(art, null, mod, contentScale = ContentScale.Crop)
        }
        else DotIcon(Dots.note, size * 0.42f, Q.ash)
    }
}

@Composable
private fun Texts(m: MediaInfo?, titleSp: Int, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(m?.title ?: "Nothing playing", color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = titleSp.sp, maxLines = 1,
            modifier = if (m?.playing == true) Modifier.basicMarquee(initialDelayMillis = 2000) else Modifier, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text((m?.artist?.ifBlank { null } ?: if (m == null) "Tap to open Tune" else "").uppercase(), color = Q.ash, fontFamily = Lettera,
            fontSize = 10.sp, letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Controls(m: MediaInfo?, progress: Float, button: Dp) {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircleButton(button * 0.8f, onClick = { Media.prev() }) { DotIcon(Dots.prev, button * 0.3f, Q.bone) }
        Box(Modifier.size(button), contentAlignment = Alignment.Center) {
            // progress ring around the play button
            Canvas(Modifier.fillMaxSize()) {
                val sw = 2.dp.toPx()
                val inset = sw / 2
                drawArc(Q.ash.copy(alpha = 0.35f), 0f, 360f, false, Offset(inset, inset), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                if (progress > 0f) drawArc(Q.bone, -90f, 360f * progress, false, Offset(inset, inset), Size(size.width - sw, size.height - sw),
                    style = Stroke(sw, cap = StrokeCap.Round))
            }
            CircleButton(button - 10.dp, on = true, onClick = { Media.toggle(ctx) }) {
                DotIcon(if (m?.playing == true) Dots.pause else Dots.play, button * 0.3f, Q.plate)
            }
        }
        CircleButton(button * 0.8f, onClick = { Media.next() }) { DotIcon(Dots.next, button * 0.3f, Q.bone) }
    }
}

@Composable
private fun Wide(m: MediaInfo?, progress: Float, height: Dp) {
    Row(Modifier.fillMaxSize().padding(horizontal = height * 0.13f), verticalAlignment = Alignment.CenterVertically) {
        Art(m, height * 0.74f)
        Spacer(Modifier.width(12.dp))
        Texts(m, 15, Modifier.weight(1f))
        Spacer(Modifier.width(6.dp))
        Controls(m, progress, height * 0.62f)
    }
}

@Composable
private fun Tall(m: MediaInfo?, progress: Float, height: Dp) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Art(m, height * 0.42f, RoundedCornerShape(18.dp))
            Spacer(Modifier.width(14.dp))
            Texts(m, 18, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { Controls(m, progress, 56.dp) }
    }
}
