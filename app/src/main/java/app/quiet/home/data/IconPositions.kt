package app.quiet.home.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Where each app's icon is on screen, so the system's swipe-home animation can shrink an app back
 * into its own icon. Keeps the icons' live layout and measures when asked, undoing the home
 * screen's own "sink back" scale (it is still sunk while the app is open).
 * Priority: 3 = icon on the home grid or dock, 2 = app inside a big folder, 1 = folder tile holding it.
 */
object IconPositions {
    private class Spot(val owner: Any, val coords: LayoutCoordinates, val priority: Int, val iconPx: Float)
    private val spots = ConcurrentHashMap<String, MutableList<Spot>>()

    /** current scale of the whole home screen around the screen centre (Motion.homeDepth) */
    @Volatile var depthScale = 1f
    @Volatile var screenW = 0
    @Volatile var screenH = 0

    fun put(pkg: String, owner: Any, coords: LayoutCoordinates, priority: Int, iconPx: Float = 0f) {
        val list = spots.getOrPut(pkg) { java.util.Collections.synchronizedList(mutableListOf()) }
        synchronized(list) { list.removeAll { it.owner === owner }; list.add(Spot(owner, coords, priority, iconPx)) }
    }

    fun remove(pkg: String, owner: Any) {
        spots[pkg]?.let { l -> synchronized(l) { l.removeAll { it.owner === owner } } }
    }

    /** on the main thread: best visible spot for [pkg] in screen pixels, or null */
    private fun measure(pkg: String): Rect? {
        val l = spots[pkg] ?: return null
        val s = depthScale.takeIf { it > 0.01f } ?: 1f
        val cx = screenW / 2f; val cy = screenH / 2f
        val cands = synchronized(l) { l.toList() }.sortedByDescending { it.priority }
        for (sp in cands) {
            if (!sp.coords.isAttached) continue
            var b = sp.coords.boundsInWindow()
            if (b.width <= 0f) continue
            // the icon itself: a square of the icon's size centred in its slot
            if (sp.iconPx > 0f && sp.iconPx < minOf(b.width, b.height)) {
                val h = sp.iconPx * depthScale / 2f
                b = androidx.compose.ui.geometry.Rect(b.center.x - h, b.center.y - h, b.center.x + h, b.center.y + h)
            }
            val r = Rect(
                (cx + (b.left - cx) / s).toInt(), (cy + (b.top - cy) / s).toInt(),
                (cx + (b.right - cx) / s).toInt(), (cy + (b.bottom - cy) / s).toInt(),
            )
            if (screenW > 0 && (r.right <= 0 || r.left >= screenW)) continue    // on another page
            return r
        }
        return null
    }

    /** from any thread (the provider runs on a binder thread) */
    fun get(pkg: String): Rect? {
        if (Looper.myLooper() == Looper.getMainLooper()) return measure(pkg)
        var out: Rect? = null
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post { out = runCatching { measure(pkg) }.getOrNull(); done.countDown() }
        done.await(150, TimeUnit.MILLISECONDS)
        return out
    }
}

/** content://app.quiet.home.icons/<package> -> one row (left, top, right, bottom), or no rows */
class IconPositionProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val c = MatrixCursor(arrayOf("left", "top", "right", "bottom"))
        val pkg = uri.lastPathSegment ?: return c
        IconPositions.get(pkg)?.let { c.addRow(arrayOf(it.left, it.top, it.right, it.bottom)) }
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
