package app.quiet.home.ui.widgets

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Battery
import app.quiet.home.data.Calendar
import app.quiet.home.data.Contacts
import app.quiet.home.data.Toggles
import app.quiet.home.data.Weather
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.Inter
import androidx.compose.ui.text.font.FontWeight
import app.quiet.home.ui.Ndot
import app.quiet.home.ui.Q
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun Dp.sp() = with(LocalDensity.current) { this@sp.toSp() }

private fun open(ctx: android.content.Context, i: Intent?) {
    i ?: return
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Month and red weekday over a big dotted day; ticks over at midnight. */
@Composable
fun DateWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    // re-read every 30 s while visible (and at once when home comes back), so sleep or a clock change can't leave it stale
    val now = Date(rememberTicker(30_000))
    val l = Locale.getDefault()
    Tile(w, h, onClick = { open(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)) }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(SimpleDateFormat("MMM", l).format(now).uppercase(), color = Q.ash, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
                Text(SimpleDateFormat("EEE", l).format(now).uppercase(), color = Q.red, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
            }
            Text(SimpleDateFormat("d", l).format(now), color = Q.bone, fontFamily = Ndot, fontSize = (maxHeight * 0.52f).sp(),
                modifier = Modifier.align(Alignment.Center).padding(top = 14.dp))
        }
    }
}

@Composable
fun WeatherWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val wx by Weather.state.collectAsStateWithLifecycle()
    Tile(w, h, onClick = { open(ctx, ctx.packageManager.getLaunchIntentForPackage("com.nothing.weather")) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val hgt = maxHeight
            Row(Modifier.fillMaxSize().padding(horizontal = hgt * 0.24f), verticalAlignment = Alignment.CenterVertically) {
                if (w >= 3) {
                    val code = wx?.code ?: 0
                    DotIcon(if (code == 0) Dots.sun else if (code >= 51) Dots.rain else Dots.cloud, hgt * 0.4f, Q.bone)
                    Spacer(Modifier.width(12.dp))
                }
                Text(wx?.let { "${it.temp}°" } ?: "--°", color = Q.bone, fontFamily = Ndot, fontSize = (hgt * 0.36f).sp())
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(wx?.label ?: "Weather", color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(wx?.let { "H ${it.hi}°  L ${it.lo}°" } ?: "UPDATING", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp,
                        letterSpacing = 0.6.sp, maxLines = 1)
                }
            }
        }
    }
}

