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
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.CoverTarget
import com.deeper.hirz.lock.LockGateActivity
import com.deeper.hirz.lock.WindowCovers
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowPlan
import com.deeper.hirz.lock.WindowRecord
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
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
 * Watches which apps have a window on screen. A locked one that fills the screen gets
 * Hirz's lock screen; a pop-up, split pane or picture-in-picture window gets a cover of its
 * own. Nothing is read from the screen content: only each window's kind, app and bounds.
 */
class HirzAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    @VisibleForTesting
    internal val cover by lazy { LockCover(this) }

    /** Covers locked pop-up, split and picture-in-picture windows. */
    @VisibleForTesting
    internal val windowCovers by lazy { WindowCovers(this) }

    /** The windows on screen, and its size. A test swaps both. */
    @VisibleForTesting
    internal var windowSource: () -> List<WindowRecord> = ::readWindows

    @VisibleForTesting
    internal var screenSource: () -> Point = ::screenSize

    /** Apps the last look found only in windows smaller than the screen. */
    private var windowed = emptySet<String>()
    private var unsureLooks = 0
    private var lastOutcome = ""
    private val givenUp = HashSet<Int>()
    private var dismissedAt = -DISMISS_QUIET_MS
    private val rescan = Runnable { CrashGuard.run(this, "window scan") { scan() } }

    private val lateRescan = Runnable { CrashGuard.run(this, "window scan") { scan() } }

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
            dismissedAt = SystemClock.elapsedRealtime()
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
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            scan()
            // Bounds are still settling when some of these arrive.
            handler.removeCallbacks(rescan)
            handler.removeCallbacks(lateRescan)
            handler.postDelayed(rescan, SETTLE_MS)
            handler.postDelayed(lateRescan, LATE_MS)
            return
        }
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
        // The event's own app is handled below, once.
        scan(skip = packageName)
        // Its own windows are covered one by one: no full-screen lock for a pop-up.
        if (packageName in windowed) return
        guard(packageName, event.className?.toString().orEmpty(), from, at)
    }

    /**
     * Looks at every window on screen, not only the one an event named, so a locked window
     * that is moved, resized or left open behind another app is covered all the same.
     */
    private fun scan(skip: String? = null) {
        val records = windowSource()
        // No list at all says nothing. Covers already up stay where they are.
        if (records.isEmpty()) return
        val state = HirzStore.get(this).current
        LockGuard.openWindows.retainAll(records.mapNotNull { it.packageName }.toSet())
        val size = screenSource()
        val exempt = sortedMapOf<String, String>()
        val decision = WindowPlan.decide(records, size.x, size.y, packageName) { app ->
            val why = exemption(state, app)
            if (why != null && state.isLocked(app)) exempt[app] = why
            why == null
        }
        windowed = decision.windowed
        // Every scan leaves one line: what the windows were, and what was decided for them.
        // This is how a window that never gets covered says why, without asking him to guess.
        // A change in what was decided is written at once; only repeats are held back.
        val outcome = listOf(
            decision.covers.map { it.packageName },
            decision.fullScreen,
            decision.windowed.sorted(),
            decision.unsure.size,
            exempt,
        ).toString()
        if (LockTrace.quiet(SCAN_LOG_GAP_MS) || outcome != lastOutcome) {
            lastOutcome = outcome
            val why = exempt.entries.joinToString(",") { it.key + ":" + it.value }.ifEmpty { "none" }
            LockTrace.log(this, "windows", "exempt=$why " + WindowPlan.describe(records, decision, packageName))
        }
        // Protected system windows get a real dialog, so that the fingerprint works there.
        val (system, others) = decision.covers.partition { it.packageName in HirzState.PROTECTED }
        windowCovers.apply(others, size.x, size.y)
        system.firstOrNull()?.let { gate(it, size) }

        // A locked app that fills the screen without having sent an event of its own.
        val full = decision.fullScreen
        if (full != null && full != skip && decision.fullScreenActive && !LockPresence.isShowing(full) &&
            !(cover.isUp && cover.target == full) &&
            SystemClock.elapsedRealtime() - dismissedAt >= DISMISS_QUIET_MS
        ) {
            guard(full, from = "windows")
        }

        // A window Android does not name is left alone. Sending the phone home here used
        // to throw the owner out of the app he had just opened: a cold launch brings up
        // short-lived unnamed windows, the scan saw them, and after three looks it went
        // home. Being shown an app that could not be attributed is a smaller harm than
        // closing every app he opens. The line stays, so it can still be seen.
        val unsure = decision.unsure - givenUp
        if (unsure.isEmpty()) {
            unsureLooks = 0
        } else if (++unsureLooks >= UNSURE_LIMIT) {
            unsureLooks = 0
            givenUp += unsure
            LockTrace.log(this, "front", "window that cannot be identified: left alone")
        }
    }

    /** Why [packageName] needs no lock right now, in a word for the diagnostic; null if it does. */
    private fun exemption(state: HirzState, packageName: String): String? {
        if (!state.isLocked(packageName)) return "not-locked"
        if (CrashGuard.isPaused(this)) return "paused-after-crashes"
        if (packageName in HirzState.PROTECTED && AppPrefs.onboardingStep(this) != AppPrefs.DONE) return "setup"
        val guest = Guest.isActive(state)
        if (guest && packageName in state.guestApps) return "guest"
        if (LockGuard.isUnlocked(packageName)) return "grace"
        if (packageName in LockGuard.openWindows) return "unlocked-window"
        if (!guest && !state.duressActive && Trust.shouldBypass(this, state, packageName)) return "trusted"
        return null
    }

    private fun readWindows(): List<WindowRecord> = windows.map { window ->
        val bounds = Rect()
        window.getBoundsInScreen(bounds)
        val kind = when (window.type) {
            AccessibilityWindowInfo.TYPE_APPLICATION -> WindowKind.APPLICATION
            AccessibilityWindowInfo.TYPE_INPUT_METHOD -> WindowKind.INPUT_METHOD
            AccessibilityWindowInfo.TYPE_SYSTEM -> WindowKind.SYSTEM
            AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> WindowKind.OVERLAY
            AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> WindowKind.DIVIDER
            6 -> WindowKind.OVERLAY // magnification
            else -> WindowKind.OTHER
        }
        WindowRecord(
            id = window.id,
            kind = kind,
            packageName = runCatching { window.root?.packageName?.toString() }.getOrNull(),
            box = WindowBox(bounds.left, bounds.top, bounds.right, bounds.bottom),
            pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window.isInPictureInPictureMode,
            layer = window.layer,
            active = window.isActive || window.isFocused,
        )
    }

    private fun screenSize(): Point {
        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = manager.maximumWindowMetrics.bounds
            return Point(bounds.width(), bounds.height())
        }
        @Suppress("DEPRECATION")
        return Point().also { manager.defaultDisplay.getRealSize(it) }
    }

    private fun gate(target: CoverTarget, size: Point) {
        val app = target.packageName
        val now = SystemClock.elapsedRealtime()
        if (LockPresence.isShowing(app) || now - dismissedAt < DISMISS_QUIET_MS) return
        // Asked for and still on its way.
        if (cover.isUp && cover.target == app) return
        val density = resources.displayMetrics.density
        val box = WindowPlan.gateBox(
            target.box,
            size.x,
            size.y,
            (GATE_MIN_WIDTH_DP * density).toInt(),
            (GATE_MIN_HEIGHT_DP * density).toInt(),
        )
        if (LockPresence.request(app)) HirzStore.get(this).logAsync(ActivityEntry.Kind.AUTO_LOCK, app)
        cover.show(app, box)
        val shown = runCatching { startActivity(LockGateActivity.dialog(this, app, box)) }.isSuccess
        LockTrace.log(this, "gate", app + if (shown) " dialog=started" else " dialog=failed")
        if (!shown) return fullScreenGate(app)
        // No dialog on the glass in time: the full-screen lock takes over.
        handler.postDelayed(
            {
                CrashGuard.run(this, "gate check") {
                    if (cover.isUp && cover.target == app && !LockPresence.isShowing(app)) fullScreenGate(app)
                }
            },
            GATE_WAIT_MS,
        )
    }

    private fun fullScreenGate(app: String) {
        LockTrace.log(this, "gate", "$app full-screen")
        cover.remove()
        cover.show(app)
        startActivity(LockGateActivity.fullScreen(this, app))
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
        // Setting the app up needs the system settings: asking for the code there before the
        // owner has finished would lock him out of granting the permissions he came for.
        if (packageName in HirzState.PROTECTED && AppPrefs.onboardingStep(this) != AppPrefs.DONE) {
            note("setup-in-progress")
            return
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
        handler.removeCallbacks(rescan)
        handler.removeCallbacks(lateRescan)
        cover.remove()
        windowCovers.clear()
        recents.stop()
        if (LockPresence.watcher === watcher) LockPresence.watcher = null
        CrashGuard.run(this, "service stop") { HirzStore.get(this).flush() }
        super.onDestroy()
    }

    private companion object {
        const val RECHECK_MS = 700L

        /** At most one window-scan line every two seconds: enough to see, not enough to flood. */
        const val SCAN_LOG_GAP_MS = 2_000L
        const val SETTLE_MS = 150L
        const val LATE_MS = 800L
        const val GATE_WAIT_MS = 1_500L
        const val GATE_MIN_WIDTH_DP = 320
        const val GATE_MIN_HEIGHT_DP = 560
        const val UNSURE_MS = 300L
        const val UNSURE_LIMIT = 3
        const val DISMISS_QUIET_MS = 1_000L
    }
}
