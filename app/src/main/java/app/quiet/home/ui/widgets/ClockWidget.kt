package app.quiet.home.ui.widgets

import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import app.quiet.home.ui.widgetPlate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import app.quiet.home.ui.Q
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Analog clock with dotted hands, a red 12 and a red second dot sweeping the rim. */
@Composable
fun ClockWidget() {
    val ctx = LocalContext.current
    val now = rememberTicker(1000)
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().aspectRatio(1f).widgetPlate(androidx.compose.foundation.shape.CircleShape))
    Canvas(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {
            ctx.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
    ) {
        val r = min(size.width, size.height) / 2
        val c = center
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val sec = cal.get(Calendar.SECOND)
        val min = cal.get(Calendar.MINUTE) + sec / 60f
        val hour = cal.get(Calendar.HOUR) + min / 60f
        fun at(deg: Float, dist: Float) = Offset(c.x + sin(Math.toRadians(deg.toDouble())).toFloat() * dist, c.y - cos(Math.toRadians(deg.toDouble())).toFloat() * dist)
        val dot = r * 0.046f
        for (q in 1..3) drawCircle(Q.ash.copy(alpha = 0.6f), dot * 0.7f, at(q * 90f, r * 0.82f))
        drawCircle(Q.red, dot * 1.15f, at(0f, r * 0.82f))
        // hands: evenly spaced dots from the hub outwards
        fun hand(deg: Float, len: Float) {
            var d = r * 0.12f
            while (d <= len) { drawCircle(Q.bone, dot, at(deg, d)); d += dot * 2.15f }
        }
        hand(hour * 30f, r * 0.48f)
        hand(min * 6f, r * 0.72f)
        drawCircle(Q.red, dot * 0.8f, at(sec * 6f, r * 0.92f))
        drawCircle(Q.bone, dot * 1.4f, c)
    }
    }
}
