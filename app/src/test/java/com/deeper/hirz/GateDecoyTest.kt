package com.deeper.hirz

import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.graphics.Insets
import androidx.compose.ui.unit.dp
import android.view.ViewGroup
import android.content.Context
import android.hardware.biometrics.BiometricManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.system.Fingerprint
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBiometricManager

/** Hirz's own code screen under the decoy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class GateDecoyTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store get() = HirzStore.get(context)

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        store.reset()
        store.setPin("1234")
        store.setDecoyEnabled(true)
        AppPrefs.setOnboardingStep(context, AppPrefs.DONE)
        Decoy.clear()
        Guest.end()
        Session.lock()
    }

    @After
    fun tearDown() {
        Fingerprint.show = Fingerprint::platformPrompt
        Decoy.clear()
        Session.lock()
    }

    private fun open() = ActivityScenario.launch(MainActivity::class.java)

    private fun shown(id: Int) = AppPrefs.localized(context).getString(id)

    private fun type(code: String) {
        code.forEach { compose.onNodeWithTag("key-$it").performClick() }
        compose.onNodeWithTag("code-done").performClick()
        compose.waitForIdle()
    }

    private fun leaveAndReturn(scenario: ActivityScenario<MainActivity>) {
        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    private fun doubleTapTopLeft() {
        compose.onRoot().performTouchInput { doubleClick(Offset(10f, 10f)) }
        compose.waitForIdle()
    }

    @Test
    fun theRightCodeIsRefusedFirstWithTheOrdinaryWrongMessage() {
        open().use {
            repeat(2) {
                type("1234")
                compose.onNodeWithText(shown(R.string.lock_wrong_pin)).assertExists()
                assertFalse(Session.unlocked)
            }
            type("1234")
            assertTrue(Session.unlocked)
        }
    }

    @Test
    fun leavingStartsTheCountOver() {
        open().use { scenario ->
            type("1234")
            type("1234")
            leaveAndReturn(scenario)
            type("1234")
            type("1234")
            assertFalse(Session.unlocked)
            type("1234")
            assertTrue(Session.unlocked)
        }
    }

    @Test
    fun aSettingsTripAsksAgainOnlyWithTheDecoyOn() {
        open().use { scenario ->
            repeat(3) { type("1234") }
            Session.beginSystemTrip()
            leaveAndReturn(scenario)
            assertFalse(Session.unlocked)
            compose.onNodeWithText(shown(R.string.gate_title)).assertExists()
        }
        store.setDecoyEnabled(false)
        open().use { scenario ->
            type("1234")
            assertTrue(Session.unlocked)
            Session.beginSystemTrip()
            leaveAndReturn(scenario)
            assertTrue(Session.unlocked)
        }
    }

    @Test
    fun theCornerStopsTheFingerprintHereToo() {
        val manager = context.getSystemService(BiometricManager::class.java)
        Shadow.extract<ShadowBiometricManager>(manager).setCanAuthenticate(true)
        var prompts = 0
        Fingerprint.show = { _, _, _ -> prompts++ }
        open().use {
            doubleTapTopLeft()
            assertTrue(Decoy.fingerprintOff)
            compose.onNodeWithTag("key-biometric").performClick()
            compose.waitForIdle()
            assertEquals(0, prompts)
            assertFalse(Session.unlocked)
            // Switched back on, the same key asks again: the recorder does see a prompt.
            doubleTapTopLeft()
            compose.onNodeWithTag("key-biometric").performClick()
            compose.waitForIdle()
            assertEquals(1, prompts)
        }
    }

    @Test
    fun theRecoveryCodeStillWorks() {
        val code = store.createRecoveryCode()!!
        open().use {
            compose.onNodeWithText(shown(R.string.lock_forgot)).performScrollTo().performClick()
            compose.onNode(hasSetTextAction()).performTextInput(code)
            compose.onNodeWithText(shown(R.string.recovery_verify)).performScrollTo().performClick()
            type("5678")
            type("5678")
            assertTrue(Session.unlocked)
        }
    }

    @Test
    fun aFreshInstallIsNeverAskedForACode() {
        store.reset()
        AppPrefs.setOnboardingStep(context, 0)
        open().use {
            compose.waitForIdle()
            compose.onNodeWithText(shown(R.string.gate_title)).assertDoesNotExist()
        }
    }

    @Test
    fun theCornerIsReachableWithSystemBarsOnScreen() {
        open().use { scenario ->
            compose.waitForIdle()
            fun headingTop() = compose.onNodeWithText(AppPrefs.localized(context).getString(R.string.lock_enter_pin))
                .fetchSemanticsNode().boundsInRoot.top
            val before = headingTop()
            val bar = 96
            scenario.onActivity {
                val insets = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, bar, 0, 0))
                    .build()
                val content = it.findViewById<ViewGroup>(android.R.id.content)
                ViewCompat.dispatchApplyWindowInsets(content.getChildAt(0), insets)
            }
            compose.waitForIdle()
            // The bars really are there: the content moved down out of their way.
            assertTrue(headingTop() > before)
            val size = with(compose.onRoot().fetchSemanticsNode().layoutInfo.density) { 64.dp.toPx() }
            fun doubleTap(x: Float, y: Float) {
                compose.onRoot().performTouchInput { doubleClick(Offset(x, y)) }
                compose.waitForIdle()
            }
            // The window's own corner belongs to the target, not to padding above it.
            doubleTap(2f, 2f)
            assertTrue(Decoy.fingerprintOff)
            // And it reaches a full thumb below the status bar, where real touches arrive.
            doubleTap(size - 4f, bar + size - 4f)
            assertFalse(Decoy.fingerprintOff)
            // No further than that.
            doubleTap(size / 2, bar + size + 8f)
            assertFalse(Decoy.fingerprintOff)
        }
    }
}
