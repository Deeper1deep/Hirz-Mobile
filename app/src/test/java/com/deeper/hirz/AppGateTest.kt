package com.deeper.hirz

import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.nav.HirzRoot
import com.deeper.hirz.ui.theme.HirzTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With a code set, Hirz must ask for it before showing anything. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class AppGateTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        HirzStore.get(context).apply {
            reset()
            setPin("1234")
        }
        AppPrefs.setOnboardingStep(context, AppPrefs.DONE)
        Session.lock()
    }

    private fun show() = compose.setContent { HirzTheme { HirzRoot() } }

    private fun type(code: String) {
        code.forEach { compose.onNodeWithTag("key-$it").performClick() }
        compose.onNodeWithTag("code-done").performClick()
    }

    private fun text(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun theCodeIsAskedForBeforeHome() {
        show()
        text(R.string.gate_title).assertExists()
        text(R.string.nav_home).assertDoesNotExist()
    }

    @Test
    fun aWrongCodeKeepsTheAppClosed() {
        show()
        type("0000")
        text(R.string.lock_wrong_pin).assertExists()
        text(R.string.nav_home).assertDoesNotExist()
    }

    @Test
    fun theRightCodeOpensTheAppAndLeavingClosesIt() {
        show()
        type("1234")
        text(R.string.nav_home).assertExists()
        compose.runOnIdle { Session.lock() }
        text(R.string.gate_title).assertExists()
        text(R.string.nav_home).assertDoesNotExist()
    }

    @Test
    fun aRecoveryCodeReallyUnlocksAndSetsANewCode() {
        val store = HirzStore.get(context)
        val code = store.createRecoveryCode()!!
        show()
        text(R.string.lock_forgot).performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput(code)
        text(R.string.recovery_verify).performScrollTo().performClick()
        type("5678")
        type("5678")
        text(R.string.nav_home).assertExists()
        assertTrue(store.verifyPin("5678"))
        assertFalse(store.verifyPin("1234"))
        assertNull(store.current.recoveryHash)
    }
}
