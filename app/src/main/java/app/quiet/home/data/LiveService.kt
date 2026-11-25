package app.quiet.home.data

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Notification access is what lets the launcher see media sessions, Do not disturb and notification dots. */
class LiveService : NotificationListenerService() {
    override fun onListenerConnected() {
        Media.restart(this)
        Toggles.refreshDnd(this)
        refreshDots()
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) = Toggles.refreshDnd(this)
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refreshDots()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refreshDots()

    /** apps with at least one notification the user would see as "unread" (not ongoing, not a group summary) */
    private fun refreshDots() {
        val list = runCatching { activeNotifications }.getOrNull() ?: return
        NotificationDots.set(list.filter { n ->
            n.isClearable && !n.isOngoing && (n.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
        }.map { it.packageName }.toSet())
    }
}
