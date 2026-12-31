package com.deeper.hirz.lock

/**
 * Finds the preview cards of locked apps on the Recents screen, using only the launcher's
 * accessibility nodes. Kept free of framework classes so the rules can be unit-tested.
 *
 * Android draws each card from the app's own last frame, and an app can blank only its own,
 * so the cards are located here and covered from outside.
 */
object RecentsCards {

    /** A rectangle on the screen, in pixels. */
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
        val area: Long get() = width.toLong() * height
        fun holds(other: Box): Boolean =
            other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
    }

    /** The parts of an accessibility node that matter here. */
    class Node(
        val id: String?,
        val text: String?,
        val description: String?,
        val box: Box,
        val children: List<Node> = emptyList(),
    )

    /** A preview that has to be covered, the app it belongs to, and the view that gave its box. */
    data class Card(val packageName: String, val box: Box, val id: String? = null)

    class Reading(
        /** The screen says it is Recents. Without that nothing is ever covered. */
        val isRecents: Boolean,
        /** Card-sized views that carry a locked app's name, whatever the screen is. */
        val cards: List<Card>,
    )

    // A card is tall, and narrower than the screen. A folder of a home screen or the whole
    // workspace is as wide as the screen; titles, icons and buttons are short. The width may
    // be small: a card half scrolled off the edge still shows its picture.
    private const val MIN_HEIGHT_PERCENT = 25
    private const val MAX_HEIGHT_PERCENT = 92
    private const val MIN_WIDTH_PERCENT = 8
    private const val MAX_WIDTH_PERCENT = 95

    private val CLOSE_ALL = setOf("close all", "clear all", "إغلاق الكل", "مسح الكل", "حذف الكل")

    /**
     * [labels] maps an app's name, as the launcher shows it, to its package name.
     * [launcher] is false for SystemUI, whose notification shade also has a "clear all".
     */
    fun read(root: Node, labels: Map<String, String>, width: Int, height: Int, launcher: Boolean): Reading {
        val names = labels.entries.associate { tidy(it.key) to it.value }
        val found = ArrayList<Card>()
        var recents = false

        fun walk(node: Node, card: Card?) {
            if (marks(node, launcher)) recents = true
            // The outermost card-shaped view wins. A card holds its own picture, and the
            // picture is card-shaped too: taking the innermost one paints a sheet over the
            // middle of the card and leaves the app's frame showing around it.
            val mine = card ?: if (isCard(node.box, width, height)) {
                Card(packageName = "", box = node.box, id = node.id)
            } else {
                null
            }
            val owner = owner(node, names)
            if (owner != null && mine != null) found.add(Card(owner, mine.box, mine.id))
            node.children.forEach { walk(it, mine) }
        }
        walk(root, null)
        return Reading(recents, largest(found))
    }

    private fun isCard(box: Box, width: Int, height: Int): Boolean =
        box.width > 0 && box.height > 0 &&
            box.height * 100L >= height.toLong() * MIN_HEIGHT_PERCENT &&
            box.height * 100L <= height.toLong() * MAX_HEIGHT_PERCENT &&
            box.width * 100L >= width.toLong() * MIN_WIDTH_PERCENT &&
            box.width * 100L <= width.toLong() * MAX_WIDTH_PERCENT

    private fun marks(node: Node, launcher: Boolean): Boolean {
        val id = node.id?.substringAfter(":id/").orEmpty()
        if ("overview" in id || "recents" in id || "task_view" in id) return true
        if (!launcher) return false
        if (id == "task" || id == "clear_all" || id == "close_all") return true
        return listOf(node.text, node.description).any { it != null && tidy(it) in CLOSE_ALL }
    }

    /** Lower case, without the invisible direction marks launchers wrap names in. */
    private fun tidy(name: String): String =
        name.filterNot { it in '\u200e'..'\u200f' || it in '\u2066'..'\u2069' }.trim().lowercase()

    private fun owner(node: Node, names: Map<String, String>): String? {
        for (candidate in listOf(node.text, node.description)) {
            val name = tidy(candidate ?: continue)
            names[name]?.let { return it }
            // Some launchers describe a card as "Photos, double tap to open".
            names[name.substringBefore(',').substringBefore('،').trim()]?.let { return it }
        }
        return null
    }

    /** One card per app: the biggest box that is not inside another card of the same app. */
    private fun largest(cards: List<Card>): List<Card> {
        val kept = ArrayList<Card>()
        for (card in cards.sortedByDescending { it.box.area }) {
            if (kept.none { it.packageName == card.packageName && it.box.holds(card.box) }) kept.add(card)
        }
        return kept
    }

    /** True when the screen holds at least one view shaped like a card, named or not. */
    fun hasCards(root: Node, width: Int, height: Int): Boolean {
        fun walk(node: Node): Boolean =
            isCard(node.box, width, height) || node.children.any(::walk)
        return walk(root)
    }

    /**
     * Which of the names we are looking for appear anywhere on the screen, as package names.
     * Only our own app names come back out: the screen's own words are never reported.
     */
    fun seen(root: Node, names: Map<String, String>): Set<String> {
        val wanted = names.entries.associate { tidy(it.key) to it.value }
        val found = LinkedHashSet<String>()
        fun walk(node: Node) {
            val owner = owner(node, wanted)
            if (owner != null) found.add(owner)
            node.children.forEach(::walk)
        }
        walk(root)
        return found
    }

    /**
     * For the diagnostic file: the card-shaped views that carry none of our names, and what
     * each view inside them offers to go by. A view is written as its id and, where they
     * apply, "t" for has text, "d" for has a description, and "=package" when either holds
     * a locked app's name among other words. The words themselves are never written.
     */
    fun unnamed(root: Node, names: Map<String, String>, width: Int, height: Int): List<String> {
        val wanted = names.entries.associate { tidy(it.key) to it.value }
        val lines = ArrayList<String>()
        fun all(node: Node): List<Node> = listOf(node) + node.children.flatMap(::all)
        fun walk(node: Node) {
            if (!isCard(node.box, width, height)) return node.children.forEach(::walk)
            val inside = all(node)
            if (inside.any { owner(it, wanted) != null }) return
            val views = inside.take(MAX_VIEWS).joinToString(",") { view ->
                val words = listOfNotNull(view.text, view.description).map(::tidy)
                val held = wanted.entries.firstOrNull { (name, _) -> words.any { name in it } }?.value
                (view.id?.substringAfter(":id/") ?: "-") +
                    (if (view.text != null) " t" else "") +
                    (if (view.description != null) " d" else "") +
                    (if (held != null) " =$held" else "")
            }
            val b = node.box
            lines.add("${b.width}x${b.height}@${b.left},${b.top} [$views]")
        }
        walk(root)
        return lines.take(MAX_UNNAMED)
    }

    private const val MAX_VIEWS = 14
    private const val MAX_UNNAMED = 4

    /**
     * The shape of the screen for the diagnostic file: view names and the sizes of the big
     * ones. No text or description from the screen is ever included.
     */
    fun describe(root: Node, width: Int, height: Int): String {
        val ids = LinkedHashSet<String>()
        val big = ArrayList<String>()
        fun walk(node: Node) {
            val id = node.id?.substringAfter(":id/").orEmpty()
            if (id.isNotEmpty()) ids.add(id)
            if (isCard(node.box, width, height) && big.size < 12) {
                val b = node.box
                big.add("${id.ifEmpty { "-" }} ${b.width}x${b.height}@${b.left},${b.top}")
            }
            node.children.forEach(::walk)
        }
        walk(root)
        return "screen=${width}x$height ids=" + ids.take(50).joinToString(",") + " big=" + big.joinToString(";")
    }
}
