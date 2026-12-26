package com.deeper.hirz

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.nav.AppGate
import com.deeper.hirz.ui.nav.HirzNavHost
import com.deeper.hirz.ui.theme.HirzTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** With a code set, Hirz must ask for it before showing anything. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppGateTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        HirzStore.get(context).apply {
            reset()
            setPin("1234")
        }
        AppGate.lock()
    }

    @Test
    fun theCodeIsAskedForBeforeHome() {
        compose.setContent { HirzTheme { HirzNavHost() } }
        compose.onNodeWithText(context.getString(R.string.gate_title)).assertExists()
        compose.onNodeWithText(context.getString(R.string.nav_home)).assertDoesNotExist()
    }
}
