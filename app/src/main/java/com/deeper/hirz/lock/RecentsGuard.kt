package com.deeper.hirz.lock

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.LockTrace

/**
 * While the Recents screen is open, covers the preview cards of the apps that would ask for
 * the code if opened, and Hirz's own lock card.
 *
 * Nothing is read while Recents is closed: a window event from the launcher or from SystemUI
 * is the only thing that starts a look, and the cover is taken down the moment anything else
 * comes to the front.
 */
class RecentsGuard(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val cover = RecentsCover(service)

    private var covered = 0
    private var lastLook = 0L
    private var scheduled = false

    /** True for the screens that can show the Recents screen: the launcher and SystemUI. */
    fun canShowRecents(packageName: String): Boolean =
        packageName == homePackage || packageName == SYSTEM_UI

    /**
     * Called for every window event. A look is taken a moment later, because the launcher
     * announces Recents before it has drawn the cards.
     */
    fun onEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        if (!canShowRecents(packageName)) return
        val now = SystemClock.elapsedRealtime()
        if (scheduled || now - lastLook < LOOK_GAP_MS) return
        scheduled = true
        handler.postDelayed(look, DELAY_MS)
    }

    fun hide() {
        handler.removeCallbacks(look)
        scheduled = false
        covered = 0
        cover.hide()
    }

    private val look = Runnable {
        scheduled = false
        lastLook = SystemClock.elapsedRealtime()
        CrashGuard.run(service, "recents look") { findAndCover() }
    }

    private fun findAndCover() {
        val state = HirzStore.get(service).current
        val root = service.rootInActiveWindow
        if (state.lockedApps.isEmpty() || root == null) {
            hide()
            return
        }
        val labels = HashMap<String, String>()
        for (packageName in state.lockedApps) labels[appLabel(service, packageName)] = packageName
        // Hirz's own lock screen keeps a card of its own in the switcher; it is covered too.
        labels[appLabel(service, service.packageName)] = service.packageName

        val (width, height) = screenSize()
        val tree = convert(root)
        val cards = RecentsCards.find(tree, labels, width, height)
        if (cards.isEmpty()) {
            if (covered > 0) LockTrace.log(service, "recents", "no cards, cover removed")
            hide()
            return
        }
        cover.show(cards.map { it.box })
        if (covered != cards.size) {
            LockTrace.log(
                service,
                "recents",
                cards.size.toString() + " card(s) covered: " + cards.joinToString(",") { it.packageName },
            )
        }
        covered = cards.size
    }

    private fun screenSize(): Pair<Int, Int> {
        val manager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = manager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val metrics = android.util.DisplayMetrics().also { manager.defaultDisplay.getMetrics(it) }
            metrics.widthPixels to metrics.heightPixels
        }
    }

    /** A plain copy of what the launcher shows, bounded so a deep tree cannot stall the service. */
    private fun convert(root: AccessibilityNodeInfo): RecentsCards.Node? = convert(root, 0, intArrayOf(0))

    private fun convert(node: AccessibilityNodeInfo, depth: Int, seen: IntArray): RecentsCards.Node? {
        if (depth > MAX_DEPTH || seen[0] >= MAX_NODES) return null
        seen[0]++
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        val children = ArrayList<RecentsCards.Node>(node.childCount)
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            convert(child, depth + 1, seen)?.let { children.add(it) }
        }
        return RecentsCards.Node(
            id = node.viewIdResourceName,
            text = node.text?.toString(),
            description = node.contentDescription?.toString(),
            box = RecentsCards.Box(bounds.left, bounds.top, bounds.right, bounds.bottom),
            children = children,
        )
    }

    private val homePackage: String? by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        service.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val DELAY_MS = 90L
        const val LOOK_GAP_MS = 120L
        const val MAX_DEPTH = 40
        const val MAX_NODES = 600
    }
}
