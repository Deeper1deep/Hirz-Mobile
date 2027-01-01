package com.deeper.hirz

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowRecord
import com.deeper.hirz.service.HirzAccessibilityService
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.util.concurrent.TimeUnit

/**
 * He set the lock to come back immediately and could not get into a locked app at all: the
 * lock came back in the same second he unlocked it. And apps he never chose to lock were
 * getting a lock screen. Both are here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35], qualifiers = "w411dp-h891dp")
class ZeroGraceTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val news = "com.example.news"
    private val home = "com.example.home"
    private val store get() = HirzStore.get(context)
    private val whole = WindowBox(0, 0, 411, 891)
    private var shown = emptyList<WindowRecord>()
    private var controller: ServiceController<HirzAccessibilityService>? = null

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        HirzStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        store.reset()
        store.setPin("147258")
        store.setDeadMode(false)
        store.setLocked(bank, true)
        store.setAutoLockSeconds(0)
        LockGuard.lockAll()
        LockPresence.watcher = null
        LockPresence.left()
        launchable(home, Intent.CATEGORY_HOME)
        launchable(bank, Intent.CATEGORY_LAUNCHER)
        launchable(news, Intent.CATEGORY_LAUNCHER)
    }

    @After
    fun tearDown() {
        controller?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
        store.reset()
    }

    private fun launchable(app: String, category: String) {
        val activity = ComponentName(app, "$app.Main")
        shadowOf(context.packageManager).addActivityIfNotPresent(activity)
        shadowOf(context.packageManager).addIntentFilterForActivity(
            activity,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(category)
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
    }

    private fun service(): HirzAccessibilityService {
        val built = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        controller = built
        built.get().windowSource = { shown }
        built.get().screenSource = { Point(411, 891) }
        starts()
        return built.get()
    }

    private fun HirzAccessibilityService.front(app: String) {
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = app
        onAccessibilityEvent(event)
    }

    private fun HirzAccessibilityService.windowsChanged(vararg windows: WindowRecord) {
        shown = windows.toList()
        onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOWS_CHANGED))
    }

    private fun starts(): List<Intent> = generateSequence { shadowOf(context).nextStartedActivity }.toList()
    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun unlockTheLockScreen() {
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
        ).use { scenario ->
            compose.onNodeWithTag("code-field").performTextInput("147258")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
    }

    private fun openTheLockScreenAndUnlock(service: HirzAccessibilityService) {
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
        ).use {
            service.front(bank)
            compose.onNodeWithTag("code-field").performTextInput("147258")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
        }
    }

    @Test
    fun withNoGraceTheLockDoesNotComeBackOnTheAppHeJustUnlocked() {
        val service = service()
        service.front(bank)
        assertEquals(bank, starts().lastOrNull()?.getStringExtra(LockActivity.EXTRA_PACKAGE))
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
        ).use {
            // The lock screen is in front, so the service remembers what it was covering.
            service.front(bank)
            compose.onNodeWithTag("code-field").performTextInput("147258")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
        }
        // What used to raise the lock again the moment the lock screen closed.
        pass(900)
        assertTrue(
            "the lock must not come back on the app he just unlocked",
            starts().isEmpty(),
        )
    }

    @Test
    fun leavingAndComingBackStillLocksWithNoGrace() {
        val service = service()
        service.front(bank)
        unlockTheLockScreen()
        service.windowsChanged(WindowRecord(2, WindowKind.APPLICATION, bank, whole, layer = 2, active = true))
        // He leaves the app.
        service.windowsChanged(WindowRecord(1, WindowKind.APPLICATION, home, whole, layer = 1, active = true))
        service.front(home)
        // And opens it again.
        service.front(bank)
        service.windowsChanged(WindowRecord(2, WindowKind.APPLICATION, bank, whole, layer = 2, active = true))
        assertEquals(
            "the lock he asked for comes back when he leaves and returns",
            bank,
            starts().lastOrNull()?.getStringExtra(LockActivity.EXTRA_PACKAGE),
        )
    }

    @Test
    fun anUnnamedWindowOverAnAppHeNeverLockedRaisesNoLockScreen() {
        val service = service()
        service.front(news)
        starts()
        repeat(4) {
            service.windowsChanged(
                WindowRecord(9, WindowKind.APPLICATION, null, whole, layer = 9, active = true),
            )
            pass(60)
        }
        assertTrue(
            "an app he never chose to lock must not get a lock screen",
            starts().isEmpty(),
        )
    }
}
