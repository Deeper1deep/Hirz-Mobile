package com.deeper.hirz.lock

/**
 * Finds the preview cards of named apps on the Recents screen, using only the launcher's
 * accessibility nodes. Kept free of framework classes so the rules can be unit-tested.
 *
 * Android draws each card from the app's own last frame, and an app can blank only its own,
 * so the cards are located here and covered from outside.
 */
object RecentsCards {

    /** A rectangle on the screen, in pixels. */
    class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
        val isEmpty: Boolean get() = width <= 0 || height <= 0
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

    /** A preview that has to be covered, and the app it belongs to. */
    class Card(val packageName: String, val box: Box)

    /** A card is at least this share of the screen: titles, icons and buttons are smaller. */
    private const val MIN_HEIGHT_PERCENT = 18
    private const val MIN_WIDTH_PERCENT = 25

    /**
     * The cards that belong to one of [labels], which maps an app's name as the launcher shows
     * it to its package name. The largest card wins when a card and its picture both match.
     */
    fun find(
        root: Node?,
        labels: Map<String, String>,
        screenWidth: Int,
        screenHeight: Int,
    ): List<Card> {
        if (root == null || labels.isEmpty() || screenWidth <= 0 || screenHeight <= 0) return emptyList()
        val found = ArrayList<Card>()
        walk(root, labels, screenWidth, screenHeight, null, found)
        return largest(found)
    }

    private fun walk(
        node: Node,
        labels: Map<String, String>,
        width: Int,
        height: Int,
        card: Box?,
        out: MutableList<Card>,
    ) {
        val own = node.box
        val cardSized = !own.isEmpty &&
            own.height.toLong() * 100 >= height.toLong() * MIN_HEIGHT_PERCENT &&
            own.width.toLong() * 100 >= width.toLong() * MIN_WIDTH_PERCENT
        // A card's name sits in a small chip inside it, so a name that matches takes the
        // biggest card-shaped box above it.
        val box = if (cardSized) own else card
        val owner = owner(node, labels)
        if (owner != null && box != null) out.add(Card(owner, box))
        for (child in node.children) walk(child, labels, width, height, box, out)
    }

    private fun owner(node: Node, labels: Map<String, String>): String? {
        for (candidate in listOf(node.text, node.description)) {
            val name = candidate?.trim()?.lowercase() ?: continue
            if (name.isEmpty()) continue
            for ((label, packageName) in labels) {
                if (label.trim().lowercase() == name) return packageName
            }
        }
        return null
    }

    /** One card per app: the biggest box that is not inside another card of the same app. */
    private fun largest(cards: List<Card>): List<Card> {
        val kept = ArrayList<Card>()
        for (card in cards.sortedByDescending { it.box.area }) {
            val inside = kept.any { it.packageName == card.packageName && it.box.holds(card.box) }
            if (!inside) kept.add(card)
        }
        return kept
    }
}
