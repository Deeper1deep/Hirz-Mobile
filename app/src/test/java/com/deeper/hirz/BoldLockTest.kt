package com.deeper.hirz

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockContent
import com.deeper.hirz.ui.theme.DesignStyle
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.LocalDesignStyle
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34, 35])
class BoldLockTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theBoldLockScreenStillUnlocks() {
        val store = HirzStore.newInstance(ApplicationProvider.getApplicationContext<Context>())
        store.reset()
        store.setPin("1234")
        var unlocked = false
        compose.setContent {
            CompositionLocalProvider(LocalDesignStyle provides DesignStyle.BOLD) {
                HirzTheme(darkTheme = true) {
                    LockContent(store, "com.example.bank", onUnlocked = { unlocked = true })
                }
            }
        }
        "1234".forEach { compose.onNodeWithTag("key-$it").performScrollTo().performClick() }
        compose.onNodeWithTag("code-done").performScrollTo().performClick()
        compose.waitUntil(10_000) { unlocked }
        assertTrue(unlocked)
    }
}
