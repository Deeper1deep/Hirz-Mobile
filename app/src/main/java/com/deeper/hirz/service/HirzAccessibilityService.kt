package com.deeper.hirz.service

import com.deeper.hirz.ui.Session
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.data.ActivityEntry
import android.content.pm.PackageManager
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.VisibleForTesting
import com.deeper.hirz.lock.LockCover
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

    private val handler = Handler(Looper.getMainLooper())

    @VisibleForTesting
    internal val cover by lazy { LockCover(this) }

    /**
     * An app whose window came up while its lock screen still counted as in front. If the
     * lock screen then goes away, that was the app taking its place, not a late event.
     */
    private var passedOver: String? = null

    private val recheck = Runnable {
        CrashGuard.run(this, "lock recheck") {
            val app = passedOver ?: return@run
            println("DIAG recheck $app")
            passedOver = null
            // A lock screen started now would wake a phone that has just been switched off.
            if (getSystemService(PowerManager::class.java).isInteractive) guard(app)
        }
    }

    private val watcher = object : LockPresence.Watcher {
        override fun onLeft() {
            handler.removeCallbacks(recheck)
            if (passedOver != null) handler.postDelayed(recheck, RECHECK_MS)
        }

        override fun onDrawn() = cover.remove()

        override fun onDismissed() {
            passedOver = null
            handler.removeCallbacks(recheck)
            cover.remove()
        }
    }

    override fun onCreate() {
        super.onCreate()
        LockPresence.watcher = watcher
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        CrashGuard.run(this, "window event") { handle(event) }
    }

    private fun handle(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return
        if (packageName == homePackage) Session.onHomeScreen()
        // Home, or any other app, means whatever was waiting to be covered has gone.
        if (isApp(packageName)) {
            if (packageName != passedOver) {
                passedOver = null
                handler.removeCallbacks(recheck)
            }
            // Never for the covered app itself: taking the sheet off and on again would show it.
            if (packageName != cover.target) cover.remove()
        }
        guard(packageName)
    }

    /** Puts the lock screen up over [packageName] if it should have one. */
    private fun guard(packageName: String) {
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
        if (LockPresence.isShowing(packageName)) {
            passedOver = packageName
            return
        }
        // Hirz has been crashing: better an open app than a phone the owner cannot use.
        if (CrashGuard.isPaused(this)) return

        if (LockPresence.request(packageName)) {
            store.logAsync(ActivityEntry.Kind.AUTO_LOCK, packageName)
        }
        cover.show(packageName)
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra(LockActivity.EXTRA_PACKAGE, packageName)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                ),
        )
    }

    private fun isApp(packageName: String): Boolean =
        packageName == homePackage || packageManager.getLaunchIntentForPackage(packageName) != null

    private val homePackage: String? by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(recheck)
        cover.remove()
        if (LockPresence.watcher === watcher) LockPresence.watcher = null
        CrashGuard.run(this, "service stop") { HirzStore.get(this).flush() }
        super.onDestroy()
    }

    private companion object {
        const val RECHECK_MS = 700L
    }
}
