package com.deeper.hirz

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.deeper.hirz.ui.screens.AddAppsScreen
import com.deeper.hirz.ui.screens.AutomationScreen
import com.deeper.hirz.ui.screens.ProtectedAppsScreen
import com.deeper.hirz.ui.screens.TimeWindowsScreen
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

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { HirzTheme(darkTheme = dark) { content() } }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun home() = shot("01-home") { HomeScreen(protectionOn = true) }

    @Test
    fun homeDark() = shot("01b-home-dark", dark = true) {
        HomeScreen(protectionOn = true)
    }

    @Test
    fun apps() = shot("02-apps") { ProtectedAppsScreen() }

    @Test
    fun settingsDark() = shot("03b-settings-dark", dark = true) { SettingsScreen() }

    @Test
    fun addApps() = shot("05-add-apps") { AddAppsScreen() }

    @Test
    fun automation() = shot("06-automation") { AutomationScreen() }

    @Test
    fun timeWindows() = shot("07-time") { TimeWindowsScreen() }

    @Test
    fun settings() = shot("03-settings") { SettingsScreen() }

    @Test
    fun autoUnlock() = shot("04-auto-unlock") { RulesScreen() }
}