/** 24-dot ring that fills with charge; red at 15% and below. */
@Composable
fun BatteryWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val b by Battery.state.collectAsStateWithLifecycle()
    val fill by animateColorAsState(if (b.level <= 15 && !b.charging) Q.red else Q.bone, label = "fill")
    Tile(w, h, onClick = { open(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val hgt = maxHeight
            val wid = maxWidth
            val label = if (b.charging) "CHARGING" else "ON BATTERY"
            @Composable
            fun Ring(size: Dp, inner: @Composable () -> Unit) = Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = this.size.minDimension / 2 * 0.88f
                    val n = if (h >= 2) 36 else 24
                    val lit = (b.level * n + 50) / 100
                    for (i in 0 until n) {
                        val a = Math.toRadians(i * 360.0 / n)
                        val dot = this.size.minDimension * (if (h >= 2) (if (i < lit) 0.034f else 0.024f) else 0.042f)
                        drawCircle(if (i < lit) fill else if (h >= 2) androidx.compose.ui.graphics.Color(0xFF444444) else Q.ash.copy(alpha = 0.3f), dot,
                            Offset(center.x + sin(a).toFloat() * r, center.y - cos(a).toFloat() * r))
                    }
                }
                inner()
            }
            if (h >= 2) {
                // tall: big ring with the percentage inside, label underneath
                Column(Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    val ring = minOf(wid, hgt) * 0.86f
                    Ring(ring) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${b.level}", color = Q.bone, fontFamily = app.quiet.home.ui.NdotCaps, fontSize = (ring * 0.26f).sp(), maxLines = 1)
                            Text(label, color = Q.ash, fontFamily = Lettera, fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxSize().padding(horizontal = hgt * 0.16f), verticalAlignment = Alignment.CenterVertically) {
                    Ring(hgt * 0.7f) { if (b.charging) DotIcon(Dots.bolt, hgt * 0.24f, Q.bone) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${b.level}%", color = Q.bone, fontFamily = Ndot, fontSize = (hgt * 0.32f).sp(), maxLines = 1)
                        Text(label, color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 0.6.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ToggleWidget(torch: Boolean) {
    val ctx = LocalContext.current
    val on by (if (torch) Toggles.torch else Toggles.dnd).collectAsStateWithLifecycle()
    if (torch) {
        // the quick-settings torch glyph; off sits on the same plate as every other widget, on is red
        val bg by animateColorAsState(if (on) Q.red else Q.plate, label = "bg")
        Tile(1, 1, color = bg, onClick = { Toggles.setTorch(!on) }) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(if (on) app.quiet.home.R.drawable.qs_torch_on else app.quiet.home.R.drawable.qs_torch_off),
                    "Torch", Modifier.size(maxWidth * 0.42f),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (on) androidx.compose.ui.graphics.Color.White else Q.bone))
            }
        }
        return
    }
    val bg by animateColorAsState(if (on) Q.bone else Q.plate, label = "bg")
    val fg by animateColorAsState(if (on) Q.plate else Q.bone, label = "fg")
    Tile(1, 1, color = bg, onClick = { Toggles.setDnd(ctx, !on) }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            DotIcon(Dots.moon, maxWidth * 0.34f, fg)
        }
    }
}

@Composable
fun EventWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val e by Calendar.next.collectAsStateWithLifecycle()
    val l = Locale.getDefault()
    rememberTicker(60_000)
    val whenText = e?.let { ev ->
        // all-day events are stored in UTC
        val zone = if (ev.allDay) java.time.ZoneOffset.UTC else java.time.ZoneId.systemDefault()
        val days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), java.time.Instant.ofEpochMilli(ev.start).atZone(zone).toLocalDate())
        val day = when (days) { 0L -> "Today"; 1L -> "Tomorrow"; else -> SimpleDateFormat("EEEE", l).format(Date(ev.start)) }
        day + if (ev.allDay) " · all day" else " · " + SimpleDateFormat("HH:mm", l).format(Date(ev.start))
    }
    Tile(w, h, onClick = {
        val ev = e
        open(ctx, if (ev != null) Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, ev.id))
        else Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
    }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val hgt = maxHeight
            Row(Modifier.fillMaxSize().padding(horizontal = hgt * 0.26f), verticalAlignment = Alignment.CenterVertically) {
                DotIcon(Dots.calendar, hgt * 0.34f, if (e != null) Q.red else Q.ash)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text((whenText ?: if (Calendar.granted(ctx)) "Next 48 hours" else "Calendar").uppercase(), color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 0.6.sp)
                    Text(e?.title ?: if (Calendar.granted(ctx)) "No events" else "Allow calendar access", color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium,
                        fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A favourite contact: photo or dotted initial; tap opens the contact. */
@Composable
fun ContactWidget(target: String) {
    val ctx = LocalContext.current
    // contact lookup and photo decoding happen off the main thread
    val c by produceState<app.quiet.home.data.ContactInfo?>(null, target) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (target.isNotBlank()) Contacts.byLookup(ctx, target) else Contacts.starred(ctx).firstOrNull()
        }
    }
    val photo by produceState<android.graphics.Bitmap?>(null, c) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            c?.photo?.let { u -> runCatching { ctx.contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull() }
        }
    }
    Tile(1, 1, onClick = {
        // tap dials the contact; without a number, open their card
        val who = c
        val number = who?.let { Contacts.number(ctx, it.lookup) }
        open(ctx, when {
            number != null -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
            who != null -> Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, who.lookup))
            else -> Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
        })
    }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val pic = photo
            if (pic != null) Image(pic.asImageBitmap(), null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
            else Text((c?.name?.firstOrNull() ?: '+').uppercase(), color = Q.bone, fontFamily = Ndot, fontSize = (maxWidth * 0.4f).sp())
        }
    }
}
