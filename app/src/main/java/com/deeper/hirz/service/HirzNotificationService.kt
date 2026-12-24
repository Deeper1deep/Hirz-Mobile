package com.deeper.hirz.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockGuard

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
        runCatching { cancelNotification(sbn.key) }
        store.log(ActivityEntry.Kind.NOTIFICATION_HIDDEN, packageName)
    }
}
