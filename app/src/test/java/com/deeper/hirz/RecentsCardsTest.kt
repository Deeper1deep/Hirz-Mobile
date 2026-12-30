package com.deeper.hirz

import com.deeper.hirz.lock.RecentsCards
import com.deeper.hirz.lock.RecentsCards.Box
import com.deeper.hirz.lock.RecentsCards.Node
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules that find a locked app's card on the Recents screen, without a device. */
class RecentsCardsTest {

    private val width = 1080
    private val height = 2400
    private val labels = mapOf("Photos" to "com.google.photos", "WhatsApp" to "com.whatsapp")

    @Test
    fun findsACardByTheNameInsideIt() {
        val card = Node("", null, null, Box(0, 300, 900, 1500), listOf(
            Node("", null, null, Box(0, 300, 900, 400), listOf(
                Node("com.sec.android.app.launcher:id/title", "Photos", null, Box(20, 310, 300, 380)),
            )),
        ))
        val root = Node("", null, null, Box(0, 0, width, height), listOf(card))
        val cards = RecentsCards.find(root, labels, width, height)
        assertEquals(1, cards.size)
        assertEquals("com.google.photos", cards[0].packageName)
        assertEquals(1500, cards[0].box.bottom)
    }

    @Test
    fun ignoresSmallViewsAndUnknownApps() {
        val root = Node("", null, null, Box(0, 0, width, height), listOf(
            Node("", "Photos", null, Box(10, 10, 120, 60)),
            Node("", "Settings", null, Box(0, 300, 900, 1500)),
        ))
        assertTrue(RecentsCards.find(root, labels, width, height).isEmpty())
    }

    @Test
    fun keepsTheBiggestBoxForOneApp() {
        val root = Node("", null, null, Box(0, 0, width, height), listOf(
            Node("", "Photos", null, Box(0, 300, 900, 1500), listOf(
                Node("com.android.launcher3:id/snapshot", null, "Photos", Box(0, 300, 900, 1500)),
            )),
        ))
        val cards = RecentsCards.find(root, labels, width, height)
        assertEquals(1, cards.size)
    }

    @Test
    fun matchesTheContentDescriptionToo() {
        val root = Node("", null, null, Box(0, 0, width, height), listOf(
            Node("", null, "WhatsApp", Box(0, 300, 900, 1500)),
        ))
        assertEquals("com.whatsapp", RecentsCards.find(root, labels, width, height).first().packageName)
    }
}
