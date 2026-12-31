package com.deeper.hirz

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.service.HirzAccessibilityService
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/** A locked app is covered at once, again on every return, and Hirz's windows cannot be captured. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class CoverTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val home = "com.example.home"
    private lateinit var controller: ServiceController<HirzAccessibilityService>
    private val service get() = controller.get()

    @Before
    fun setUp() {
        val store = HirzStore.get(context)
        store.reset()
        store.setPin("1234")
        store.setDeadMode(false)
        store.setLocked(bank, true)
        LockGuard.lockAll()
        LockPresence.watcher = null
        LockPresence.left()
        val launcher = ComponentName(home, "$home.Launcher")
        shadowOf(context.packageManager).addActivityIfNotPresent(launcher)
        shadowOf(context.packageManager).addIntentFilterForActivity(
            launcher,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
        controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        started()
    }

    @After
    fun tearDown() {
        controller.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun front(app: String) {
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = app
        service.onAccessibilityEvent(event)
    }

    /** Whether a lock screen was asked for since the last call. */
    private fun started(): Boolean {
        var any = false
        while (shadowOf(context).nextStartedActivity != null) any = true
        return any
    }

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun lockScreen() = ActivityScenario.launch<LockActivity>(
        Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
    )

    @Test
    fun moreEventsForTheSameAppDoNotPutOffGivingUp() {
        front(bank)
        pass(2_000)
        front(bank)
        pass(1_100)
        // The lock screen has been asked for and has not arrived: the sheet waits for it
        // rather than closing the app the owner has just opened.
        assertTrue(service.cover.isUp)
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
        pass(13_000)
        // Waiting is not for ever: a lock screen that never comes still gives up.
        assertFalse(service.cover.isUp)
        assertEquals(1, shadowOf(service).globalActionsPerformed.size)
        pass(10_000)
        assertEquals(1, shadowOf(service).globalActionsPerformed.size)
    }

    @Test
    fun theAppIsCoveredAsSoonAsItComesUp() {
        front(bank)
        assertTrue(service.cover.isUp)
        assertTrue(started())
        LockPresence.shown(bank)
        LockPresence.drawn()
        assertFalse(service.cover.isUp)
    }

    @Test
    fun aCoverWaitsForALockScreenThatIsOnItsWay() {
        front(bank)
        pass(3_100)
        assertTrue(service.cover.isUp)
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
        LockPresence.shown(bank)
        LockPresence.drawn()
        assertFalse(service.cover.isUp)
    }

    @Test
    fun aCoverWithNoLockScreenBehindItGoesHomeAndComesOff() {
        front(bank)
        pass(3_100)
        assertTrue(service.cover.isUp)
        pass(13_000)
        assertFalse(service.cover.isUp)
        assertEquals(
            listOf(AccessibilityService.GLOBAL_ACTION_HOME),
            shadowOf(service).globalActionsPerformed,
        )
    }

    @Test
    fun goingHomeTakesTheCoverOff() {
        front(bank)
        front(home)
        assertFalse(service.cover.isUp)
    }

    /** The app's window came back before the lock screen had noticed it was no longer in front. */
    @Test
    fun anAppThatTookTheLockScreensPlaceIsLockedAgain() {
        front(bank)
        started()
        LockPresence.shown(bank)
        LockPresence.drawn()
        front(bank)
        assertFalse(started())
        LockPresence.left()
        pass(800)
        assertTrue(started())
        assertTrue(service.cover.isUp)
    }

    @Test
    fun aLateEventBeforeGoingHomeDoesNotBringTheLockBack() {
        front(bank)
        started()
        LockPresence.shown(bank)
        LockPresence.drawn()
        front(bank)
        LockPresence.left()
        front(home)
        pass(800)
        assertFalse(started())
    }

    @Test
    fun homeFromTheLockScreenLeavesNothingBehindAndReturningLocksAgain() {
        lockScreen().use { scenario ->
            compose.waitForIdle()
            scenario.onActivity {
                val leave = android.app.Activity::class.java.getDeclaredMethod("onUserLeaveHint")
                leave.isAccessible = true
                leave.invoke(it)
                assertTrue(it.isFinishing)
            }
        }
        front(home)
        started()
        front(bank)
        assertTrue(started())
        assertTrue(service.cover.isUp)
    }

    @Test
    fun theLockScreenAndHirzItselfCannotBeCaptured() {
        lockScreen().use { scenario ->
            scenario.onActivity {
                assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            }
        }
    }

    @Test
    fun theLockScreenHasATaskOfItsOwnThatIsKeptOutOfRecents() {
        val info = context.packageManager.getActivityInfo(ComponentName(context, LockActivity::class.java), 0)
        assertEquals(context.packageName + ".lock", info.taskAffinity)
        assertTrue(info.flags and android.content.pm.ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS != 0)
    }
}
