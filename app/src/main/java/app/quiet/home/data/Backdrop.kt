package app.quiet.home.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The home wallpaper as two small bitmaps (sharp and blurred) so glass icon plates can show
 * the frosted wallpaper behind them. The wallpaper file is read through root (no storage permission);
 * live wallpapers or no root -> [image] stays null and glass falls back to a plain frost.
 */
object Backdrop {
    class Image(val sharp: ImageBitmap, val blur: ImageBitmap, val w: Int, val h: Int)

    private val _image = MutableStateFlow<Image?>(null)
    val image: StateFlow<Image?> = _image

    /** horizontal wallpaper offset 0..1, as the home pager sets it */
    val offsetX = MutableStateFlow(0.5f)

    private const val FILE = "/data/system/users/0/wallpaper"
    @Volatile private var watching = false

    /** the last home wallpaper Quiet Home applied (used when there is no root to read the system's file) */
    @Volatile private var copy: java.io.File? = null
    fun copyFile(ctx: Context) = java.io.File(ctx.filesDir, "backdrop.png")

    fun start(ctx: Context) {
        copy = copyFile(ctx)
        load()
        if (watching) return
        watching = true
        runCatching {
            WallpaperManager.getInstance(ctx).addOnColorsChangedListener({ _, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) load()
            }, Handler(Looper.getMainLooper()))
        }
    }

    private fun load() = Thread {
        runCatching {
            val bytes = if (Caps.root) {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat $FILE"))
                p.inputStream.readBytes().also { p.waitFor() }
            } else copy?.takeIf { it.exists() }?.readBytes() ?: return@Thread
            if (bytes.isEmpty()) return@Thread
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@Thread
            val sharp = full.copy(Bitmap.Config.ARGB_8888, false)
            // blur on a tiny copy; bilinear upscaling while drawing smooths it further
            val small = Bitmap.createScaledBitmap(full, (full.width / 10).coerceAtLeast(8), (full.height / 10).coerceAtLeast(8), true)
            val blur = boxBlur(small, 3, 3)
            _image.value = Image(sharp.asImageBitmap(), blur.asImageBitmap(), full.width, full.height)
        }
    }.start()

    /** separable box blur, [passes] times (approximates a gaussian) */
    private fun boxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width; val h = src.height
        var px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        var tmp = IntArray(w * h)
        repeat(passes) {
            blurLine(px, tmp, w, h, radius, horizontal = true)
            blurLine(tmp, px, w, h, radius, horizontal = false)
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun blurLine(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val div = 2 * r + 1
        for (l in 0 until lines) {
            fun idx(i: Int) = if (horizontal) l * w + i.coerceIn(0, len - 1) else i.coerceIn(0, len - 1) * w + l
            var a = 0; var rr = 0; var g = 0; var b = 0
            for (i in -r..r) { val c = src[idx(i)]; a += c ushr 24; rr += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255 }
            for (i in 0 until len) {
                dst[idx(i)] = ((a / div) shl 24) or ((rr / div) shl 16) or ((g / div) shl 8) or (b / div)
                val o = src[idx(i - r)]; val n = src[idx(i + r + 1)]
                a += (n ushr 24) - (o ushr 24); rr += ((n shr 16) and 255) - ((o shr 16) and 255)
                g += ((n shr 8) and 255) - ((o shr 8) and 255); b += (n and 255) - (o and 255)
            }
        }
    }
}
