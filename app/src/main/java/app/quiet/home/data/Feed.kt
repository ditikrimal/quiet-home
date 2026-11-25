package app.quiet.home.data

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Google Discover to the left of the first page, through the Google app's launcher overlay service
 * (the same "launcherclient" protocol Pixel Launcher uses). Google only serves system launchers,
 * which Quiet Home is (priv-app).
 *
 * Raw binder calls; transaction codes follow ILauncherOverlay's method order.
 */
class Feed(private val activity: Activity) {
    /** 0 = closed .. 1 = fully open, reported back by the overlay while it moves */
    val progress = MutableStateFlow(0f)
    val available = MutableStateFlow(false)

    private var overlay: IBinder? = null
    private var bound = false
    private var attached = false
    private var state = 0
    private var scrolling = false

    private val callback = object : Binder(CALLBACK) {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == INTERFACE_TRANSACTION) { reply?.writeString(CALLBACK); return true }
            data.enforceInterface(CALLBACK)
            when (code) {
                1 -> progress.value = data.readFloat().coerceIn(0f, 1f)   // overlayScrollChanged
                2 -> { val s = data.readInt(); if (s and 1 == 0) progress.value = 0f } // overlayStatusChanged
            }
            return true
        }
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            overlay = service
            available.value = true
            if (attached) attach()
        }
        override fun onServiceDisconnected(name: ComponentName) { overlay = null; available.value = false }
    }

    private fun intent(ctx: Context) = Intent(ACTION).setPackage(GSA).setData(
        Uri.parse("app://${ctx.packageName}:${android.os.Process.myUid()}").buildUpon()
            .appendQueryParameter("v", "7").appendQueryParameter("cv", "9").build())

    fun connect() {
        if (bound) return
        bound = runCatching { activity.bindService(intent(activity), conn, Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT) }
            .onFailure { Log.w(TAG, "bind", it) }.getOrDefault(false)
        if (!bound) available.value = false
    }

    /** call once the activity window has a token (onAttachedToWindow) */
    fun windowAttached() { attached = true; attach() }

    private fun attach() {
        val o = overlay ?: return
        val lp = activity.window?.attributes ?: return
        if (lp.token == null) return
        val b = Bundle().apply {
            putParcelable("layout_params", lp)
            putParcelable("configuration", activity.resources.configuration)
            putInt("client_options", 1 or 4) // overlay on, prewarm
        }
        call(o, 14) { it.writeInt(1); b.writeToParcel(it, 0); it.writeStrongBinder(callback) } // windowAttached2
        call(o, 16) { it.writeInt(state) }                                                     // setActivityState
    }

    /** activity flags: 1 = started, 2 = resumed */
    fun setState(s: Int) { state = s; overlay?.let { o -> call(o, 16) { it.writeInt(s) } } }

    fun startScroll() { if (!scrolling) { scrolling = true; overlay?.let { call(it, 1) {} } } }
    fun scroll(p: Float) { overlay?.let { o -> call(o, 2) { it.writeFloat(p.coerceIn(0f, 1f)) } } }
    fun endScroll() { if (scrolling) { scrolling = false; overlay?.let { call(it, 3) {} } } }
    fun open() { overlay?.let { o -> call(o, 9) { it.writeInt(1) } } }    // animate
    fun close() { overlay?.let { o -> call(o, 6) { it.writeInt(1) } } }

    fun detach(changingConfig: Boolean) {
        attached = false
        overlay?.let { o -> call(o, 5) { it.writeInt(if (changingConfig) 1 else 0) } }
    }

    fun disconnect() {
        if (bound) runCatching { activity.unbindService(conn) }
        bound = false; overlay = null; available.value = false
    }

    private fun call(o: IBinder, code: Int, write: (Parcel) -> Unit) {
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(OVERLAY)
            write(p)
            o.transact(code, p, null, IBinder.FLAG_ONEWAY)
        } catch (t: Throwable) {
            Log.w(TAG, "overlay call $code", t)
        } finally { p.recycle() }
    }

    companion object {
        /** the live feed of the running home activity (null when Google app is missing) */
        @Volatile var current: Feed? = null
        private const val TAG = "QH.Feed"
        const val GSA = "com.google.android.googlequicksearchbox"
        private const val ACTION = "com.android.launcher3.WINDOW_OVERLAY"
        private const val OVERLAY = "com.google.android.libraries.launcherclient.ILauncherOverlay"
        private const val CALLBACK = "com.google.android.libraries.launcherclient.ILauncherOverlayCallback"
    }
}
