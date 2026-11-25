package app.quiet.home.ui.widgets

import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.quiet.home.data.HostedWidgets
import app.quiet.home.model.AppWidget
import app.quiet.home.ui.Inter
import app.quiet.home.ui.Q

/** A widget from another app, drawn by its own RemoteViews inside a cached AppWidgetHostView. */
@Composable
fun HostedWidget(target: String) {
    val id = AppWidget.id(target)
    val view = remember(id) { HostedWidgets.view(id) }
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        if (view == null) {
            // provider gone or not bound any more
            Box(Modifier.fillMaxSize().background(Q.plate, RoundedCornerShape(22.dp)).padding(8.dp), contentAlignment = Alignment.Center) {
                Text("Widget unavailable", color = Q.ash, fontFamily = Inter, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            return@BoxWithConstraints
        }
        HostedWidgets.setSize(id, maxWidth.value.toInt(), maxHeight.value.toInt())
        AndroidView(
            factory = { ctx ->
                // a fresh holder each time; the cached host view moves into it
                FrameLayout(ctx).apply { HostedWidgets.view(id)?.let { addView(it, FrameLayout.LayoutParams(-1, -1)) } }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.removeAllViews() },
        )
    }
}
