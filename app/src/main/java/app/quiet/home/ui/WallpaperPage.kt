package app.quiet.home.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.home.data.Walls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings > Wallpaper: Quiet's own designs, a dim veil, photos, and Nothing's picker. */
@Composable
fun WallpaperPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf(Walls.DESIGNS.first().id) }
    var target by remember { mutableStateOf(Walls.Target.BOTH) }
    var dim by remember { mutableFloatStateOf(0.35f) }
    var busy by remember { mutableStateOf(false) }

    fun run(job: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { runCatching(job).isSuccess }
            busy = false
            Toast.makeText(ctx, if (ok) "Wallpaper set" else "Couldn't set the wallpaper", Toast.LENGTH_SHORT).show()
        }
    }

    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) run { Walls.applyPhoto(ctx, uri, target, dim) }
    }

    Section("QUIET DESIGNS")
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Walls.DESIGNS.forEach { d ->
            val thumb = remember(d.id) { Walls.thumb(ctx, d.id, if (target == Walls.Target.LOCK) "lock" else "home") }
            val on = picked == d.id
            Column(Modifier.weight(1f).clickable { picked = d.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().aspectRatio(1220f / 2712f).clip(RoundedCornerShape(16.dp)).background(Q.plate2)
                    .border(if (on) 2.dp else 0.dp, if (on) Q.bone else Color.Transparent, RoundedCornerShape(16.dp))) {
                    thumb?.let { Image(it, d.name, Modifier.fillMaxWidth().aspectRatio(1220f / 2712f), contentScale = ContentScale.Crop) }
                    // the dim veil, previewed
                    Box(Modifier.fillMaxWidth().aspectRatio(1220f / 2712f).background(Color.Black.copy(alpha = dim)))
                }
                Spacer(Modifier.height(6.dp))
                Text(d.name, color = if (on) Q.bone else Q.ash, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                    textAlign = TextAlign.Center)
            }
        }
    }
    Hint(Walls.DESIGNS.first { it.id == picked }.note)
    Card {
        Options("Apply to", listOf("HOME" to "Home", "LOCK" to "Lock", "BOTH" to "Both"), target.name) { target = Walls.Target.valueOf(it) }
        PercentSlider("Dim", dim, 0f..0.6f) { dim = it }
    }
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (busy) Q.plate2 else Q.bone)
            .clickable(enabled = !busy) { val id = picked; val t = target; val dm = dim; run { Walls.applyDesign(ctx, id, t, dm) } }
            .padding(horizontal = 40.dp, vertical = 14.dp)) {
            Text(if (busy) "SETTING…" else "SET WALLPAPER", color = if (busy) Q.ash else Q.plate, fontFamily = Lettera, fontSize = 12.sp, letterSpacing = 0.8.sp)
        }
    }
    Section("OTHER")
    Card {
        NavRow("From photos", "Uses Apply to and Dim") {
            photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        NavRow("Nothing wallpapers", "System picker") {
            runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    Hint("Dim lays a dark veil over the picture so widgets and icons stand out. Glass and Tint plates pick up the new wallpaper by themselves.")
}
