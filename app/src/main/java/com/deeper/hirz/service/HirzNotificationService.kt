package com.deeper.hirz.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.system.HirzNotifier

/**
 * Keeps the content of a locked app's notifications off the lock screen.
 * The notification is cancelled while the app is locked; nothing is stored,
 * copied or sent anywhere.
 */
class HirzNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        if (packageName == this.packageName) return
        val store = HirzStore.get(this)
        val state = store.current
        if (!state.hideNotificationContent) return
        if (!state.isLocked(packageName)) return
        if (packageName in state.notificationExceptions) return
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
}

/**
 * Cancels the original only after its replacement is up, so nothing is silently lost.
 * True only when both happened.
 */
internal fun replaceThenCancel(post: () -> Boolean, cancel: () -> Unit): Boolean =
    runCatching(post).getOrDefault(false) && runCatching(cancel).isSuccess
