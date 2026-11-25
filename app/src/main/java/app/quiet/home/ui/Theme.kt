package app.quiet.home.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.quiet.home.R

/** Nothing-style palette and type, shared by every screen. */
object Q {
    val plate = Color(0xFF1B1B1B)
    val plate2 = Color(0xFF262626)
    val bone = Color(0xFFECEAE4)
    val ash = Color(0xFF8B8A86)
    /** accent; red by default, changeable in settings */
    var red by androidx.compose.runtime.mutableStateOf(Color(0xFFE5262B))
}

val Ndot = FontFamily(Font(R.font.ndot))
val NdotCaps = FontFamily(Font(R.font.ndotcaps))
val NType = FontFamily(Font(R.font.ntype))
val Lettera = FontFamily(Font(R.font.lettera))
val Inter = FontFamily(Font(R.font.inter), Font(R.font.inter_medium, FontWeight.Medium))
