package com.deeper.hirz.service

import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.data.ActivityEntry
import android.content.pm.PackageManager
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.deeper.hirz.lock.LockCover
import com.deeper.hirz.lock.RecentsGuard
import android.view.accessibility.AccessibilityEvent
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.LockTrace

/**
 * Watches which app came to the front. If it is locked, Hirz draws its own lock
 * screen over it. Nothing is read from the screen content; only the package
 * name of the window that just changed.
 */
class HirzAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    @VisibleForTesting
    internal val cover by lazy { LockCover(this) }

    /** Covers the Recents previews of locked apps. */
    private val recents by lazy { RecentsGuard(this) }

    /**
     * An app whose window came up while its lock screen still counted as in front. If the
     * lock screen then goes away, that was the app taking its place, not a late event.
     */
    private var passedOver: String? = null

    /** The app that came to the front before this one, so the diagnostic says what led here. */
    private var lastFront: String? = null

    private val recheck = Runnable {
        CrashGuard.run(this, "lock recheck") {
            val app = passedOver ?: return@run
            passedOver = null
            // A lock screen started now would wake a phone that has just been switched off.
            if (getSystemService(PowerManager::class.java).isInteractive) guard(app, from = "recheck")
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
        if (event == null) return
        recents.onEvent(event)
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return
        val at = SystemClock.elapsedRealtime()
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
        val from = lastFront
        lastFront = packageName
        guard(packageName, event.className?.toString().orEmpty(), from, at)
    }

    /** Puts the lock screen up over [packageName] if it should have one. */
    private fun guard(
        packageName: String,
        className: String = "",
        from: String? = null,
        since: Long = SystemClock.elapsedRealtime(),
    ) {
        val store = HirzStore.get(this)
        val state = store.current
        if (!state.isLocked(packageName)) return
        // Setting the app up needs the system settings: asking for the code there before the
        // owner has finished would lock him out of granting the permissions he came for.
        if (packageName in HirzState.PROTECTED && AppPrefs.onboardingStep(this) != AppPrefs.DONE) {
            note("setup-in-progress")
            return
        }
        // One line per step, into the same file the camera writes to. Nothing here reads
        // the screen: the package, the class Android reported, and the times only.
        fun note(outcome: String) {
            LockTrace.log(
                this,
                "front",
                packageName + " " + className + " from=" + (from ?: "-") + " " + outcome +
                    " in " + (SystemClock.elapsedRealtime() - since) + "ms",
            )
        }
        val guest = Guest.isActive(state)
        if (guest && packageName in state.guestApps) {
            Guest.seen()
            note("guest=allowed")
            return
        }
        if (LockGuard.isUnlocked(packageName)) {
            note("grace=unlocked")
            return
        }
        // Trusted places and hours are for the owner, not for a guest or under duress.
        if (!guest && !state.duressActive && Trust.shouldBypass(this, state, packageName)) {
            note("bypass=trusted-place-or-hours")
            return
        }
        if (LockPresence.isShowing(packageName)) {
            passedOver = packageName
            note("lock-screen=in-front")
            return
        }
        // Hirz has been crashing: better an open app than a phone the owner cannot use.
        if (CrashGuard.isPaused(this)) {
            note("protection=paused-after-crashes")
            return
        }

        if (LockPresence.request(packageName)) {
            store.logAsync(ActivityEntry.Kind.AUTO_LOCK, packageName)
        }
        cover.show(packageName)
        note("cover=" + if (cover.isUp) "up" else "down")
        try {
            startActivity(
                Intent(this, LockActivity::class.java)
                    .putExtra(LockActivity.EXTRA_PACKAGE, packageName)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION,
                    ),
            )
            note("launch=started")
        } catch (error: Throwable) {
            note("launch=failed:" + error.javaClass.simpleName)
            throw error
        }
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
        recents.stop()
        if (LockPresence.watcher === watcher) LockPresence.watcher = null
        CrashGuard.run(this, "service stop") { HirzStore.get(this).flush() }
        super.onDestroy()
    }

    private companion object {
        const val RECHECK_MS = 700L
    }
}
