package app.quiet.home.ui.widgets

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.data.Focus
import app.quiet.home.data.Photos
import app.quiet.home.ui.AppMenu
import app.quiet.home.ui.Lettera
import app.quiet.home.ui.Q
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val MORE = listOf("#.#.#")

/** The user's Bayern pictures in the Dark treatment. Tap: next picture. Corner dots: pick / crop / remove. */
@Composable
fun PhotoWidget(w: Int, h: Int) {
    val ctx = LocalContext.current
    val file by Photos.current.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    val bmp by produceState<ImageBitmap?>(null, file, file?.lastModified()) {
        value = withContext(Dispatchers.IO) { file?.let { f -> BitmapFactory.decodeFile(f.path)?.asImageBitmap() } }
    }
    Tile(w, h, onClick = { if (file == null) Photos.pickRequests.tryEmit(Unit) else Photos.advance(force = true) }) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (file == null) Text("PICK PHOTOS", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp,
            modifier = Modifier.align(Alignment.Center))
        else Text("PHOTOS", color = Q.bone.copy(alpha = 0.8f), fontFamily = Lettera, fontSize = 9.sp, letterSpacing = 1.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).background(Q.plate.copy(alpha = 0.6f), CircleShape)
            .clickable(remember { MutableInteractionSource() }, null) { menu = true }, contentAlignment = Alignment.Center) {
            DotIcon(MORE, 14.dp, Q.bone)
            AppMenu(menu, { menu = false }, buildList {
                add("Pick photos" to { Photos.pickRequests.tryEmit(Unit); Unit })
                file?.let { f ->
                    add("Crop: top" to { Thread { Photos.setFocus(ctx, f, Focus.TOP) }.start() })
                    add("Crop: centre" to { Thread { Photos.setFocus(ctx, f, Focus.CENTER) }.start() })
                    add("Crop: bottom" to { Thread { Photos.setFocus(ctx, f, Focus.BOTTOM) }.start() })
                    add("Remove photo" to { Thread { Photos.remove(ctx, f) }.start() })
                }
            })
        }
    }
}
