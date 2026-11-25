package app.quiet.home.data

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

private val ITEM = Regex("""<item\s+component="ComponentInfo\{([^/}]+)/([^}]+)\}"\s+drawable="([^"]+)"""")

/** appfilter.xml → map of "pkg/fully.qualified.Activity" to drawable name. */
fun parseAppFilter(xml: String): Map<String, String> = ITEM.findAll(xml).associate { m ->
    val (pkg, cls, drawable) = m.destructured
    val full = if (cls.startsWith(".")) pkg + cls else cls
    "$pkg/$full" to drawable
}

/**
 * Icons from an installed icon pack (any ADW-style pack), falling back to the app's own icon.
 * [NOTHING_MONO] is Nothing's own "themed icons" look: each app's monochrome layer in the
 * system neutral colours on the system icon shape (apps without one get a generated mask).
 */
class IconPack(private val ctx: Context, val pkg: String?) {
    private val nothing = pkg == NOTHING_MONO
    private val cache = LruCache<String, ImageBitmap>(200)
    private val res by lazy { pkg?.takeIf { !nothing }?.let { runCatching { ctx.packageManager.getResourcesForApplication(it) }.getOrNull() } }
    private val map: Map<String, String> by lazy { res?.let { r ->
        runCatching { r.assets.open("appfilter.xml").bufferedReader().use { parseAppFilter(it.readText()) } }.getOrNull()
    } ?: emptyMap() }

    fun icon(component: String, sizePx: Int): ImageBitmap {
        val key = "$component@$sizePx"
        cache.get(key)?.let { return it }
        val d = if (nothing) null else packIcon(component)
        val drawn = when {
            nothing -> appIcon(component)?.let { themed(it, sizePx) }
            d != null -> toBitmap(d, sizePx)
            // an app the halftone pack doesn't have: make its halftone the same way the pack was made
            halftonePack -> appIcon(component)?.let { halftone(it, sizePx) }
            else -> appIcon(component)?.let { toBitmap(it, sizePx) }
        }
        val bmp = (drawn ?: Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)).asImageBitmap()
        cache.put(key, bmp)
        return bmp
    }

    private val halftonePack = pkg?.contains("halftone") == true
    private val monoPack = pkg?.contains("mono") == true

    /** the app's logo as the pack builder found it (dotify.py classify/logo), then Halftone dots */
    private fun halftone(d: Drawable, size: Int): Bitmap {
        val n = 216
        val logo = IntArray(n * n)
        var whiteDropped = 0
        var onWhite = false
        if (d is AdaptiveIconDrawable && d.foreground != null) {
            val fg = layer(d.foreground, n); val bg = d.background?.let { layer(it, n) }
            val fgCov = fg.count { (it ushr 24) > 3 } / (n * n).toFloat()
            val (br, bgL, bgS) = bg?.let { avgHls(it) } ?: Triple(0, 0f, 0f)
            onWhite = fgCov >= 0.01f && bgL > 0.85f
            val fgWhite = fg.filter { (it ushr 24) > 128 }.let { o -> o.isNotEmpty() && o.count { white(it) } > o.size * 0.85f }
            for (i in logo.indices) logo[i] = when {
                fgCov < 0.01f && bg != null -> if (inCircle(i, n)) bg[i].let { if (white(it)) 0 else it } else 0   // fill
                bgL > 0.85f -> fg[i].let { if (white(it)) { whiteDropped++; 0 } else it }                              // on white
                bgL >= 0.2f && bgS >= 0.15f && fgWhite -> ((fg[i] ushr 24) shl 24) or (br and 0xFFFFFF)               // white glyph takes plate colour
                else -> fg[i]                                                                                            // own colours
            }
        } else {
            val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, n, n); d.draw(Canvas(b)); b.getPixels(logo, 0, n, 0, 0, n, n)
            for (i in logo.indices) if (white(logo[i])) { logo[i] = 0; whiteDropped++ }
        }
        // too little logo left once white is dropped (Google Clock: white face, thin blue hands): keep the whole
        // icon including its white, cropped to a circle, so the face itself becomes dots
        val kept = logo.count { (it ushr 24) > 128 }
        if (kept < n * n * 0.15f && (whiteDropped > kept || onWhite)) {
            val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, n, n); d.draw(Canvas(b)); b.getPixels(logo, 0, n, 0, 0, n, n)
            for (i in logo.indices) if (!inCircle(i, n)) logo[i] = 0
        }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (dot in Halftone.dots(logo, n, monoPack)) { p.color = dot.color; c.drawCircle(dot.x * size, dot.y * size, dot.r * size, p) }
        return out
    }

    /** an adaptive layer as drawn on screen: the middle 72 of its 108 */
    private fun layer(l: Drawable, n: Int): IntArray {
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val extra = (n * 0.25f).toInt()
        l.setBounds(-extra, -extra, n + extra, n + extra); l.draw(Canvas(b))
        return IntArray(n * n).also { b.getPixels(it, 0, n, 0, 0, n, n) }
    }

    private fun white(c: Int) = (c ushr 24) > 0 && ((c shr 16) and 255) > 230 && ((c shr 8) and 255) > 230 && (c and 255) > 230
    private fun inCircle(i: Int, n: Int): Boolean { val x = i % n - n / 2f + .5f; val y = i / n - n / 2f + .5f; return x * x + y * y < n * n / 4f }

    /** average colour of the opaque pixels, with its HLS lightness and saturation */
    private fun avgHls(px: IntArray): Triple<Int, Float, Float> {
        var r = 0L; var g = 0L; var b = 0L; var k = 0
        for (c in px) if ((c ushr 24) > 128) { r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255; k++ }
        if (k == 0) return Triple(0, 0f, 0f)
        val rf = r / k / 255f; val gf = g / k / 255f; val bf = b / k / 255f
        val mx = maxOf(rf, gf, bf); val mn = minOf(rf, gf, bf); val l = (mx + mn) / 2
        val s = if (mx == mn) 0f else if (l <= 0.5f) (mx - mn) / (mx + mn) else (mx - mn) / (2 - mx - mn)
        return Triple((0xFF shl 24) or ((r / k).toInt() shl 16) or ((g / k).toInt() shl 8) or (b / k).toInt(), l, s)
    }

    private fun packIcon(component: String): Drawable? {
        val r = res ?: return null
        val name = map[component] ?: map.entries.firstOrNull { it.key.substringBefore('/') == component.substringBefore('/') }?.value ?: return null
        val id = r.getIdentifier(name, "drawable", pkg)
        return if (id != 0) runCatching { r.getDrawable(id, null) }.getOrNull() else null
    }

    private fun appIcon(component: String): Drawable? {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val (p, c) = component.split('/', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val info = la.getActivityList(p, Process.myUserHandle()).firstOrNull { it.componentName.className == c }
            ?: la.getActivityList(p, Process.myUserHandle()).firstOrNull()
        return info?.getIcon(ctx.resources.displayMetrics.densityDpi)
    }

    private fun toBitmap(d: Drawable, size: Int): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size); d.draw(Canvas(b))
        return b
    }

    /** Nothing's monochrome style: dark plate in the system shape, light glyph (inverted in light theme). */
    private fun themed(d: Drawable, size: Int): Bitmap {
        val night = (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dark = ctx.getColor(android.R.color.system_neutral1_900)
        val light = ctx.getColor(android.R.color.system_neutral1_50)
        val bg = if (night) dark else light
        val fg = if (night) light else dark
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val shape = AdaptiveIconDrawable(null, null).iconMask
        val m = android.graphics.Matrix().apply { setScale(size / 100f, size / 100f) }
        val path = android.graphics.Path(shape).apply { transform(m) }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        val mono = (d as? AdaptiveIconDrawable)?.monochrome
        val fgLayer = (d as? AdaptiveIconDrawable)?.foreground
        val extra = (size * 0.25f).toInt()   // adaptive layers are 108dp; the visible part is the middle 72dp
        var glyph: Bitmap? = null
        // 1) the app's monochrome layer, 2) its foreground silhouette; each forced to one colour
        for (layer in listOfNotNull(mono, fgLayer)) {
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val g = Canvas(b)
            layer.setBounds(-extra, -extra, size + extra, size + extra)
            layer.draw(g)
            g.drawColor(fg, PorterDuff.Mode.SRC_IN)
            // a layer that covers most of the plate is a picture, not a glyph -> try the next way
            if (coverage(b) < 0.5f) { glyph = b; break }
        }
        // 3) anything else: the parts that stand out from the icon's main colour
        if (glyph == null) {
            glyph = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val inset = (size * 0.2f).toInt()
            d.setBounds(inset, inset, size - inset, size - inset); d.draw(Canvas(glyph))
            glyphFromContrast(glyph, fg)
        }
        c.save(); c.clipPath(path); c.drawBitmap(glyph, 0f, 0f, null); c.restore()
        return out
    }

    /** share of the square covered by mostly-opaque pixels */
    private fun coverage(b: Bitmap): Float {
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { (it ushr 24) > 128 }.toFloat() / px.size
    }

    /** Turns a flat legacy icon into a one-colour glyph: alpha = distance from its average luminance. */
    private fun glyphFromContrast(b: Bitmap, fg: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        fun lum(c: Int) = (0.2126f * (c shr 16 and 255) + 0.7152f * (c shr 8 and 255) + 0.0722f * (c and 255)) / 255f
        var sum = 0f; var n = 0
        for (c in px) if ((c ushr 24) > 128) { sum += lum(c); n++ }
        if (n == 0) return
        val mean = sum / n
        // whole icon is one flat shape (e.g. a white glyph with no plate): keep its silhouette
        var spread = 0f
        for (c in px) if ((c ushr 24) > 128) spread += kotlin.math.abs(lum(c) - mean)
        val flat = spread / n < 0.06f
        val rgb = fg and 0xFFFFFF
        for (i in px.indices) {
            val c = px[i]; val a = (c ushr 24) / 255f
            val v = if (flat) a else ((kotlin.math.abs(lum(c) - mean) - 0.16f) / 0.1f).coerceIn(0f, 1f) * a   // stencil: soft edge, no grey shades
            px[i] = ((v * 255).toInt() shl 24) or rgb
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    companion object {
        /** pack id for Nothing's built-in monochrome icons */
        const val NOTHING_MONO = "nothing"
    }
}
