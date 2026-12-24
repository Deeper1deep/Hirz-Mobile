package com.deeper.hirz

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.deeper.hirz.ui.screens.AppsScreen
import com.deeper.hirz.ui.screens.HomeScreen
import com.deeper.hirz.ui.screens.RulesScreen
import com.deeper.hirz.ui.screens.SettingsScreen
import com.deeper.hirz.ui.theme.HirzTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * Renders the real Compose screens to PNG so the design can be checked as
 * pixels, not as intentions. Arabic locale, so the layout is RTL.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-rEG-w412dp-h915dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun arabicLocale() {
        Locale.setDefault(Locale.forLanguageTag("ar"))
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { HirzTheme { content() } }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun home() = shot("01-home") {
        HomeScreen(protectedCount = 7, lockedNow = 3, unlocksToday = 12, protectionOn = true)
    }

    @Test
    fun apps() = shot("02-apps") { AppsScreen() }

    @Test
    fun settings() = shot("03-settings") { SettingsScreen() }

    @Test
    fun autoUnlock() = shot("04-auto-unlock") { RulesScreen() }
}
