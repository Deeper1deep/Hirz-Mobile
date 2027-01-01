package com.deeper.hirz

import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.graphics.Insets
import androidx.compose.ui.unit.dp
import android.view.ViewGroup
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.system.Fingerprint
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.cornerMarkForTest
import com.deeper.hirz.ui.AppPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadow.api.Shadow
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBiometricManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class DecoyTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val chat = "com.example.chat"
    private var now = 1_000_000L
    private val store get() = HirzStore.get(context)

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        store.reset()
        store.setPin("1234")
        store.setDeadMode(false)
        store.setLocked(chat, true)
        store.setDecoyEnabled(true)
        LockGuard.lockAll()
        Decoy.clear()
        Decoy.clock = { now }
    }

    @After
    fun tearDown() {
        Fingerprint.show = Fingerprint::platformPrompt
        Decoy.clock = android.os.SystemClock::elapsedRealtime
        Decoy.clear()
    }

    /** What the lock screen does with a typed code. */
    private fun enter(pin: String): PinResult {
        Decoy.input(store.current)
        return store.checkPin(pin) { Decoy.refuse(store.current) }
    }

    @Test
    fun theRightCodeIsRefusedTheConfiguredNumberOfTimesThenAccepted() {
        for (count in HirzState.DECOY_COUNTS) {
            store.setDecoyCount(count)
            repeat(count) { assertEquals(PinResult.DECOY, enter("1234")) }
            assertEquals(PinResult.ACCEPTED, enter("1234"))
            Decoy.clear()
        }
    }

    @Test
    fun aWrongCodeDoesNotChangeTheCount() {
        assertEquals(PinResult.DECOY, enter("1234"))
        assertEquals(PinResult.REJECTED, enter("0000"))
        assertEquals(PinResult.DECOY, enter("1234"))
        assertEquals(PinResult.ACCEPTED, enter("1234"))
    }

    @Test
    fun aPauseLongerThanTheIdlePeriodStartsTheCountOver() {
        enter("1234")
        now += 60_000
        assertEquals(PinResult.DECOY, enter("1234"))
        now += 60_001
        assertEquals(PinResult.DECOY, enter("1234"))
        assertEquals(PinResult.DECOY, enter("1234"))
        assertEquals(PinResult.ACCEPTED, enter("1234"))
    }

    @Test
    fun refusalsAreNotFailuresAndLeaveNoTrace() {
        repeat(4) { enter("0000") }
        repeat(2) { assertEquals(PinResult.DECOY, enter("1234")) }
        store.flush()
        assertEquals(4, store.failedAttempts())
        assertEquals(0L, store.lockoutRemainingMs())
        assertTrue(store.current.activity.isEmpty())
        assertEquals(PinResult.ACCEPTED, enter("1234"))
        assertEquals(0, store.failedAttempts())
    }

    @Test
    fun aLockoutComesBeforeTheDecoy() {
        store.clock = { now }
        repeat(5) { enter("0000") }
        val left = store.lockoutRemainingMs()
        assertTrue(left > 0)
        repeat(6) { assertEquals(PinResult.REJECTED, enter("1234")) }
        assertEquals(left, store.lockoutRemainingMs())
        assertEquals(5, store.failedAttempts())
        now += left
        repeat(2) { assertEquals(PinResult.DECOY, enter("1234")) }
        assertEquals(PinResult.ACCEPTED, enter("1234"))
        store.clock = android.os.SystemClock::elapsedRealtime
    }

    @Test
    fun turningItOffRestoresNormalBehaviourAtOnce() {
        enter("1234")
        Decoy.toggleFingerprint()
        store.setDecoyEnabled(false)
        assertFalse(Decoy.fingerprintOff)
        assertTrue(Decoy.fingerprintAllowed())
        assertEquals(PinResult.ACCEPTED, enter("1234"))
    }

    @Test
    fun theSettingsAreSavedAndOffByDefault() {
        // Separate instances on this test's own storage: the shared one may belong to an earlier test.
        val writer = HirzStore.newInstance(context)
        writer.setDecoyEnabled(true)
        writer.setDecoyCount(3)
        writer.setDecoyIdleSeconds(300)
        val reopened = HirzStore.newInstance(context).current
        assertTrue(reopened.decoyEnabled)
        assertEquals(3, reopened.decoyCount)
        assertEquals(300, reopened.decoyIdleSeconds)
        writer.reset()
        val fresh = HirzStore.newInstance(context).current
        assertFalse(fresh.decoyEnabled)
        assertEquals(2, fresh.decoyCount)
        assertEquals(60, fresh.decoyIdleSeconds)
    }

    /** The string in the language the lock screen is using. */
    private fun shown(id: Int) = AppPrefs.localized(context).getString(id)

    private fun lockScreen() = ActivityScenario.launch<LockActivity>(
        Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, chat),
    )

    private fun type(pin: String) {
        pin.forEach { compose.onNodeWithTag("key-$it").performClick() }
        compose.onNodeWithTag("code-done").performClick()
        compose.waitForIdle()
    }

    private fun doubleTapTopLeft() {
        compose.onRoot().performTouchInput { doubleClick(Offset(10f, 10f)) }
        compose.waitForIdle()
    }

    @Test
    fun onTheLockScreenARefusalReadsAsAWrongCode() {
        lockScreen().use { scenario ->
            repeat(2) {
                type("1234")
                compose.onNodeWithText(shown(R.string.lock_wrong_pin)).assertExists()
                compose.onNodeWithText(shown(R.string.decoy_title)).assertDoesNotExist()
                assertFalse(LockGuard.isUnlocked(chat))
            }
            store.flush()
            assertTrue(store.current.activity.none { it.kind == ActivityEntry.Kind.REFUSED })
            type("1234")
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
        assertTrue(LockGuard.isUnlocked(chat))
    }

    @Test
    fun closingTheLockScreenStartsTheCountOver() {
        lockScreen().use { scenario ->
            type("1234")
            type("1234")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        assertEquals(PinResult.DECOY, enter("1234"))
        assertEquals(PinResult.DECOY, enter("1234"))
    }

    @Test
    fun theCornerSwitchesTheFingerprintOffUntilTheNextUnlock() {
        lockScreen().use {
            doubleTapTopLeft()
            assertTrue(Decoy.fingerprintOff)
            doubleTapTopLeft()
            assertFalse(Decoy.fingerprintOff)
            doubleTapTopLeft()
        }
        // It outlives the lock screen, and only a successful unlock clears it.
        assertTrue(Decoy.fingerprintOff)
        lockScreen().use {
            repeat(3) { type("1234") }
        }
        assertFalse(Decoy.fingerprintOff)
    }

    @Test
    fun theCornerStillSwitchesTheFingerprintWithTheDecoyOff() {
        store.setDecoyEnabled(false)
        val manager = context.getSystemService(BiometricManager::class.java)
        Shadow.extract<ShadowBiometricManager>(manager).setCanAuthenticate(true)
        var prompts = 0
        Fingerprint.show = { _, _, _ -> prompts++ }
        lockScreen().use {
            compose.waitForIdle()
            prompts = 0
            doubleTapTopLeft()
            assertTrue(Decoy.fingerprintOff)
            compose.onNodeWithTag("key-biometric").performClick()
            compose.waitForIdle()
            assertEquals(0, prompts)
        }
        // The next lock screen does not ask by itself, and the code clears the switch.
        LockGuard.lockAll()
        lockScreen().use {
            compose.waitForIdle()
            assertEquals(0, prompts)
            type("1234")
        }
        assertFalse(Decoy.fingerprintOff)
    }

    @Test
    fun turningTheDecoyOnLeavesTheFingerprintSwitchedOff() {
        store.setDecoyEnabled(false)
        lockScreen().use {
            doubleTapTopLeft()
            doubleTapTopRight()
            assertTrue(store.current.decoyEnabled)
            assertTrue(Decoy.fingerprintOff)
        }
    }

    @Test
    fun eachCornerMarksWhatItsSwitchIsNowWithoutAddingAnythingToRead() {
        val marks = mutableListOf<Boolean>()
        cornerMarkForTest = { marks.add(it) }
        try {
            lockScreen().use {
                compose.waitForIdle()
                fun tree() = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().describe()
                val before = tree()
                doubleTapTopLeft()
                doubleTapTopLeft()
                doubleTapTopRight()
                doubleTapTopRight()
                assertEquals(listOf(false, true, false, true), marks)
                assertEquals(before, tree())
            }
        } finally {
            cornerMarkForTest = null
        }
    }

    @Test
    fun theFingerprintKeyStaysButOpensNothingWhileSwitchedOff() {
        val manager = context.getSystemService(BiometricManager::class.java)
        Shadow.extract<ShadowBiometricManager>(manager).setCanAuthenticate(true)
        var prompts = 0
        Fingerprint.show = { _, _, _ -> prompts++ }
        lockScreen().use {
            compose.waitForIdle()
            // Asked for by itself as the screen appeared.
            assertEquals(1, prompts)
            prompts = 0
            doubleTapTopLeft()
            compose.onNodeWithTag("key-biometric").performClick()
            compose.waitForIdle()
            assertEquals(0, prompts)
            doubleTapTopLeft()
            compose.onNodeWithTag("key-biometric").performClick()
            compose.waitForIdle()
            assertEquals(1, prompts)
        }
    }

    private fun doubleTapTopRight() {
        compose.onRoot().performTouchInput { doubleClick(Offset(width - 10f, 10f)) }
        compose.waitForIdle()
    }

    @Test
    fun theOtherCornerTurnsTheDecoyOnAndOffForGood() {
        lockScreen().use {
            doubleTapTopRight()
            assertFalse(store.current.decoyEnabled)
            assertFalse(HirzStore.newInstance(context).current.decoyEnabled)
            doubleTapTopRight()
            assertTrue(store.current.decoyEnabled)
        }
    }

    @Test
    fun theFingerprintIsAskedForOnAppearanceAndAfterEachWrongCodeOnly() {
        val manager = context.getSystemService(BiometricManager::class.java)
        Shadow.extract<ShadowBiometricManager>(manager).setCanAuthenticate(true)
        var prompts = 0
        Fingerprint.show = { _, cancel, _ ->
            prompts++
            // Turned down with its own button.
            cancel.cancel()
        }
        lockScreen().use {
            compose.waitForIdle()
            assertEquals(1, prompts)
            compose.mainClock.advanceTimeBy(5_000)
            compose.waitForIdle()
            assertEquals(1, prompts)
            type("0000")
            assertEquals(2, prompts)
            // Switched off in the hidden corner: a wrong code no longer asks.
            doubleTapTopLeft()
            type("0000")
            assertEquals(2, prompts)
        }
    }

    private fun SemanticsNode.describe(): String =
        "$boundsInRoot ${config.toList().map { it.key.name }}" + children.joinToString("", "(", ")") { it.describe() }

    private fun lockScreenNodes(enabled: Boolean): String {
        store.setDecoyEnabled(enabled)
        return lockScreen().use {
            compose.waitForIdle()
            compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().describe()
        }
    }

    @Test
    fun theLockScreenHasTheSameNodesWithTheFeatureOnOrOff() {
        assertEquals(lockScreenNodes(false), lockScreenNodes(true))
    }

    @Test
    fun theCornerIsClearOfThePad() {
        lockScreen().use {
            listOf("key-1", "key-4", "key-7", "key-delete").forEach { tag ->
                val key = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                assertFalse(tag, key.overlaps(Rect(0f, 0f, 44f, 44f)))
            }
        }
    }

    @Test
    fun theCornerIsReachableWithSystemBarsOnScreen() {
        lockScreen().use { scenario ->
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
