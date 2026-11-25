package app.quiet.home.ui.widgets

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Finished
import app.quiet.home.data.Live
import app.quiet.home.data.Match
import app.quiet.home.data.MatchText
import app.quiet.home.data.Upcoming
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.NdotCaps
import app.quiet.home.ui.Q
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Dp.asSp() = with(LocalDensity.current) { this@asSp.toSp() }

@Composable
private fun Label(text: String, color: Color = Q.bone) =
    Text(text, color = color, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
private fun RedDot() = Box(Modifier.size(6.dp).background(Q.red, CircleShape))

/** Bayern's next match with a countdown, the live score, or the result. Tap opens FotMob. */
@Composable
fun MatchWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val (m, at) = Match.state.collectAsStateWithLifecycle().value
    val now = rememberTicker(30_000)
    Tile(w, h, onClick = {
        ctx.packageManager.getLaunchIntentForPackage("com.mobilefootie.wc2010")?.let {
            runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
            val big = (maxHeight * 0.26f).asSp()
            val name = (maxHeight * 0.14f).asSp()
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (m) {
                    is Upcoming -> {
                        Label(m.competition.uppercase())
                        Text("FCB", color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                        Label("VS ${m.opponent.uppercase()}", Q.ash)
                        Label(SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(m.kickoffUtcMs)).uppercase())
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { RedDot(); Spacer(Modifier.width(6.dp)); Label(MatchText.countdown(m.kickoffUtcMs, now)) }
                    }
                    is Live -> {
                        Row(verticalAlignment = Alignment.CenterVertically) { RedDot(); Spacer(Modifier.width(6.dp)); Label("LIVE ${m.minute}") }
                        Text("${m.us}–${m.them}", color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                        Label("FCB VS ${m.opponent.uppercase()}", Q.ash)
                    }
                    is Finished -> {
                        Label("FULL TIME", Q.ash)
                        Text("${m.us}–${m.them}", color = Q.bone, fontFamily = NdotCaps, fontSize = big)
                        Label("FCB VS ${m.opponent.uppercase()}", Q.ash)
                    }
                    null -> {
                        Text("FC BAYERN", color = Q.bone, fontFamily = NdotCaps, fontSize = name)
                        Label("OPEN FOTMOB", Q.ash)
                    }
                }
                // data older than 2 h (offline / FotMob changed): say so, keep the card
                val age = (now - at) / 3_600_000L
                if (m != null && at > 0 && age >= 2) Label("UPDATED ${age}H AGO", Q.ash)
            }
        }
    }
}
