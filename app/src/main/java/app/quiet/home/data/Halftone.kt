package app.quiet.home.data

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The halftone pack's recipe (iconpack/variants.py `halftone`), so any app the pack doesn't cover
 * gets the same look: the logo is cropped to its bounds, split into an 18x18 grid, and each cell
 * becomes one dot whose size follows how deep inside the shape it is (big in the core, small at the
 * edges) and whose colour is the logo's colour there, lifted for a dark background.
 */
object Halftone {
    /** x, y and r are fractions of the icon size */
    data class Dot(val x: Float, val y: Float, val r: Float, val color: Int)

    private const val BONE = 0xFFECEAE4.toInt()
    private const val GRID = 18
    private const val FILL = 0.72f

    /** [px] is an n x n ARGB image of the logo (transparent around it) */
    fun dots(px: IntArray, n: Int, mono: Boolean, grid: Int = GRID, fill: Float = FILL): List<Dot> {
        // bounds of the logo, then a square around them
        var x0 = n; var y0 = n; var x1 = -1; var y1 = -1
        for (y in 0 until n) for (x in 0 until n) if ((px[y * n + x] ushr 24) > 76) {
            if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
        }
        if (x1 < 0) return emptyList()
        val side = max(x1 - x0 + 1, y1 - y0 + 1).toFloat()
        val sx = (x0 + x1 + 1) / 2f - side / 2; val sy = (y0 + y1 + 1) / 2f - side / 2
        val step = side / grid

        val cov = FloatArray(grid * grid)
        val col = IntArray(grid * grid)
        for (j in 0 until grid) for (i in 0 until grid) {
            var a = 0f; var cnt = 0; var r = 0L; var g = 0L; var b = 0L; var solid = 0
            val ax = (sx + i * step).toInt(); val bx = (sx + (i + 1) * step).toInt()
            val ay = (sy + j * step).toInt(); val by = (sy + (j + 1) * step).toInt()
            for (y in ay until max(by, ay + 1)) for (x in ax until max(bx, ax + 1)) {
                cnt++
                if (x !in 0 until n || y !in 0 until n) continue
                val c = px[y * n + x]; val al = c ushr 24
                a += al / 255f
                if (al > 127) { solid++; r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255 }
            }
            cov[j * grid + i] = if (cnt == 0) 0f else a / cnt
            col[j * grid + i] = if (solid > 0) rgb((r / solid).toInt(), (g / solid).toInt(), (b / solid).toInt()) else 0
        }
        val depth = blur(cov, grid, 1.6f)

        val out = ArrayList<Dot>()
        val pitch = fill / grid; val o = (1 - fill) / 2
        for (j in 0 until grid) for (i in 0 until grid) {
            val c = cov[j * grid + i]
            if (c < 0.12f) continue
            val t = (((0.35f * c + depth[j * grid + i]) - 0.30f) / 0.80f).coerceIn(0f, 1f)
            val r = max(0.07f + 0.39f * t.pow(1.6f), 0.34f * min(1f, c * 1.3f)) * pitch
            val color = if (mono) BONE else boost(col[j * grid + i].takeIf { it != 0 } ?: BONE)
            out += Dot(o + (i + 0.5f) * pitch, o + (j + 0.5f) * pitch, r, color)
        }
        return out
    }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /** separable gaussian on the grid, edges extended (like PIL) */
    private fun blur(v: FloatArray, n: Int, sigma: Float): FloatArray {
        val rad = (sigma * 3).toInt()
        val k = FloatArray(2 * rad + 1) { exp(-((it - rad) * (it - rad)) / (2 * sigma * sigma)) }
        val sum = k.sum(); for (q in k.indices) k[q] /= sum
        val tmp = FloatArray(n * n); val out = FloatArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            var s = 0f; for (q in -rad..rad) s += k[q + rad] * v[y * n + (x + q).coerceIn(0, n - 1)]; tmp[y * n + x] = s
        }
        for (y in 0 until n) for (x in 0 until n) {
            var s = 0f; for (q in -rad..rad) s += k[q + rad] * tmp[(y + q).coerceIn(0, n - 1) * n + x]; out[y * n + x] = s
        }
        return out
    }

    /** dotify.py boost: dark/grey parts become bone; colours a touch more saturated, mid lightness */
    private fun boost(c: Int): Int {
        val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        var l = (mx + mn) / 2
        var s = if (mx == mn) 0f else if (l <= 0.5f) (mx - mn) / (mx + mn) else (mx - mn) / (2 - mx - mn)
        val h = if (mx == mn) 0f else when (mx) {
            r -> ((g - b) / (mx - mn)).let { if (it < 0) it + 6 else it } / 6f
            g -> ((b - r) / (mx - mn) + 2) / 6f
            else -> ((r - g) / (mx - mn) + 4) / 6f
        }
        if (l < 0.4f && s < 0.35f) return BONE
        if (s > 0.2f) { s = min(1f, s * 1.15f); l = l.coerceIn(0.42f, 0.68f) }
        // HLS back to RGB
        val m2 = if (l <= 0.5f) l * (1 + s) else l + s - l * s
        val m1 = 2 * l - m2
        fun v(hh: Float): Float {
            val x = ((hh % 1f) + 1f) % 1f
            return when { x < 1 / 6f -> m1 + (m2 - m1) * x * 6; x < 0.5f -> m2; x < 2 / 3f -> m1 + (m2 - m1) * (2 / 3f - x) * 6; else -> m1 }
        }
        return if (s == 0f) rgb((l * 255).toInt(), (l * 255).toInt(), (l * 255).toInt())
        else rgb((v(h + 1 / 3f) * 255).toInt(), (v(h) * 255).toInt(), (v(h - 1 / 3f) * 255).toInt())
    }
}
