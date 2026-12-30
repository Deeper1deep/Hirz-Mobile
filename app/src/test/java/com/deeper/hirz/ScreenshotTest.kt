package com.deeper.hirz

import com.deeper.hirz.ui.theme.DesignStyle
import com.deeper.hirz.ui.theme.LocalDesignStyle
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.robolectric.Shadows.shadowOf
import com.deeper.hirz.ui.LanguageMode
import com.deeper.hirz.ui.AppPrefs
import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.data.TrustedPlace
import com.deeper.hirz.lock.LockContent
import com.deeper.hirz.system.UpdateStatus
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.nav.HirzRoot
import com.deeper.hirz.ui.screens.*
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.LockTheme
import com.deeper.hirz.ui.components.LockSkin
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

private const val CHAT = "com.example.chat"
private const val BANK = "com.example.bank"

/**
 * Renders the real screens to PNG so the design can be checked as pixels.
 * The subclasses repeat the set in the other direction, theme and size.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Screens(
    private val variant: String,
    private val language: String,
    private val dark: Boolean,
    private val fontScale: Float = 1f,
) {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = HirzStore.get(context)

    private val apps = listOf("Chat", "Bank", "Gallery", "Mail", "Games", "Notes").map {
        InstalledApp(
            packageName = "com.example." + it.lowercase(),
            label = it,
            icon = ColorDrawable(0xFF6C8CFF.toInt()),
        )
    }

    @Before
    fun seed() {
        // The same choice and locale the app itself applies, so settings shows the right language.
        val arabic = language == "ar"
        AppPrefs.setLanguage(
            ApplicationProvider.getApplicationContext(),
            if (arabic) LanguageMode.ARABIC else LanguageMode.ENGLISH,
        )
        Locale.setDefault(Locale.forLanguageTag(if (arabic) "ar-EG-u-nu-latn" else language))
        store.reset()
        store.setPin("1234")
        Session.lock()
        name(CHAT, if (arabic) "الصور" else "Photos")
        name(BANK, if (arabic) "البنك" else "Bank")
    }

    private fun fill() {
        store.setLocked(CHAT, true)
        store.setLocked(BANK, true)
        store.trustWifi("Home 5G", true)
        store.addPlace(TrustedPlace("Office", 30.0, 31.0))
        store.addWindow(TimeWindow(CHAT, 22 * 60, 60, days = 0b0011111))
        store.addWindow(TimeWindow(BANK, 9 * 60, 17 * 60))
        store.log(ActivityEntry.Kind.AUTO_LOCK, CHAT)
        store.log(ActivityEntry.Kind.REFUSED, BANK)
        store.log(ActivityEntry.Kind.UNLOCKED, BANK)
    }

    /** Real app names in the renders, not test package names. */
    private fun name(packageName: String, label: String) {
        val manager = shadowOf(context.packageManager)
        manager.installPackage(
            PackageInfo().also {
                it.packageName = packageName
                it.applicationInfo = ApplicationInfo().also { app ->
                    app.packageName = packageName
                    app.nonLocalizedLabel = label
                }
            },
        )
        manager.setApplicationIcon(packageName, ColorDrawable(0xFF3E7BFA.toInt()))
    }

    private fun shot(name: String, style: DesignStyle = DesignStyle.QUIET, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalDesignStyle provides style,
            ) {
                HirzTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize().background(HirzTheme.colors.background)) { content() }
                }
            }
        }
        // App icons are decoded off the main thread.
        compose.waitForIdle()
        Thread.sleep(300)
        compose.onRoot().captureRoboImage("build/screenshots/$variant-$name.png")
    }

    @Test fun gate() = shot("00-gate") { HirzRoot() }

    @Test fun onboarding() {
        store.reset()
        shot("01-onboarding") { OnboardingScreen() }
    }

    @Test fun root() {
        fill()
        Session.unlock()
        shot("02-root") { HirzRoot() }
    }

    @Test fun homeEmpty() = shot("03-home-empty") { HomeScreen() }

    @Test fun apps() {
        fill()
        shot("04-apps") { AppsScreen(preloaded = apps) }
    }

    @Test fun addApps() {
        fill()
        shot("05-add-apps") { AddAppsScreen(preloaded = apps, onBack = {}) }
    }

    @Test fun appDetail() {
        fill()
        shot("06-app-detail") { AppDetailScreen(CHAT) }
    }

    @Test fun security() = shot("07-security") { SecurityScreen() }

    @Test fun wifi() {
        fill()
        shot("08-wifi") { WifiScreen() }
    }

    @Test fun places() {
        fill()
        shot("09-places") { PlacesScreen() }
    }

    @Test fun placesEmpty() = shot("09b-places-empty") { PlacesScreen() }

    @Test fun schedules() {
        fill()
        shot("10-schedules") { SchedulesScreen() }
    }

    @Test fun scheduleEdit() {
        fill()
        shot("11-schedule-edit") { ScheduleEditScreen("*", -1) }
    }

    @Test fun notifications() {
        fill()
        shot("12-notifications") { NotificationsScreen() }
    }

    @Test fun hidden() = shot("13-hidden") { HiddenAccessScreen() }

    @Test fun settings() = shot("14-settings") { SettingsScreen() }

    @Test fun activityLog() {
        fill()
        shot("15-activity") { ActivityScreen() }
    }

    @Test fun updatesFailed() = shot("16-updates-failed") {
        UpdatesScreen(initial = UpdateStatus(checked = false, failed = true))
    }

    @Test fun updatesAvailable() = shot("16b-updates-new") {
        UpdatesScreen(
            initial = UpdateStatus(
                checked = true,
                latestVersion = "9.0.0",
                downloadUrl = "https://example.com/hirz.apk",
                apkUrl = "https://example.com/hirz.apk",
                notes = "Fixes and improvements.",
                sha256 = "0f".repeat(32),
            ),
        )
    }

    @Test fun lock() = shot("17-lock") { LockContent(store, CHAT, onUnlocked = {}) }

    @Test fun about() = shot("18-about") { AboutScreen() }

    @Test fun protection() {
        fill()
        shot("19-protection") { ProtectionScreen() }
    }

    @Test fun looks() = shot("20-looks") { LooksScreen() }

    @Test fun photosEmpty() = shot("21-photos-empty") { PhotosScreen() }

    @Test fun lockNight() = themed("22-lock-night", LockTheme.NIGHT)

    @Test fun lockSand() = themed("23-lock-sand", LockTheme.SAND)

    @Test fun lockEmerald() = themed("24-lock-emerald", LockTheme.EMERALD)

    // The bold direction, under the same numbers so each sits beside its quiet twin.

    @Test fun boldGate() = shot("00-gate-bold", DesignStyle.BOLD) { HirzRoot() }

    @Test fun boldHome() {
        fill()
        shot("02-home-bold", DesignStyle.BOLD) { HomeScreen() }
    }

    @Test fun quietHome() {
        fill()
        shot("02-home") { HomeScreen() }
    }

    @Test fun boldSettings() = shot("14-settings-bold", DesignStyle.BOLD) { SettingsScreen() }

    @Test fun boldLock() = shot("17-lock-bold", DesignStyle.BOLD) { LockContent(store, CHAT, onUnlocked = {}) }

    @Test fun boldProtection() {
        fill()
        shot("19-protection-bold", DesignStyle.BOLD) { ProtectionScreen() }
    }

    @Test fun boldLockNight() = themed("22-lock-night-bold", LockTheme.NIGHT, DesignStyle.BOLD)

    @Test fun boldLockSand() = themed("23-lock-sand-bold", LockTheme.SAND, DesignStyle.BOLD)

    @Test fun boldLockEmerald() = themed("24-lock-emerald-bold", LockTheme.EMERALD, DesignStyle.BOLD)

    private fun themed(name: String, theme: LockTheme, style: DesignStyle = DesignStyle.QUIET) =
        shot(name, style) { LockSkin(theme, ownsWindow = false) { LockContent(store, CHAT, onUnlocked = {}) } }
}

@Config(sdk = [34], qualifiers = "ar-rEG-w412dp-h1300dp-xhdpi")
class ArabicDarkScreenshotTest : Screens("ar-dark", "ar", dark = true)

@Config(sdk = [34], qualifiers = "ar-rEG-w412dp-h915dp-xhdpi")
class ArabicLightScreenshotTest : Screens("ar-light", "ar", dark = false)

@Config(sdk = [34], qualifiers = "en-rUS-w412dp-h915dp-xhdpi")
class EnglishLightScreenshotTest : Screens("en-light", "en", dark = false)

/** A small phone with large system text: the clipping case. */
@Config(sdk = [34], qualifiers = "ar-rEG-w320dp-h640dp-xhdpi")
class SmallLargeTextScreenshotTest : Screens("ar-small", "ar", dark = true, fontScale = 1.5f)
