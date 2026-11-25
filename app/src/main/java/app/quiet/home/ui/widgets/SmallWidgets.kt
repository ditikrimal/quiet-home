package app.quiet.home.ui.widgets

import android.app.AlarmManager
import android.content.Intent
import android.media.AudioManager
import android.provider.AlarmClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Ringer
import app.quiet.home.data.Small
import app.quiet.home.data.Weather
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.NdotCaps
import app.quiet.home.ui.Q
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@Composable
private fun Dp.toSpHere() = with(LocalDensity.current) { this@toSpHere.toSp() }

private fun go(ctx: android.content.Context, i: Intent) { runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

private val BELL = listOf("....#....", "...###...", "..#####..", "..#####..", "..#####..", ".#######.", "#########", ".........", "....#....")
private val BELL_BUZZ = listOf("....#....", "...###...", "#.#####.#", "#.#####.#", "..#####..", ".#######.", "#########", ".........", "....#....")
private val BELL_OFF = listOf("#...#....", ".#.###...", "..#####..", "..##.##..", "..###.#..", ".######..", "#######.#", ".......#.", "....#...#")
private val ALARM_ICON = listOf("#.....#", ".#####.", "##...##", "#..#..#", "#..##.#", "##...##", ".#####.")

/** Month / day / red weekday beside hour / minutes. */
@Composable
fun DualWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val now = Date(rememberTicker(15_000))
    val l = Locale.getDefault()
    val is24 = android.text.format.DateFormat.is24HourFormat(ctx)
    Tile(w, h, onClick = { go(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)) }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp)) {
            val big = (maxHeight * 0.3f).toSpHere()
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(SimpleDateFormat("MMM", l).format(now).uppercase(), color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(SimpleDateFormat("d", l).format(now), color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                    Text(SimpleDateFormat("EEE", l).format(now).uppercase(), color = Q.red, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp)
                }
                Box(Modifier.width(1.dp).fillMaxHeight(0.6f).background(Color(0xFF3A3A3A)))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(SimpleDateFormat(if (is24) "HH" else "hh", l).format(now), color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                    Text(SimpleDateFormat("mm", l).format(now), color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                }
            }
        }
    }
}

/** Current temperature in a circle. */
@Composable
fun TempWidget() {
    val ctx = LocalContext.current
    val wx by Weather.state.collectAsStateWithLifecycle()
    Tile(1, 1, onClick = { ctx.packageManager.getLaunchIntentForPackage("com.nothing.weather")?.let { go(ctx, it) } }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(wx?.let { "${it.temp}°" } ?: "--°", color = Q.bone, fontFamily = NdotCaps, fontSize = (maxHeight * 0.3f).toSpHere())
        }
    }
}

/** Next alarm as a pill: dot alarm icon, 07:30, TUE. */
@Composable
fun AlarmWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val tick = rememberTicker(60_000)
    val next = remember(tick) { ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }
    val (time, day) = Small.alarmText(next, ZoneId.systemDefault())
    Tile(w, h, onClick = { go(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val hgt = maxHeight
            Row(Modifier.fillMaxSize().padding(horizontal = hgt * 0.26f), verticalAlignment = Alignment.CenterVertically) {
                DotIcon(ALARM_ICON, hgt * 0.3f, Q.bone)
                Spacer(Modifier.width(10.dp))
                Text(time, color = Q.bone, fontFamily = if (next == null) Lettera else NdotCaps,
                    fontSize = if (next == null) 11.sp else (hgt * 0.32f).toSpHere(), letterSpacing = if (next == null) 1.sp else 0.sp)
                Spacer(Modifier.weight(1f))
                Text(day, color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
    }
}

/** Ringer circle: bell (ring), bell with buzz marks (vibrate), crossed bell (silent). Tap cycles. */
@Composable
fun RingerWidget() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Ringer.start(ctx) }
    val mode by Ringer.mode.collectAsStateWithLifecycle()
    Tile(1, 1, onClick = { Thread { Ringer.cycle(ctx) }.start() }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val icon = when (mode) { AudioManager.RINGER_MODE_SILENT -> BELL_OFF; AudioManager.RINGER_MODE_VIBRATE -> BELL_BUZZ; else -> BELL }
            DotIcon(icon, maxWidth * 0.34f, if (mode == AudioManager.RINGER_MODE_SILENT) Q.ash else Q.bone)
        }
    }
}

@Composable
private fun <T> remember(key: Any, calc: () -> T): T = androidx.compose.runtime.remember(key) { calc() }
