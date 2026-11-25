package app.quiet.home.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.quiet.home.model.Item

/** Places each item on a cols x rows grid of fixed-size cells; every child gets exactly its span. */
@Composable
fun CellGrid(
    cols: Int, rows: Int, cellW: Dp, cellH: Dp, items: List<Item>, gap: Dp = 6.dp, raised: String? = null,
    content: @Composable (Item) -> Unit,
) {
    Layout(content = {
        items.forEach { item -> key(item.id) { Box(Modifier.zIndex(if (item.id == raised) 2f else if (item.id.startsWith("\u0000")) 1f else 0f).padding(gap)) { content(item) } } }
    }) { measurables, _ ->
        val cw = cellW.roundToPx()
        val ch = cellH.roundToPx()
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(cw * items[i].w, ch * items[i].h)) }
        layout(cw * cols, ch * rows) {
            placeables.forEachIndexed { i, p -> p.place(items[i].x * cw, items[i].y * ch) }
        }
    }
}
