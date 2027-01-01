package com.deeper.hirz

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.lock.Duress
import com.deeper.hirz.lock.FaceDown
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.system.DuressQuiet
import com.deeper.hirz.system.IntruderCamera
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/** Guest code, duress code, black screen, intruder photo and face-down lock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class GuardTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val chat = "com.example.chat"
    private val bank = "com.example.bank"
    private var now = 1_000_000L
    private var photos = 0
    private var photoWorks = true
    private val store get() = HirzStore.get(context)

    private val real = "1234"
    private val guest = "5678"
    private val duress = "908172"

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        store.reset()
        store.setPin(real)
        store.setDeadMode(false)
        store.setLocked(chat, true)
        store.setLocked(bank, true)
        LockGuard.lockAll()
        LockPresence.left()
        Guest.end()
        Decoy.clear()
        Session.lock()
        Guest.clock = { now }
        IntruderCamera.shoot = { _, done ->
            photos++
            done(photoWorks)
        }
    }

    @After
    fun tearDown() {
        Guest.end()
        Session.lock()
        Guest.clock = android.os.SystemClock::elapsedRealtime
    }

    private fun lockScreen(app: String = chat) = ActivityScenario.launch<LockActivity>(
        Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, app),
    )

    private fun type(digits: String) {
        digits.forEach { compose.onNodeWithTag("key-$it").performClick() }
        compose.onNodeWithTag("code-done").performClick()
        compose.waitForIdle()
    }

    private fun shown(id: Int) = AppPrefs.localized(context).getString(id)

    /** Whether opening [app] brings up a lock screen. */
    private fun asksFor(app: String): Boolean {
        val controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        val service = controller.get()
        while (shadowOf(context).nextStartedActivity != null) Unit
        LockPresence.left()
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = app
        service.onAccessibilityEvent(event)
        val asked = shadowOf(context).nextStartedActivity != null
        controller.destroy()
        return asked
    }

    @Test
    fun theCodesMustBeDifferentAndNotOneSlipFromStartingDuress() {
        assertFalse(store.setGuestPin(real))
        assertTrue(store.setGuestPin(guest))
        assertFalse(store.setPin(guest))
        assertFalse(store.setDuressCode("567890", "0000")) // the real code must be right
        assertFalse(store.setDuressCode("123", real)) // too short, and begins the real code
        assertFalse(store.setDuressCode(real, real))
        assertFalse(store.setDuressCode("1235", real)) // one key wrong
        assertFalse(store.setDuressCode("2134", real)) // two keys swapped
        assertFalse(store.setDuressCode("12345", real)) // one key extra
        assertFalse(store.setDuressCode(guest, real))
        assertTrue(store.setDuressCode(duress, real))
        assertFalse(store.setGuestPin(duress))
        assertFalse(store.setGuestPin(duress.dropLast(1))) // one extra key would start duress
        assertFalse(store.setGuestPin(duress.drop(1)))
        assertEquals(PinResult.DURESS, store.checkPin(duress, lockScreen = true))
        // A new real code turns the duress code off, and says so in settings.
        assertTrue(store.setPin("4321"))
        assertEquals(null, store.current.duressHash)
        assertTrue(store.current.duressDropped)
        assertEquals(PinResult.GUEST, store.checkPin(guest, lockScreen = true))
        assertTrue(store.setDuressCode(duress, "4321"))
        assertFalse(store.current.duressDropped)
    }

    @Test
    fun theGuestAndDuressCodesDoNotClearOrAddFailures() {
        store.setGuestPin(guest)
        store.setDuressCode(duress, real)
        repeat(3) { store.checkPin("0000", lockScreen = true) }
        store.checkPin(guest, lockScreen = true)
        assertEquals(PinResult.DURESS, store.checkPin(duress, lockScreen = true))
        assertEquals(3, store.failedAttempts())
        // The start of the duress code is just a wrong code now.
        assertEquals(PinResult.REJECTED, store.checkPin(duress.take(4), lockScreen = true))
        assertEquals(4, store.failedAttempts())
        // Anywhere but the lock screen the guest code is simply wrong.
        assertEquals(PinResult.REJECTED, store.checkPin(guest))
    }

    @Test
    fun theGuestCodeOpensOnlyTheGuestList() {
        store.setGuestPin(guest)
        store.setGuestApp(chat, true)
        lockScreen(bank).use {
            type(guest)
            compose.onNodeWithText(shown(R.string.lock_wrong_pin)).assertExists()
        }
        Session.unlock()
        LockGuard.markUnlocked(bank, 600)
        lockScreen(chat).use { scenario ->
            type(guest)
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
        assertTrue(Guest.isActive(store.current))
        assertFalse(Session.unlocked)
        assertFalse(asksFor(chat))
        assertTrue(asksFor(bank))
    }

    @Test
    fun guestModeEndsWhenIdleWhenClosedAndWhenTheScreenGoesOff() {
        store.setGuestPin(guest)
        store.setGuestApp(chat, true)
        Guest.start()
        now += 300_001
        assertTrue(asksFor(chat))

        Guest.start()
        lockScreen(bank).use { scenario ->
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        assertFalse(Guest.isActive(store.current))

        Guest.start()
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(Guest.isActive(store.current))
    }

    @Test
    fun typingTheDuressCodeLocksEverythingAndOnlyTheRealCodeEndsIt() {
        store.setDuressCode(duress, real)
        store.setAutoLockSeconds(60)
        LockGuard.markUnlocked(bank, 600)
        val before = store.current
        lockScreen().use { scenario ->
            type(duress)
            compose.onNodeWithText(shown(R.string.lock_wrong_pin)).assertExists()
            scenario.onActivity { assertFalse(it.isFinishing) }
            assertTrue(store.current.duressActive)
            assertFalse(LockGuard.isUnlocked(bank))
            assertEquals(0, store.failedAttempts())
            // Nothing was removed.
            assertEquals(before.lockedApps, store.current.lockedApps)
            type(real)
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
        assertFalse(store.current.duressActive)
    }

    @Test
    fun duressIsSavedSoARestartDoesNotLiftIt() {
        // Separate instances on this test's own storage: the shared one may belong to an earlier test.
        val writer = HirzStore.newInstance(context)
        writer.setDuressActive(true)
        assertTrue(HirzStore.newInstance(context).current.duressActive)
        writer.reset()
        assertFalse(HirzStore.newInstance(context).current.duressActive)
    }

    @Test
    fun duressQuietsThePhoneAndPutsItBack() {
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationPolicyAccessGranted(true)
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        store.setDuressQuiet(true)
        Duress.start(context)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, manager.currentInterruptionFilter)
        // What start-up does after a crash or a restart.
        DuressQuiet.restore(context)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
        Duress.end(context)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
    }

    @Test
    fun theScreenTurnsBlackAfterTheChosenNumberOfWrongCodesAndBackLeaves() {
        store.setBlackScreen(true)
        lockScreen().use { scenario ->
            repeat(2) { type("0000") }
            compose.onNodeWithTag("key-1").assertExists()
            type("0000")
            compose.onNodeWithTag("key-1").assertDoesNotExist()
            compose.onNodeWithText(shown(R.string.lock_wrong_pin)).assertDoesNotExist()
            assertTrue(compose.onRoot().fetchSemanticsNode().children.isEmpty())
            // Failures are counted as before: the lockout is still two tries away.
            assertEquals(3, store.failedAttempts())
            assertEquals(0L, store.lockoutRemainingMs())
            scenario.onActivity {
                it.onBackPressedDispatcher.onBackPressed()
                assertTrue(it.isFinishing)
            }
        }
        lockScreen().use { compose.onNodeWithTag("key-1").assertExists() }
    }

    @Test
    fun onePhotoAtTheFirstWrongCodeOnlyWhenOnAndAllowed() {
        shadowOf(context).grantPermissions(Manifest.permission.CAMERA)
        lockScreen().use { type("0000") }
        assertEquals(0, photos)
        store.setIntruderPhoto(true)
        lockScreen().use {
            type("0000")
            type("0000")
        }
        assertEquals(1, photos)
        shadowOf(context).denyPermissions(Manifest.permission.CAMERA)
        lockScreen().use { type("0000") }
        assertEquals(1, photos)
        assertEquals("2026-12-29_09-05-07.jpg", IntruderCamera.fileName(LocalDateTime.of(2026, 12, 29, 9, 5, 7)))
        assertTrue(IntruderCamera.directory(context).path.startsWith(context.filesDir.path))
    }

    @Test
    fun aPhotoThatFailsIsTriedAgainOnTheNextWrongCode() {
        shadowOf(context).grantPermissions(Manifest.permission.CAMERA)
        store.setIntruderPhoto(true)
        photoWorks = false
        lockScreen().use {
            type("0000")
            type("0000")
            assertEquals(2, photos)
            photoWorks = true
            type("0000")
            type("0000")
        }
        assertEquals(3, photos)
    }

    @Test
    fun aCameraThatCannotBeUsedSaysWhy() {
        IntruderCamera.logFile(context).delete()
        IntruderCamera.shoot = IntruderCamera::open
        var saved: Boolean? = null
        shadowOf(context).denyPermissions(Manifest.permission.CAMERA)
        IntruderCamera.capture(context) { saved = it }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, saved)
        assertTrue(IntruderCamera.logFile(context).readText().contains("permission"))
        saved = null
        shadowOf(context).grantPermissions(Manifest.permission.CAMERA)
        IntruderCamera.capture(context) { saved = it }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, saved)
        assertTrue(IntruderCamera.logFile(context).readText().contains("no front camera"))
    }

    @Test
    fun faceDownHasToLastAMomentAndEndsOnPickingUp() {
        val sensor = FaceDown { now }
        sensor.reading(-9.8f)
        assertFalse(sensor.isDown)
        now += 200
        sensor.reading(9.8f)
        now += 600
        sensor.reading(-9.8f)
        assertFalse(sensor.isDown)
        now += 500
        sensor.reading(-9.8f)
        assertTrue(sensor.isDown)
        sensor.reading(-7.5f)
        assertTrue(sensor.isDown)
        sensor.reading(0f)
        assertFalse(sensor.isDown)
    }

    @Test
    fun theLockScreenLooksTheSameWithEverythingSetUp() {
        fun texts() = lockScreen().use {
            compose.waitForIdle()
            compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
                fun walk(node: androidx.compose.ui.semantics.SemanticsNode): String =
                    "${node.boundsInRoot} ${node.config.toList().map { it.key.name }}" +
                        node.children.joinToString("", "(", ")") { walk(it) }
                walk(root)
            }
        }
        val plain = texts()
        store.setGuestPin(guest)
        store.setDuressCode(duress, real)
        store.setBlackScreen(true)
        store.setFaceDownLock(true)
        store.setIntruderPhoto(true)
        assertEquals(plain, texts())
        assertNotNull(plain)
        assertNull(shadowOf(context).nextStartedActivity)
    }
}
