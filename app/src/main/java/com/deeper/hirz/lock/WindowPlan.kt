package com.deeper.hirz.lock

/** Where a window sits, in screen pixels. */
data class WindowBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

enum class WindowKind { APPLICATION, INPUT_METHOD, SYSTEM, OVERLAY, DIVIDER, OTHER }

/** What Android says about one window. Nothing here comes from what is drawn inside it. */
data class WindowRecord(
    val id: Int,
    val kind: WindowKind,
    val packageName: String?,
    val box: WindowBox,
    val visible: Boolean = true,
    val pip: Boolean = false,
    /** Higher is nearer the glass. */
    val layer: Int = 0,
    val active: Boolean = false,
)

data class CoverTarget(val id: Int, val packageName: String, val box: WindowBox)

data class WindowDecision(
    /** Windows to cover one by one. */
    val covers: List<CoverTarget> = emptyList(),
    /** An app filling the screen that needs the ordinary lock screen. */
    val fullScreen: String? = null,
    /** Whether that app is also the one in use. */
    val fullScreenActive: Boolean = false,
    /** Apps that have a window and none that fills the screen: their covers own them. */
    val windowed: Set<String> = emptySet(),
    /** Windows that could be a locked app and cannot be named or placed. */
    val unsure: Set<Int> = emptySet(),
)

object WindowPlan {

    /**
     * Where the lock dialog goes: over the whole of [window], grown to at least
     * [minWidth] by [minHeight] so a keypad fits, and kept on the screen.
     */
    fun gateBox(window: WindowBox, screenWidth: Int, screenHeight: Int, minWidth: Int, minHeight: Int): WindowBox {
        val left = window.left.coerceIn(0, screenWidth)
        val top = window.top.coerceIn(0, screenHeight)
        val right = window.right.coerceIn(left, screenWidth)
        val bottom = window.bottom.coerceIn(top, screenHeight)
        val width = maxOf(right - left, minWidth).coerceAtMost(screenWidth)
        val height = maxOf(bottom - top, minHeight).coerceAtMost(screenHeight)
        val x = ((left + right - width) / 2).coerceIn(0, screenWidth - width)
        val y = ((top + bottom - height) / 2).coerceIn(0, screenHeight - height)
        return WindowBox(x, y, x + width, y + height)
    }

    private const val FULL_HEIGHT_PERCENT = 85

    fun fillsScreen(box: WindowBox, screenWidth: Int, screenHeight: Int): Boolean =
        box.left <= 0 && box.right >= screenWidth && box.height * 100 >= screenHeight * FULL_HEIGHT_PERCENT


    /**
     * One line for the diagnostic file: every window the scan saw, and what was decided for
     * it. Names, shapes and the reason, nothing read from the screen's content. Bounded, so a
     * phone with many windows cannot flood the file.
     */
    fun describe(windows: List<WindowRecord>, decision: WindowDecision, ownPackage: String): String {
        val seen = windows.take(10).joinToString("; ") { window ->
            val name = window.packageName ?: "?"
            val where = "${window.box.width}x${window.box.height}@${window.box.left},${window.box.top}"
            val marks = buildString {
                if (!window.visible) append(" hidden")
                if (window.pip) append(" pip")
                if (window.active) append(" active")
                if (name == ownPackage) append(" own")
            }
            "$name ${window.kind} $where layer=${window.layer}$marks"
        }
        val decided = buildString {
            append("covers=")
            append(decision.covers.joinToString(",") { it.packageName + "@" + it.box.left + "," + it.box.top } .ifEmpty { "none" })
            append(" full=")
            append(decision.fullScreen ?: "none")
            if (decision.fullScreenActive) append("(active)")
            append(" windowed=")
            append(decision.windowed.joinToString(",").ifEmpty { "none" })
            append(" unsure=")
            append(decision.unsure.joinToString(",").ifEmpty { "none" })
        }
        return "$decided | seen: $seen"
    }

    fun decide(
        windows: List<WindowRecord>,
        screenWidth: Int,
        screenHeight: Int,
        ownPackage: String,
        needsCover: (String) -> Boolean,
    ): WindowDecision {
        val relevant = windows.filter {
            it.visible &&
                (it.kind == WindowKind.APPLICATION || it.kind == WindowKind.OTHER ||
                    (it.kind == WindowKind.SYSTEM && it.packageName != null))
        }
        fun full(window: WindowRecord) = !window.pip && fillsScreen(window.box, screenWidth, screenHeight)

        // Of the windows that fill the screen only the nearest one can be seen.
        val top = relevant.filter(::full).maxByOrNull { it.layer }
        val covers = ArrayList<CoverTarget>()
        val unsure = HashSet<Int>()
        var fullScreen: WindowRecord? = null
        for (window in relevant) {
            val name = window.packageName
            // Hirz's own screens count only for what they stand in front of.
            if (name == ownPackage) continue
            if (name == null) {
                if (!window.box.isEmpty && (!full(window) || window === top)) unsure += window.id
                continue
            }
            if (!needsCover(name)) continue
            when {
                window.box.isEmpty -> unsure += window.id
                full(window) -> if (window === top) fullScreen = window
                else -> covers += CoverTarget(window.id, name, window.box)
            }
        }
        val named = relevant.filter { it.packageName != null && it.packageName != ownPackage }.groupBy { it.packageName!! }
        return WindowDecision(
            covers = covers,
            fullScreen = fullScreen?.packageName,
            fullScreenActive = fullScreen?.active == true,
            windowed = named.filterValues { list -> list.none(::full) }.keys,
            unsure = unsure,
        )
    }
}
