package app.quiet.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.home.R
import app.quiet.home.data.SystemFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** variable font file as a family with real 400 and 600 instances */
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int) = FontFamily(
    Font(res, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(res, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

private val PREVIEW = mapOf(
    SystemFont.INTER to variable(R.font.inter),
    SystemFont.INSTRUMENT to variable(R.font.instrument_sans),
    SystemFont.ROBOTO to variable(R.font.roboto_preview),
)

fun fontName(id: String?) = when (id) {
    SystemFont.INTER -> "Inter"
    SystemFont.INSTRUMENT -> "Instrument Sans"
    SystemFont.ROBOTO -> "Roboto"
    else -> "…"
}

private fun fontNote(id: String) = when (id) {
    SystemFont.INTER -> "Nothing's own text font. Neutral, very clear at small sizes."
    SystemFont.INSTRUMENT -> "Warmer and more distinctive. Nothing's apps follow it too."
    else -> "Android's original font."
}

/** current font state, read once via root; null while loading */
@Composable
fun rememberSystemFont(): SystemFont.State? =
    produceState<SystemFont.State?>(null) { value = withContext(Dispatchers.IO) { SystemFont.read() } }.value

@Composable
fun FontPage() {
    val state = rememberSystemFont()
    var picked by remember(state) { mutableStateOf(state?.chosen) }
    var restarting by remember { mutableStateOf(false) }

    if (state == null) { Hint("Reading…"); return }
    if (!state.installed) {
        Hint("The Quiet Font module isn't installed or is turned off in Magisk, so the system font can't be changed from here.")
        return
    }

    SystemFont.ALL.forEach { id ->
        FontCard(id, selected = picked == id, active = state.active == id) { picked = id }
    }

    val pending = picked != null && picked != state.active
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val label = when {
            restarting -> "RESTARTING…"
            pending -> "RESTART TO APPLY"
            else -> "IN USE"
        }
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (pending) Q.bone else Q.plate2)
            .clickable(enabled = pending && !restarting) { restarting = true; SystemFont.applyAndRestart(picked!!) }
            .padding(horizontal = 40.dp, vertical = 14.dp)) {
            Text(label, color = if (pending) Q.plate else Q.ash, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
        }
    }
    Hint("This is the font for normal text in every app. Clocks, numbers and titles keep the dot font. " +
        "Android loads fonts when the phone starts, so a change needs a restart.")
}

@Composable
private fun FontCard(id: String, selected: Boolean, active: Boolean, onClick: () -> Unit) {
    val f = PREVIEW.getValue(id)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Q.plate)
        .border(1.5.dp, if (selected) Q.bone else Q.plate, RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fontName(id), color = Q.bone, fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, modifier = Modifier.weight(1f))
            if (active) Text("IN USE", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 0.8.sp,
                modifier = Modifier.padding(end = 10.dp))
            Box(Modifier.size(20.dp).border(1.5.dp, if (selected) Q.bone else Q.ash, CircleShape), contentAlignment = Alignment.Center) {
                if (selected) Box(Modifier.size(10.dp).background(Q.bone, CircleShape))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Messages from John · Are we still on for tea at 5?", color = Q.bone, fontFamily = f, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text("Wi-Fi, Bluetooth, Battery saver, Display & brightness", color = Q.ash, fontFamily = f, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text(fontNote(id), color = Q.ash, fontFamily = f, fontSize = 12.sp)
    }
}
