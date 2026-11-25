package app.quiet.home.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.quiet.home.HomeViewModel
import app.quiet.home.data.Area
import app.quiet.home.data.Look
import app.quiet.home.model.Folder
import app.quiet.home.model.Kind

/**
 * Folder on the grid. 1x1: a plate showing its first four apps (tap opens it).
 * [span] 2+: a big folder; its first apps sit right on the home screen and open with one tap,
 * the last slot shows "+N" when more apps are inside. Tapping the plate itself opens the folder.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderIcon(vm: HomeViewModel, target: String, look: Look, size: Dp, dots: Set<String>, span: Int = 1, onOpen: () -> Unit = {}) {
    val apps = Folder.apps(target)
    val dot = look.dots && apps.any { it.substringBefore('/') in dots }
    val shape = RoundedCornerShape(if (span == 1) 30 else 22)
    // a 2x2 folder holds 2x2 apps, a 3x3 holds 3x3, a 4x4 holds 4x4 (a 1x1 previews 2x2, not tappable)
    val n = maxOf(2, span)
    val gap = size * (if (span == 1) 0.05f else 0.06f)
    val pad = size * (if (span == 1) 0.12f else 0.08f)
    val slot = (size - pad * 2 - gap * (n - 1)) / n
    val slots = n * n
    val shown = if (span > 1 && apps.size > slots) apps.take(slots - 1) else apps.take(slots)
    val more = apps.size - shown.size
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).iconPlate(look.folderStyle, shape, look.folderOpacity).padding(pad)) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                (shown.map<String, String?> { it } + if (span > 1 && more > 0) listOf(null) else emptyList()).chunked(n).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { c ->
                            if (c == null) {
                                // "+N": opens the folder
                                Box(Modifier.size(slot).background(Q.bone.copy(alpha = 0.12f), androidx.compose.foundation.shape.CircleShape)
                                    .clickable(remember { MutableInteractionSource() }, null, onClick = onOpen), contentAlignment = Alignment.Center) {
                                    Text("+$more", color = Q.bone, fontFamily = Ndot, fontSize = (slot.value * 0.32f).sp)
                                }
                            } else {
                                val view = androidx.compose.ui.platform.LocalView.current
                                val tap = if (span > 1) Modifier.launchable(track = listOf(c.substringBefore('/')), priority = 2,
                                    onLongClick = { vm.editing.value = true }) { r -> vm.apps.launch(c, r, view) } else Modifier
                                Box(Modifier.size(slot).then(tap)) {
                                    AppIcon(vm.pack(look.packFor(Area.HOME, c)), c, slot,
                                        dot = span > 1 && look.dots && c.substringBefore('/') in dots)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (dot && span == 1) Box(Modifier.align(Alignment.Center).padding(start = size * 0.84f, bottom = size * 0.84f)
            .size(size * 0.16f).background(Q.red, androidx.compose.foundation.shape.CircleShape))
    }
}

/** The open folder: dimmed home, a card with the (editable) name and the apps. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderOverlay(vm: HomeViewModel, folderId: String, cell: Dp) {
    val layout by vm.layout.collectAsStateWithLifecycle()
    val look by vm.look.collectAsStateWithLifecycle()
    val labels by vm.apps.list.collectAsStateWithLifecycle()
    val item = layout.items.find { it.id == folderId && it.kind == Kind.FOLDER }
    if (item == null) { androidx.compose.runtime.SideEffect { vm.openFolder.value = null }; return }
    val apps = Folder.apps(item.target)
    val close = { vm.openFolder.value = null }
    var name by remember(folderId) { mutableStateOf(Folder.name(item.target)) }
    val focus = LocalFocusManager.current
    val view = androidx.compose.ui.platform.LocalView.current

    Box(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
            .clickable(remember { MutableInteractionSource() }, null) { focus.clearFocus(); close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth()
                .iconPlate(look.folderStyle, RoundedCornerShape(32.dp), look.folderOpacity, cover = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                .clickable(remember { MutableInteractionSource() }, null) { focus.clearFocus() } // taps on the card don't close it
                .padding(top = 22.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicTextField(
                name, { name = it.take(24) },
                textStyle = TextStyle(color = Q.bone, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 20.sp, textAlign = TextAlign.Center),
                singleLine = true, cursorBrush = SolidColor(Q.red),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    .onFocusLost { if (name.isNotBlank() && name != Folder.name(item.target)) vm.renameFolder(folderId, name) },
            )
            Text("${apps.size} APPS", color = Q.ash, fontFamily = Lettera, fontSize = 10.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.heightIn(max = cell * 5.2f), contentPadding = PaddingValues(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(apps, key = { it }) { c ->
                    var menu by remember { mutableStateOf(false) }
                    Column(
                        Modifier.launchable(onLongClick = { menu = true }) { r -> close(); vm.apps.launch(c, r, view) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(cell * 0.8f)) {
                            AppIcon(vm.pack(look.packFor(Area.HOME, c)), c, cell * 0.62f * look.size(Area.HOME), plate = look.bg(Area.HOME), plateStyle = look.style(Area.HOME), plateOpacity = look.opacity(Area.HOME),
                                cover = if (look.folderStyle == "solid") Q.plate else androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                        }
                        Text(labels.firstOrNull { it.component == c }?.label ?: c.substringBefore('/'), color = Q.bone, fontFamily = Inter,
                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp))
                        if (menu) AppSheet(vm, c, listOf(
                            SheetAction("App info", MenuIcons.info) { vm.apps.appInfo(c) },
                            SheetAction("Remove from folder", MenuIcons.out, danger = true) { vm.removeFromFolder(folderId, c) },
                        )) { menu = false }
                    }
                }
            }
        }
    }
}

/** runs [block] when this field loses focus (not on first composition) */
@Composable
private fun Modifier.onFocusLost(block: () -> Unit): Modifier {
    var had by remember { mutableStateOf(false) }
    return this.onFocusChanged { s -> if (had && !s.isFocused) block(); had = s.isFocused }
}
