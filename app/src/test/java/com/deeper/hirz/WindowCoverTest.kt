package com.deeper.hirz

import android.accessibilityservice.AccessibilityService
import android.graphics.Point
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowRecord
import com.deeper.hirz.service.HirzAccessibilityService
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/** The service puts covers over locked windows, moves them, and fails closed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35], qualifiers = "w411dp-h891dp")
class WindowCoverTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val news = "com.example.news"
    private val screen = Point(411, 891)
    private val popup = WindowBox(20, 100, 391, 780)
    private var shown = emptyList<WindowRecord>()
    private var holds = true
    private lateinit var controller: ServiceController<HirzAccessibilityService>
    private val service get() = controller.get()

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        val store = HirzStore.get(context)
        store.reset()
        store.setPin("1234")
        store.setDeadMode(false)
        store.setLocked(bank, true)
        LockGuard.lockAll()
        LockPresence.watcher = null
        LockPresence.left()
        Guest.end()
        Decoy.clear()
        controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        service.windowSource = { shown }
        service.screenSource = { screen }
        service.windowCovers.placed = { _, _ -> holds }
    }

    @After
    fun tearDown() {
        controller.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun window(id: Int, app: String?, box: WindowBox) =
        WindowRecord(id, WindowKind.APPLICATION, app, box, layer = id)

    private fun underneath() = window(1, news, WindowBox(0, 0, 411, 891))

    private fun changed(vararg windows: WindowRecord) {
        shown = windows.toList()
        service.onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOWS_CHANGED))
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun homes() = shadowOf(service).globalActionsPerformed.count { it == AccessibilityService.GLOBAL_ACTION_HOME }

    private fun inset(box: WindowBox) = WindowBox(box.left + 1, box.top + 1, box.right - 1, box.bottom - 1)

    @Test
    fun aPopUpBehindAnotherAppIsCoveredAndTheCoverFollowsIt() {
        changed(underneath(), window(2, bank, popup))
        assertEquals(mapOf(bank to inset(popup)), service.windowCovers.boxes())
        val moved = WindowBox(0, 50, 300, 700)
        changed(underneath(), window(2, bank, moved))
        assertEquals(mapOf(bank to inset(moved)), service.windowCovers.boxes())
        assertNull(shadowOf(context).nextStartedActivity)
        changed(underneath())
        assertTrue(service.windowCovers.boxes().isEmpty())
    }

    @Test
    fun anEventFromACoveredPopUpStartsNoFullScreenLock() {
        shown = listOf(underneath(), window(2, bank, popup))
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = bank
        service.onAccessibilityEvent(event)
        assertFalse(service.cover.isUp)
        assertNull(shadowOf(context).nextStartedActivity)
        assertTrue(service.windowCovers.isUp)
    }

    @Test
    fun theRightCodeOnTheCoverOpensThatWindowAndKeepsItOpen() {
        changed(underneath(), window(2, bank, popup))
        "1234".forEach {
            compose.onNodeWithTag("key-$it").performScrollTo().performClick()
        }
        compose.onNodeWithTag("code-done").performScrollTo().performClick()
        compose.waitForIdle()
        assertFalse(service.windowCovers.isUp)
        pass(600_000)
        changed(underneath(), window(2, bank, WindowBox(0, 50, 300, 700)))
        assertFalse(service.windowCovers.isUp)
        assertEquals(0, homes())
        // Once the window has gone, opening it again asks again.
        changed(underneath())
        changed(underneath(), window(2, bank, popup))
        assertTrue(service.windowCovers.isUp)
    }

    @Test
    fun aCoverThatIsNotWhereItShouldBeSendsHomeAndTakesTheWholeScreen() {
        holds = false
        changed(underneath(), window(2, bank, popup))
        pass(600)
        assertEquals(1, homes())
        assertEquals(mapOf(bank to WindowBox(0, 0, 411, 891)), service.windowCovers.boxes())
        changed(underneath())
        assertTrue(service.windowCovers.isUp)
    }

    @Test
    fun aCoverThatKeepsBeingPutBackSendsHome() {
        repeat(3) {
            changed(underneath(), window(2, bank, popup))
            changed(underneath())
        }
        assertEquals(0, homes())
        changed(underneath(), window(2, bank, popup))
        assertEquals(1, homes())
    }

    @Test
    fun aWindowThatStaysUnnamedIsLeftAlone() {
        changed(underneath(), window(2, null, popup))
        assertEquals(0, homes())
        pass(1_000)
        // Sending the phone home here closed every app the owner opened: a cold launch
        // brings up unnamed windows for a moment. It is written down and left alone.
        assertEquals(0, homes())
        changed(underneath(), window(2, null, popup))
        pass(2_000)
        assertEquals(0, homes())
    }

    @Test
    fun theWholeScreenLockHasAWayOut() {
        holds = false
        changed(underneath(), window(2, bank, popup))
        pass(600)
        compose.onNodeWithTag("cover-close").performClick()
        compose.waitForIdle()
        assertFalse(service.windowCovers.isUp)
        assertEquals(2, homes())
    }

    private val installer = "com.android.packageinstaller"

    private fun installerDialog() {
        com.deeper.hirz.ui.AppPrefs.setOnboardingStep(context, com.deeper.hirz.ui.AppPrefs.DONE)
        changed(underneath(), window(2, installer, WindowBox(20, 300, 391, 600)))
    }

    private fun next(): android.content.Intent? = shadowOf(context).nextStartedActivity

    /** brief-installer-bio 2.1: a real activity over that window, not a sheet from the service. */
    @Test
    fun anInstallerDialogGetsALockDialogOverItAndOnlyOne() {
        installerDialog()
        val asked = next()!!
        assertEquals("com.deeper.hirz.lock.LockGateActivity", asked.component!!.className)
        val box = asked.getIntArrayExtra("com.deeper.hirz.extra.BOX")!!
        assertTrue(box[0] <= 20 && box[1] <= 300 && box[2] >= 391 && box[3] >= 600)
        assertFalse(service.windowCovers.isUp)
        assertTrue(service.cover.isUp)
        installerDialog()
        assertNull(next())
    }

    @Test
    fun aLockDialogThatNeverShowsGivesWayToTheFullScreenLock() {
        installerDialog()
        next()
        pass(1_600)
        assertEquals("com.deeper.hirz.lock.LockActivity", next()!!.component!!.className)
        assertTrue(service.cover.isUp)
    }

    @Test
    fun theLockDialogShowsTheKeypadAndOpensTheInstaller() {
        val asked = com.deeper.hirz.lock.LockGateActivity.dialog(context, installer, WindowBox(20, 100, 391, 800))
        androidx.test.core.app.ActivityScenario.launch<com.deeper.hirz.lock.LockGateActivity>(asked).use { scenario ->
            scenario.onActivity {
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
                assertEquals(371, it.window.attributes.width)
                assertEquals(700, it.window.attributes.height)
            }
            "1234".forEach { compose.onNodeWithTag("key-$it").performScrollTo().performClick() }
            compose.onNodeWithTag("code-done").performScrollTo().performClick()
            compose.waitForIdle()
            assertTrue(LockGuard.isUnlocked(installer))
        }
    }

    @Test
    fun aFullScreenLockedAppIsAskedForOnce() {
        shown = listOf(WindowRecord(3, WindowKind.APPLICATION, bank, WindowBox(0, 0, 411, 891), layer = 3, active = true))
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = bank
        service.onAccessibilityEvent(event)
        assertTrue(service.cover.isUp)
        assertEquals(bank, shadowOf(context).nextStartedActivity.getStringExtra("com.deeper.hirz.extra.PACKAGE"))
        assertNull(shadowOf(context).nextStartedActivity)
        assertFalse(service.windowCovers.isUp)
    }
}
