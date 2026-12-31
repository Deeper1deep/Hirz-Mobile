package com.deeper.hirz.lock

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Point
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
 * While the Recents screen is open, covers the preview cards of locked apps.
 *
 * The screen is read only while the launcher or SystemUI is in front, and only to find those
 * cards. The frequent events (content changes and scrolling) are asked for only then, so an
 * ordinary app in front costs nothing.
 */
class RecentsGuard(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val cover = RecentsCover(service)

    private var listening = false
    private var scheduled = false
    private var lastLook = 0L
    private var covered = emptyList<String>()
    private var dumps = 0
    private var lastUnnamed = emptyList<String>()
    private var lastDump = -DUMP_GAP_MS

    fun onEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString()
        val launcherEvent = packageName != null && (packageName == homePackage || packageName == SYSTEM_UI)
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ->
                if (launcherEvent || listening || cover.isUp) schedule()
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> schedule()
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            -> if (launcherEvent) schedule()
        }
    }

    fun stop() {
        handler.removeCallbacks(look)
        scheduled = false
        covered = emptyList()
        cover.hide()
    }

    /** A burst of events becomes one look, and the last event of a burst is never lost. */
    private fun schedule() {
        if (scheduled) return
        scheduled = true
        val wait = (lastLook + LOOK_GAP_MS - SystemClock.elapsedRealtime()).coerceAtLeast(DELAY_MS)
        handler.postDelayed(look, wait)
    }

    private val look = Runnable {
        scheduled = false
        lastLook = SystemClock.elapsedRealtime()
        CrashGuard.run(service, "recents look") { findAndCover() }
    }

    private fun findAndCover() {
        val state = HirzStore.get(service).current
        if (state.lockedApps.isEmpty() || CrashGuard.isPaused(service)) return leave()
        val root = service.rootInActiveWindow ?: return leave()
        val front = root.packageName?.toString()
        val launcher = front == homePackage
        if (!launcher && front != SYSTEM_UI) return leave()
        listen(true)

        val labels = HashMap<String, String>()
        state.lockedApps.forEach { app -> names(app).forEach { labels[it] = app } }
        val size = screenSize()
        val tree = convert(root, 0, intArrayOf(0)) ?: return leave()
        val reading = RecentsCards.read(tree, labels, size.x, size.y, launcher)
        if (!reading.isRecents || reading.cards.isEmpty()) {
            // A name was there but the screen did not pass as Recents, or Recents showed no
            // name we know: either way the shape of the screen says why.
            // Nothing was covered. The shape of the screen has to say why, whether it called
            // itself Recents or not: this is the line that names a launcher we do not know.
            // The home screen has no cards either, so only a screen with card-shaped views is
            // worth a dump, or the first three would be spent before he ever opens Recents.
            if (RecentsCards.hasCards(tree, size.x, size.y)) dump(front, reading, tree, size, labels)
            cover.hide()
            covered = emptyList()
            return
        }
        cover.show(reading.cards.map { it.box })
        // A card we could not put a name to stays visible. Why is what has to be learnt.
        val unnamed = RecentsCards.unnamed(tree, labels, size.x, size.y)
        if (unnamed.isNotEmpty() && unnamed != lastUnnamed && LockTrace.quiet(UNNAMED_GAP_MS)) {
            lastUnnamed = unnamed
            unnamed.forEach { LockTrace.log(service, "recents-unnamed", it) }
        }
        val apps = reading.cards.map { it.packageName }.sorted()
        if (apps != covered) {
            LockTrace.log(
                service,
                "recents",
                "covered " + apps.joinToString(",") + " boxes=" + reading.cards.joinToString(";") {
                    val b = it.box
                    "${it.packageName} ${b.width}x${b.height}@${b.left},${b.top} id=${it.id?.substringAfter(":id/") ?: "-"}"
                } + " screen=${size.x}x${size.y}",
            )
        }
        covered = apps
        // Nothing may stay painted after Recents closes, even if no event says so.
        if (!scheduled) {
            scheduled = true
            handler.postDelayed(look, WATCH_MS)
        }
    }

    private fun leave() {
        cover.hide()
        covered = emptyList()
        listen(false)
    }

    private fun listen(more: Boolean) {
        if (listening == more) return
        val info = service.serviceInfo ?: return
        val extra = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED
        info.eventTypes = if (more) info.eventTypes or extra else info.eventTypes and extra.inv()
        service.serviceInfo = info
        listening = more
    }

    private fun dump(
        front: String?,
        reading: RecentsCards.Reading,
        tree: RecentsCards.Node,
        size: Point,
        labels: Map<String, String>,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (dumps >= MAX_DUMPS || now - lastDump < DUMP_GAP_MS) return
        dumps++
        lastDump = now
        LockTrace.log(
            service,
            "recents-screen",
            "$front recents=${reading.isRecents} named=${reading.cards.size} seen=" +
                RecentsCards.seen(tree, labels).sorted().joinToString(",").ifEmpty { "none" } + " " +
                RecentsCards.describe(tree, size.x, size.y),
        )
    }

    /** The app's name, and the name of its launcher icon where that differs. */
    private fun names(packageName: String): Set<String> {
        val manager = service.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
        val icons = runCatching { manager.queryIntentActivities(main, 0).map { it.loadLabel(manager).toString() } }
            .getOrDefault(emptyList())
        return (icons + appLabel(service, packageName)).toSet()
    }

    private fun screenSize(): Point {
        val manager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = manager.maximumWindowMetrics.bounds
            return Point(bounds.width(), bounds.height())
        }
        @Suppress("DEPRECATION")
        return Point().also { manager.defaultDisplay.getRealSize(it) }
    }

    /** A plain copy of what is visible, bounded so a deep tree cannot stall the service. */
    private fun convert(node: AccessibilityNodeInfo, depth: Int, seen: IntArray): RecentsCards.Node? {
        if (depth > MAX_DEPTH || seen[0] >= MAX_NODES) return null
        seen[0]++
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        val children = ArrayList<RecentsCards.Node>(node.childCount)
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (child.isVisibleToUser) convert(child, depth + 1, seen)?.let(children::add)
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
        const val DELAY_MS = 40L
        const val LOOK_GAP_MS = 120L
        const val WATCH_MS = 500L
        const val MAX_DEPTH = 40
        const val MAX_NODES = 600
        const val UNNAMED_GAP_MS = 2_000L
        const val MAX_DUMPS = 3
        const val DUMP_GAP_MS = 20_000L
    }
}
