package app.quiet.home.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Torch and Do not disturb state, kept in sync with changes made anywhere else. */
object Toggles {
    private val _torch = MutableStateFlow(false)
    val torch: StateFlow<Boolean> = _torch
    private val _dnd = MutableStateFlow(false)
    val dnd: StateFlow<Boolean> = _dnd
    private var cam: CameraManager? = null
    private var flashId: String? = null

    fun start(c: Context) {
        if (cam != null) return
        val cm = c.getSystemService(CameraManager::class.java)
        cam = cm
        flashId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val ch = cm.getCameraCharacteristics(id)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
        cm.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) { if (id == flashId) _torch.value = enabled }
        }, Handler(Looper.getMainLooper()))
        refreshDnd(c)
    }

    fun setTorch(on: Boolean) { flashId?.let { id -> runCatching { cam?.setTorchMode(id, on) } } }

    fun refreshDnd(c: Context) {
        _dnd.value = c.getSystemService(NotificationManager::class.java).currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
    }

    fun setDnd(c: Context, on: Boolean) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) {
            c.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        refreshDnd(c)
    }
}
