package app.quiet.home.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class MediaInfo(
    val title: String, val artist: String, val art: ImageBitmap?, val playing: Boolean,
    /** position at [stamp] (elapsedRealtime); extrapolate with [speed] while playing */
    val position: Long, val stamp: Long, val speed: Float, val duration: Long, val pkg: String,
) {
    fun positionNow(): Long = if (!playing) position else
        (position + ((SystemClock.elapsedRealtime() - stamp) * speed).toLong()).coerceAtMost(if (duration > 0) duration else Long.MAX_VALUE)
}

/** The active media session (needs LiveService notification access). */
object Media {
    private val _state = MutableStateFlow<MediaInfo?>(null)
    val state: StateFlow<MediaInfo?> = _state
    private var ctx: Context? = null
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastArtKey: Any? = null
    private var lastArt: ImageBitmap? = null

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(s: PlaybackState?) = publish()
        override fun onSessionDestroyed() = pick()
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { pick() }

    fun start(c: Context) {
        if (ctx != null) return
        ctx = c.applicationContext
        try {
            val m = c.getSystemService(MediaSessionManager::class.java)
            m.addOnActiveSessionsChangedListener(sessions, ComponentName(c, LiveService::class.java), handler)
            pick()
        } catch (_: SecurityException) { ctx = null }   // access not granted yet; LiveService retries on connect
    }

    fun restart(c: Context) {
        runCatching { c.getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessions) }
        ctx = null; start(c)
    }

    /** every active session we listen to, so a paused app that starts playing is noticed at once */
    private val watched = mutableListOf<MediaController>()
    private val watchCb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(s: PlaybackState?) = pick()
        override fun onMetadataChanged(m: MediaMetadata?) = pick()
    }

    private fun pick() {
        val c = ctx ?: return
        val list = try {
            c.getSystemService(MediaSessionManager::class.java).getActiveSessions(ComponentName(c, LiveService::class.java))
        } catch (_: SecurityException) { emptyList() }
        watched.forEach { runCatching { it.unregisterCallback(watchCb) } }
        watched.clear()
        list.forEach { it.registerCallback(watchCb, handler); watched += it }
        // system sessions (e.g. Nothing's own, always STOPPED with no track) must not hide a paused player
        val usable = list.filter { it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) != null }
        val next = usable.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: usable.firstOrNull { it.sessionToken == controller?.sessionToken }   // keep the last one used
            ?: usable.firstOrNull { it.packageName == TUNE }
            ?: usable.firstOrNull()
        if (next?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = next
            next?.registerCallback(cb, handler)
        }
        publish()
    }

    private fun publish() {
        val mc = controller
        val md = mc?.metadata
        if (mc == null || md == null) { _state.value = null; return }
        val bmp: Bitmap? = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        // metadata hands back a fresh Bitmap each call; key the cache by track instead of identity
        val key = listOf(md.getString(MediaMetadata.METADATA_KEY_TITLE), md.getString(MediaMetadata.METADATA_KEY_ARTIST), md.getString(MediaMetadata.METADATA_KEY_ALBUM), bmp?.width)
        if (key != lastArtKey) { lastArtKey = key; lastArt = bmp?.let { Bitmap.createScaledBitmap(it, 192, 192, true).asImageBitmap() } }
        val s = mc.playbackState
        _state.value = MediaInfo(
            title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown",
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            art = lastArt,
            playing = s?.state == PlaybackState.STATE_PLAYING,
            position = s?.position ?: 0, stamp = s?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            speed = s?.playbackSpeed ?: 1f,
            duration = md.getLong(MediaMetadata.METADATA_KEY_DURATION), pkg = mc.packageName,
        )
    }

    fun toggle(c: Context) {
        val mc = controller ?: return open(c)   // nothing to control: open Tune instead
        if (mc.playbackState?.state == PlaybackState.STATE_PLAYING) mc.transportControls.pause() else mc.transportControls.play()
    }
    fun prev() { controller?.transportControls?.skipToPrevious() }
    fun next() { controller?.transportControls?.skipToNext() }
    fun seek(ms: Long) { controller?.transportControls?.seekTo(ms) }

    /** the player's own screen; the launcher is in front, so it may start the player's activity */
    fun open(c: Context) {
        val mc = controller
        val pi = mc?.sessionActivity
        if (pi != null) {
            val opts = android.app.ActivityOptions.makeBasic().apply {
                if (android.os.Build.VERSION.SDK_INT >= 34)
                    setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }.toBundle()
            if (runCatching { pi.send(c, 0, null, null, null, null, opts) }.isSuccess) return
        }
        val pkg = mc?.packageName ?: TUNE
        c.packageManager.getLaunchIntentForPackage(pkg)?.let { c.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private const val TUNE = "app.tune.music"
}
