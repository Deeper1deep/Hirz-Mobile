package com.deeper.hirz.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.Trust

/**
 * Watches which app came to the front. If it is locked, Hirz draws its own lock
 * screen over it. Nothing is read from the screen content; only the package
 * name of the window that just changed.
 */
class HirzAccessibilityService : AccessibilityService() {

    private var lastPackage: String? = null
    private var lastAt: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return

        val store = HirzStore.get(this)
        val state = store.current
        if (!state.isLocked(packageName)) return
        if (LockGuard.isUnlocked(packageName)) return
        if (Trust.shouldBypass(this, state, packageName)) return

        val now = System.currentTimeMillis()
        if (packageName == lastPackage && now - lastAt < 1200) return
        lastPackage = packageName
        lastAt = now

        store.log(com.deeper.hirz.data.ActivityEntry.Kind.AUTO_LOCK, packageName)
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra(LockActivity.EXTRA_PACKAGE, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    override fun onInterrupt() = Unit
}
