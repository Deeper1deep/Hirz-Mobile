package com.deeper.hirz.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard
import android.app.Notification
import com.deeper.hirz.system.Health
import com.deeper.hirz.system.CrashGuard

/**
 * Keeps the content of a locked app's notifications off the lock screen.
 * The notification is cancelled while the app is locked; nothing is stored,
 * copied or sent anywhere.
 */
class HirzNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        CrashGuard.run(this, "notification listener connected") {
            connected = this
            if (HirzStore.get(this).current.duressActive) sweep()
        }
    }

    override fun onListenerDisconnected() {
        connected = null
        Health.checkSoon(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        CrashGuard.run(this, "notification posted") { handle(sbn) }
    }

    private fun handle(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        if (packageName == this.packageName) return
        val store = HirzStore.get(this)
        val state = store.current
        if (state.duressActive || state.damaged) {
            // Put away, not removed: it comes back later. Calls and alarms are left to ring.
            val category = sbn.notification?.category
            if (sbn.isClearable && category != Notification.CATEGORY_CALL && category != Notification.CATEGORY_ALARM) {
                runCatching { snoozeNotification(sbn.key, DURESS_SNOOZE_MS) }
            }
            return
        }
        if (!state.hideNotificationContent) return
        if (!state.isLocked(packageName)) return
        // A guest sees no content from apps that are not theirs, whatever the owner allowed.
        val guestMayNot = Guest.isActive(state) && packageName !in state.guestApps
        if (packageName in state.notificationExceptions && !guestMayNot) return
        // Ongoing notifications cannot be cancelled by a listener, so they are left alone.
        if (!sbn.isClearable) return
        if (LockGuard.isUnlocked(packageName)) return
        if (runCatching { cancelNotification(sbn.key) }.isSuccess) {
            store.logAsync(ActivityEntry.Kind.NOTIFICATION_HIDDEN, packageName)
        }
    }

    companion object {
        private const val DURESS_SNOOZE_MS = 15 * 60_000L

        @Volatile
        private var connected: HirzNotificationService? = null

        /** Deals with what is already showing. Nothing happens without notification access. */
        fun sweep() {
            val service = connected ?: return
            runCatching { service.activeNotifications.orEmpty().forEach { service.onNotificationPosted(it) } }
        }
    }
}
