package app.quiet.home.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

enum class Focus { TOP, CENTER, BOTTOM }

/** The photo tile's look and rotation, without Android, so it can be unit tested. */
object PhotoMath {
    /**
     * The approved "Dark" treatment for one pixel at (nx, ny) in 0..1: everything but Bayern red loses
     * colour, shadows deepen and highlights soften (x^1.35 * 0.82), and a vignette darkens the edges.
     */
    fun darkPixel(r: Int, g: Int, b: Int, nx: Float, ny: Float): Int {
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        val lum = 0.299f * rf + 0.587f * gf + 0.114f * bf
        val red = ((rf - max(gf, bf)) * 2.2f).coerceIn(0f, 1f)
        val keep = 0.35f + 0.65f * red
        val vig = 1f - 0.55f * (hypot(nx - 0.5f, ny - 0.45f) * 1.6f - 0.25f).coerceIn(0f, 1f)
        fun ch(v: Float) = ((((lum + (v - lum) * keep).coerceIn(0f, 1f)).pow(1.35f) * 0.82f * vig) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(rf) shl 16) or (ch(gf) shl 8) or ch(bf)
    }

    /** index to show next: wraps, waits at least a minute between changes, null with no photos */
    fun next(count: Int, current: Int, lastMs: Long, nowMs: Long): Int? = when {
        count == 0 -> null
        current !in 0 until count -> 0
        nowMs - lastMs < 60_000L -> current
        else -> (current + 1) % count
    }
}

/**
 * The user's pictures for the photo tile. Originals are copied to files/photos/src (so the source can
 * be deleted and crops redone); the treated 900x900 squares live in files/photos. Anything dropped into
 * files/photos/inbox (e.g. by root, to preload) is imported on start.
 */
object Photos {
    private const val SIZE = 900
    private val _list = MutableStateFlow<List<File>>(emptyList())
    val list: StateFlow<List<File>> = _list
    private val _current = MutableStateFlow<File?>(null)
    val current: StateFlow<File?> = _current
    /** the tile asks MainActivity to open the system photo picker */
    val pickRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private lateinit var app: Context

    private fun dir() = File(app.filesDir, "photos").apply { mkdirs() }
    private fun src() = File(dir(), "src").apply { mkdirs() }
    private fun inbox() = File(dir(), "inbox").apply { mkdirs() }
    private fun prefs() = app.getSharedPreferences("photos", 0)

    fun start(c: Context) {
        app = c.applicationContext
        Thread { importPending(app); reload(); show(prefs().getInt("index", 0)) }.start()
    }

    private fun reload() {
        _list.value = dir().listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.sortedBy { it.name } ?: emptyList()
    }

    private fun show(i: Int) {
        val l = _list.value
        _current.value = l.getOrNull(i.coerceIn(0, (l.size - 1).coerceAtLeast(0)))
    }

    /** next picture when home is shown again (at most once a minute) */
    fun advance(force: Boolean = false) {
        if (!::app.isInitialized) return
        val p = prefs()
        val idx = PhotoMath.next(_list.value.size, p.getInt("index", 0), if (force) 0 else p.getLong("at", 0), System.currentTimeMillis()) ?: return
        p.edit().putInt("index", idx).putLong("at", System.currentTimeMillis()).apply()
        show(idx)
    }

    /** copy picked pictures in and treat them (blocking; call off the main thread) */
    fun add(c: Context, uris: List<Uri>) {
        app = c.applicationContext
        uris.forEach { u ->
            runCatching {
                val f = File(src(), "p" + System.currentTimeMillis() + "_" + (0..9999).random() + ".img")
                c.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
                process(f, Focus.CENTER)
            }
        }
        reload(); show(_list.value.size - 1)
    }

    fun importPending(c: Context) {
        app = c.applicationContext
        inbox().listFiles()?.filter { it.isFile }?.forEach { f ->
            val dst = File(src(), "p" + System.currentTimeMillis() + "_" + f.name.hashCode().toUInt() + ".img")
            if (f.renameTo(dst) || runCatching { f.copyTo(dst); f.delete() }.isSuccess) runCatching { process(dst, Focus.CENTER) }
        }
    }

    fun setFocus(c: Context, shown: File, focus: Focus) {
        app = c.applicationContext
        val s = File(src(), shown.nameWithoutExtension + ".img")
        if (s.exists()) runCatching { process(s, focus) }
        reload(); show(_list.value.indexOf(shown).coerceAtLeast(0))
    }

    fun remove(c: Context, shown: File) {
        app = c.applicationContext
        shown.delete(); File(src(), shown.nameWithoutExtension + ".img").delete()
        reload(); show(prefs().getInt("index", 0))
    }

    /** crop a square at [focus], scale to SIZE, apply the Dark treatment, save as <name>.jpg */
    private fun process(original: File, focus: Focus) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, opts)
        var sample = 1
        while (minOf(opts.outWidth, opts.outHeight) / (sample * 2) >= SIZE) sample *= 2
        val bmp = BitmapFactory.decodeFile(original.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
        val s = minOf(bmp.width, bmp.height)
        val x = (bmp.width - s) / 2
        val y = when (focus) { Focus.TOP -> 0; Focus.CENTER -> (bmp.height - s) / 2; Focus.BOTTOM -> bmp.height - s }
        val sq = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, x, y, s, s), SIZE, SIZE, true)
        val px = IntArray(SIZE * SIZE); sq.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        for (j in 0 until SIZE) for (i in 0 until SIZE) {
            val c = px[j * SIZE + i]
            px[j * SIZE + i] = PhotoMath.darkPixel((c shr 16) and 255, (c shr 8) and 255, c and 255, i / SIZE.toFloat(), j / SIZE.toFloat())
        }
        val out = Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888)
        File(dir(), original.nameWithoutExtension + ".jpg").outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }
}
