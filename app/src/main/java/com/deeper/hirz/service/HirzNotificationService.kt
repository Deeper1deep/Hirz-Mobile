package com.deeper.hirz.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard
import android.app.Notification
import com.deeper.hirz.system.HirzNotifier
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
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        CrashGuard.run(this, "notification posted") { handle(sbn) }
    }

    private fun handle(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        if (packageName == this.packageName) return
        val store = HirzStore.get(this)
        val state = store.current
        if (state.duressActive) {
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
        val label = runCatching {
            val manager = packageManager
            manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        val hidden = replaceThenCancel(
            post = { HirzNotifier.showHiddenNotice(this, label, packageName) },
            cancel = { cancelNotification(sbn.key) },
        )
        if (hidden) store.logAsync(ActivityEntry.Kind.NOTIFICATION_HIDDEN, packageName)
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

/**
 * Cancels the original only after its replacement is up, so nothing is silently lost.
 * True only when both happened.
 */
internal fun replaceThenCancel(post: () -> Boolean, cancel: () -> Unit): Boolean =
    runCatching(post).getOrDefault(false) && runCatching(cancel).isSuccess
