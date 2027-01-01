package com.deeper.hirz

import android.content.Context
import android.content.Intent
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
import com.deeper.hirz.ui.screens.graceLabel
import com.deeper.hirz.ui.screens.graceOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * He asked for the lock to be able to come back the moment he leaves a locked app, instead of
 * the shortest delay the app offered. The shortest choice reads as "Immediately", is stored as
 * zero seconds, and leaves the app open only for as long as its own window is on screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class GraceOptionTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val locked = "com.example.locked"

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        val store = HirzStore.get(context)
        store.reset()
        store.setDeadMode(false)
        store.setPin("147258")
        store.setLocked(locked, true)
        LockGuard.lockAll()
        LockPresence.left()
    }

    @Test
    fun theShortestGraceIsImmediately() {
        assertEquals("Immediately", graceLabel(context, 0))
    }

    @Test
    @Config(sdk = [34, 35], qualifiers = "ar")
    fun theShortestGraceIsImmediatelyInArabic() {
        assertEquals("فوراً", graceLabel(context, 0))
    }

    @Test
    fun thePickerOffersItFirstAndLeavesTheRestInPlace() {
        assertEquals(listOf(0, 15, 30, 60, 120, 300), graceOptions)
    }

    @Test
    fun theDefaultStaysWhereItWas() {
        assertEquals(60, HirzStore.get(context).current.autoLockSeconds)
    }

    @Test
    fun withNoGraceTheAppStaysOpenWhileHeIsInIt() {
        val store = HirzStore.get(context)
        store.setAutoLockSeconds(0)
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, locked),
        ).use { scenario ->
            compose.onNodeWithTag("code-field").performTextInput("147258")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
        assertFalse("no grace means the clock never holds it open", LockGuard.isUnlocked(locked))
        assertTrue(
            "the app he just unlocked stays open while its window is on screen",
            LockGuard.isHeldOpen(locked),
        )
    }

    @Test
    fun leavingTheAppDropsTheOpenWindowSoItAsksAgain() {
        HirzStore.get(context).setAutoLockSeconds(0)
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, locked),
        ).use { scenario ->
            compose.onNodeWithTag("code-field").performTextInput("147258")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
        // The app is on screen, then he leaves it: that is when the entry goes.
        LockGuard.keepOpen(setOf(locked))
        LockGuard.keepOpen(emptySet())
        assertFalse(LockGuard.isUnlocked(locked))
        assertFalse(LockGuard.isHeldOpen(locked))
    }
}
