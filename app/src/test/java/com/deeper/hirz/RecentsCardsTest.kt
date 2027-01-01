package com.deeper.hirz

import android.accessibilityservice.AccessibilityService
import com.deeper.hirz.lock.RecentsCards
import com.deeper.hirz.lock.RecentsCards.Box
import com.deeper.hirz.lock.RecentsCards.Card
import com.deeper.hirz.lock.RecentsCards.Node
import com.deeper.hirz.lock.RecentsCover
import com.deeper.hirz.service.HirzAccessibilityService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The rules that find a locked app's card on the Recents screen, and the sheet over it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class RecentsCardsTest {

    private val width = 1080
    private val height = 2400
    private val labels = mapOf("Photos" to "com.google.photos", "WhatsApp" to "com.whatsapp")
    private val full = Box(0, 0, 1080, 2400)
    private val card = Box(120, 400, 960, 1900)

    private fun node(
        box: Box,
        id: String? = null,
        text: String? = null,
        description: String? = null,
        vararg children: Node,
    ) = Node(id?.let { "launcher:id/$it" }, text, description, box, children.toList())

    private fun read(root: Node, launcher: Boolean = true) =
        RecentsCards.read(root, labels, width, height, launcher)

    @Test
    fun coversTheCardThatHoldsTheName() {
        val title = node(Box(140, 410, 400, 480), text = "\u200ePhotos")
        val root = node(full, children = arrayOf(node(full, "overview_panel", children = arrayOf(node(card, children = arrayOf(title))))))
        val reading = read(root)
        assertTrue(reading.isRecents)
        assertEquals(listOf(Card("com.google.photos", card)), reading.cards)
    }

    @Test
    fun theWholeCardIsCoveredNotThePictureInsideIt() {
        val outer = Box(40, 300, 1040, 1900)
        val inner = Box(60, 380, 1020, 1700)
        val title = node(Box(140, 410, 400, 480), text = "Photos")
        val root = node(full, children = arrayOf(
            node(full, "overview_panel", children = arrayOf(
                node(outer, "task", children = arrayOf(node(inner, "snapshot", children = arrayOf(title)))),
            )),
        ))
        assertEquals(outer, read(root).cards.single().box)
    }

    @Test
    fun anIconOnTheHomeScreenCoversNothing() {
        val icon = node(Box(40, 900, 240, 1150), text = "Photos")
        val reading = read(node(full, children = arrayOf(node(full, "workspace", children = arrayOf(icon)))))
        assertFalse(reading.isRecents)
        assertTrue("the whole workspace is not a card", reading.cards.isEmpty())
    }

    @Test
    fun anOpenFolderIsNotRecents() {
        val icon = node(Box(100, 900, 300, 1150), text = "Photos")
        val folder = node(Box(60, 600, 1020, 1700), "folder_content", children = arrayOf(icon))
        assertFalse(read(node(full, children = arrayOf(folder))).isRecents)
    }

    @Test
    fun aCloseAllButtonMarksALauncherThatNamesNothingElse() {
        val root = node(
            full,
            children = arrayOf(
                node(card, description = "Photos, double tap to open"),
                node(Box(400, 2100, 700, 2200), text = "إغلاق الكل"),
            ),
        )
        assertTrue(read(root).isRecents)
        assertEquals("com.google.photos", read(root).cards.single().packageName)
        assertFalse("SystemUI's shade has the same button", read(root, launcher = false).isRecents)
    }

    @Test
    fun aCardHalfOffTheEdgeIsStillCovered() {
        val edge = Box(980, 400, 1080, 1900)
        val main = node(card, children = arrayOf(node(Box(140, 410, 400, 480), text = "WhatsApp")))
        val side = node(edge, description = "Photos")
        val reading = read(node(full, "overview_panel", children = arrayOf(main, side)))
        assertEquals(setOf("com.whatsapp", "com.google.photos"), reading.cards.map { it.packageName }.toSet())
    }

    @Test
    fun aCardWithNoNameIsDescribedWithoutItsWords() {
        val named = node(card, "task", children = arrayOf(node(Box(140, 410, 400, 480), text = "Photos")))
        val other = Box(990, 400, 1080, 1900)
        val unnamed = node(other, "task", children = arrayOf(
            node(Box(995, 410, 1075, 490), "icon", description = "secret options for WhatsApp"),
        ))
        val lines = RecentsCards.unnamed(node(full, "overview_panel", children = arrayOf(named, unnamed)), labels, width, height)
        assertEquals(listOf("90x1500@990,400 [task,icon d =com.whatsapp]"), lines)
    }

    @Test
    fun theDiagnosticCarriesNoTextFromTheScreen() {
        val root = node(full, "overview_panel", children = arrayOf(node(card, "task", text = "secret words", description = "more")))
        val text = RecentsCards.describe(root, width, height)
        assertTrue(text.contains("overview_panel"))
        assertFalse(text.contains("secret"))
        assertFalse(text.contains("more"))
    }

    @Test
    fun theSheetGoesUpAndComesDown() {
        val controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        try {
            val cover = RecentsCover(controller.get() as AccessibilityService)
            cover.show(listOf(card))
            assertTrue(cover.isUp)
            cover.show(emptyList())
            assertFalse(cover.isUp)
        } finally {
            controller.destroy()
        }
    }
}

/** The Recents diagnostic has to name a launcher we do not know without quoting the screen. */
class RecentsDiagnosticTest {

    private val width = 1080
    private val height = 2400
    private val full = Box(0, 0, width, height)
    private val card = Box(40, 300, 1040, 1900)

    private fun node(
        box: Box,
        id: String? = null,
        text: String? = null,
        description: String? = null,
        children: Array<Node> = emptyArray(),
    ) = Node(id, text, description, box, children.toList())

    @Test
    fun saysWhichOfOurNamesTheScreenCarried() {
        val root = node(full, "overview_panel", children = arrayOf(
            node(card, "task", children = arrayOf(node(Box(60, 310, 400, 380), text = "WhatsApp"))),
            node(card, "task", children = arrayOf(node(Box(60, 1910, 400, 1980), text = "Notes"))),
        ))
        val seen = RecentsCards.seen(root, mapOf("WhatsApp" to "com.whatsapp", "Photos" to "com.google.photos"))
        assertEquals(setOf("com.whatsapp"), seen)
    }

    @Test
    fun aScreenWithoutCardsIsNotWorthADump() {
        val home = node(full, "workspace", children = arrayOf(
            node(Box(40, 300, 240, 500), "icon", text = "WhatsApp"),
        ))
        assertFalse(RecentsCards.hasCards(home, width, height))
        assertTrue(
            RecentsCards.hasCards(
                node(full, "overview_panel", children = arrayOf(node(card, "task"))),
                width,
                height,
            ),
        )
    }
}
