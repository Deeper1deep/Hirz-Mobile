package com.deeper.hirz

import com.deeper.hirz.lock.CoverTarget
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowPlan
import com.deeper.hirz.lock.WindowRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The brief's table: which windows get a cover, and where. */
class WindowPlanTest {

    private val bank = "com.example.bank"
    private val mail = "com.example.mail"
    private val news = "com.example.news"
    private val whole = WindowBox(0, 0, 1080, 2340)
    private val popup = WindowBox(200, 500, 900, 1500)

    private fun window(
        id: Int,
        app: String?,
        box: WindowBox,
        layer: Int = id,
        kind: WindowKind = WindowKind.APPLICATION,
        visible: Boolean = true,
        pip: Boolean = false,
    ) = WindowRecord(id, kind, app, box, visible, pip, layer)

    private fun decide(vararg windows: WindowRecord) =
        WindowPlan.decide(windows.toList(), 1080, 2340, "com.deeper.hirz") { it == bank || it == mail }

    @Test
    fun anUnlockedFullScreenAppGetsNothing() {
        val decision = decide(window(1, news, whole))
        assertTrue(decision.covers.isEmpty())
        assertNull(decision.fullScreen)
        assertTrue(decision.unsure.isEmpty())
    }

    @Test
    fun aLockedFullScreenAppGetsTheFullScreenLock() {
        val decision = decide(window(1, bank, whole))
        assertEquals(bank, decision.fullScreen)
        assertTrue(decision.covers.isEmpty())
    }

    @Test
    fun aLockedPopUpOverAnotherAppIsCoveredOnItsOwn() {
        val decision = decide(window(1, news, whole), window(2, bank, popup))
        assertEquals(listOf(CoverTarget(2, bank, popup)), decision.covers)
        assertNull(decision.fullScreen)
        assertTrue(bank in decision.windowed)
    }

    @Test
    fun onlyTheLockedSplitPaneIsCovered() {
        val upper = WindowBox(0, 90, 1080, 1160)
        val lower = WindowBox(0, 1180, 1080, 2250)
        val decision = decide(window(1, bank, upper), window(2, news, lower))
        assertEquals(listOf(CoverTarget(1, bank, upper)), decision.covers)
    }

    @Test
    fun pictureInPictureIsCovered() {
        val corner = WindowBox(600, 1800, 1000, 2100)
        val decision = decide(window(1, news, whole), window(2, bank, corner, pip = true))
        assertEquals(listOf(CoverTarget(2, bank, corner)), decision.covers)
    }

    @Test
    fun theCoverFollowsTheWindow() {
        val moved = WindowBox(100, 700, 1000, 2000)
        assertEquals(moved, decide(window(2, bank, moved)).covers.single().box)
    }

    @Test
    fun twoLockedWindowsGetTwoCovers() {
        val other = WindowBox(0, 100, 500, 600)
        val decision = decide(window(1, news, whole), window(2, bank, popup), window(3, mail, other))
        assertEquals(listOf(bank, mail), decision.covers.map { it.packageName })
    }

    @Test
    fun aHiddenWindowAndALockedAppUnderAnotherAreLeftAlone() {
        assertTrue(decide(window(1, bank, popup, visible = false)).covers.isEmpty())
        assertNull(decide(window(1, bank, whole), window(2, news, whole)).fullScreen)
    }

    @Test
    fun aWindowThatCannotBeNamedOrPlacedIsNotTrusted() {
        assertEquals(setOf(2), decide(window(1, news, whole), window(2, null, popup)).unsure)
        assertEquals(setOf(1), decide(window(1, bank, WindowBox(0, 0, 0, 0))).unsure)
        assertEquals(setOf(1), decide(window(1, null, popup, kind = WindowKind.OTHER)).unsure)
    }

    @Test
    fun aLockedAppUnderHirzItselfIsNotAskedForAgain() {
        val decision = decide(window(1, bank, whole), window(2, "com.deeper.hirz", whole))
        assertNull(decision.fullScreen)
        assertTrue(decision.covers.isEmpty())
    }

    @Test
    fun theKeyboardTheDividerAndSystemBarsAreNotApps() {
        val decision = decide(
            window(1, news, whole),
            window(2, null, popup, kind = WindowKind.INPUT_METHOD),
            window(3, null, popup, kind = WindowKind.DIVIDER),
            window(4, null, popup, kind = WindowKind.SYSTEM),
            window(5, null, popup, kind = WindowKind.OVERLAY),
        )
        assertTrue(decision.unsure.isEmpty())
        assertTrue(decision.covers.isEmpty())
    }

    @Test
    fun theLockDialogCoversItsWindowAndStaysOnScreen() {
        val small = WindowBox(100, 900, 980, 1300)
        val box = WindowPlan.gateBox(small, 1080, 2340, 960, 1680)
        assertEquals(WindowBox(60, 260, 1020, 1940), box)
        val low = WindowPlan.gateBox(WindowBox(0, 2000, 1080, 2340), 1080, 2340, 960, 1680)
        assertEquals(WindowBox(0, 660, 1080, 2340), low)
    }
}
