package com.deeper.hirz.service

import com.deeper.hirz.ui.Session
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.data.ActivityEntry
import android.content.pm.PackageManager
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.system.CrashGuard

/**
 * Watches which app came to the front. If it is locked, Hirz draws its own lock
 * screen over it. Nothing is read from the screen content; only the package
 * name of the window that just changed.
 */
class HirzAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        CrashGuard.run(this, "window event") { handle(event) }
    }

    private fun handle(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return
        if (packageName == homePackage) Session.onHomeScreen()

        val store = HirzStore.get(this)
        val state = store.current
        if (!state.isLocked(packageName)) return
        val guest = Guest.isActive(state)
        if (guest && packageName in state.guestApps) {
            Guest.seen()
            return
        }
        if (LockGuard.isUnlocked(packageName)) return
        // Trusted places and hours are for the owner, not for a guest or under duress.
        if (!guest && !state.duressActive && Trust.shouldBypass(this, state, packageName)) return
        if (LockPresence.isShowing(packageName)) return
        // Hirz has been crashing: better an open app than a phone the owner cannot use.
        if (CrashGuard.isPaused(this)) return

        if (LockPresence.request(packageName)) {
            store.logAsync(ActivityEntry.Kind.AUTO_LOCK, packageName)
        }
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra(LockActivity.EXTRA_PACKAGE, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private val homePackage: String? by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        CrashGuard.run(this, "service stop") { HirzStore.get(this).flush() }
        super.onDestroy()
    }
}
