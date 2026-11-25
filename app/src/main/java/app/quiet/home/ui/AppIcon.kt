package app.quiet.home.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.quiet.home.data.IconPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app icon, decoded off the main thread, with an optional notification dot. */
@Composable
fun AppIcon(pack: IconPack, component: String, size: Dp, modifier: Modifier = Modifier, dot: Boolean = false, plate: String = "none",
            plateStyle: String = "solid", plateOpacity: Float = 1f, cover: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Transparent) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bmp by produceState<ImageBitmap?>(null, pack, component, px) {
        value = withContext(Dispatchers.Default) { pack.icon(component, px) }
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size)) {
            val shape = plateShape(plate)
            if (shape != null) Box(Modifier.fillMaxSize().iconPlate(plateStyle, shape, plateOpacity, cover), contentAlignment = Alignment.Center) {
                bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(0.74f)) }
            } else bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
            if (dot) Box(
                Modifier.align(Alignment.TopEnd).offset(size * 0.02f, -size * 0.02f).size(size * 0.2f)
                    .background(Q.red, CircleShape).border(size * 0.03f, Q.plate, CircleShape),
            )
        }
    }
}

/** Shape of the optional plate behind icons; null = no plate. */
fun plateShape(id: String): androidx.compose.ui.graphics.Shape? = when (id) {
    "circle" -> CircleShape
    "squircle" -> androidx.compose.foundation.shape.RoundedCornerShape(34)
    "square" -> androidx.compose.foundation.shape.RoundedCornerShape(20)
    else -> null
}
