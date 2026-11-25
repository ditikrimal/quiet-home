package app.quiet.home.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Quiet's own wallpapers (assets/walls/<id>_home.webp + _lock.webp) and setting any wallpaper with a dim veil. */
object Walls {
    data class Design(val id: String, val name: String, val note: String)

    val DESIGNS = listOf(
        Design("arena", "Arena", "The stadium's diamond cushions glowing red at night. Lock version adds “Mia san mia · 1900”."),
        Design("raute", "Raute", "A band of red and white diamonds. Lock version adds a small “Mia san mia”."),
        Design("mia", "Mia san mia", "Big dot letters, the last A in red. Same on home and lock."),
    )

    enum class Target(val flags: Int) {
        HOME(WallpaperManager.FLAG_SYSTEM), LOCK(WallpaperManager.FLAG_LOCK),
        BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
    }

    /** small preview of a design (home version) */
    fun thumb(ctx: Context, id: String, which: String = "home"): ImageBitmap? = runCatching {
        ctx.assets.open("walls/${id}_$which.webp").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })!!.asImageBitmap()
        }
    }.getOrNull()

    private fun asset(ctx: Context, id: String, which: String): Bitmap =
        ctx.assets.open("walls/${id}_$which.webp").use { BitmapFactory.decodeStream(it)!! }

    /** [dim] 0..1: share of black laid over the picture (the "tint" in front of the wallpaper) */
    private fun dimmed(src: Bitmap, dim: Float): Bitmap {
        if (dim <= 0.001f) return src
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(out).drawColor(Color.argb((dim.coerceIn(0f, 0.9f) * 255).toInt(), 0, 0, 0))
        return out
    }

    private fun set(ctx: Context, bmp: Bitmap, flags: Int) {
        // whole picture, no zoom/crop by the system
        WallpaperManager.getInstance(ctx).setBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), true, flags)
        // keep a copy for the blurred panels: without root the system's wallpaper file is not readable
        if (flags and WallpaperManager.FLAG_SYSTEM != 0) runCatching {
            Backdrop.copyFile(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Backdrop.start(ctx)
        }
    }

    /** a Quiet design: home screen gets its home version, lock screen its lock version (blocking) */
    fun applyDesign(ctx: Context, id: String, target: Target, dim: Float) {
        if (target != Target.LOCK) set(ctx, dimmed(asset(ctx, id, "home"), dim), WallpaperManager.FLAG_SYSTEM)
        if (target != Target.HOME) set(ctx, dimmed(asset(ctx, id, "lock"), dim), WallpaperManager.FLAG_LOCK)
    }

    /** a photo the user picked, centre-cropped to the screen's shape (blocking) */
    fun applyPhoto(ctx: Context, uri: Uri, target: Target, dim: Float) {
        val src = ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it)!! }
        val dm = ctx.resources.displayMetrics
        val sw = minOf(dm.widthPixels, dm.heightPixels); val sh = maxOf(dm.widthPixels, dm.heightPixels)
        val scale = maxOf(sw.toFloat() / src.width, sh.toFloat() / src.height)
        val cw = (sw / scale).toInt(); val ch = (sh / scale).toInt()
        val crop = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw.coerceAtMost(src.width), ch.coerceAtMost(src.height))
        val fitted = Bitmap.createScaledBitmap(crop, sw, sh, true)
        set(ctx, dimmed(fitted, dim), target.flags)
    }

    @Suppress("unused") private val paint = Paint()
}
