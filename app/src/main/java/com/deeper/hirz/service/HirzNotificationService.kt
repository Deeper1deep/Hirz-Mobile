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
        if (LockGuard.isUnlocked(packageName)) return
        val label = runCatching {
            val manager = packageManager
            manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        runCatching { cancelNotification(sbn.key) }
        // Put a content-free notice in its place, so nothing is silently lost.
        HirzNotifier.showHiddenNotice(this, label, packageName)
        store.log(ActivityEntry.Kind.NOTIFICATION_HIDDEN, packageName)
    }
}
