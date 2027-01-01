package com.deeper.hirz

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.system.Wallpaper
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.LockAdjust
import com.deeper.hirz.ui.theme.LockTheme
import java.io.File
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
import org.robolectric.annotation.GraphicsMode

/** The lock screen's themes and the photo behind them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34, 35])
class LooksTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val store get() = HirzStore.get(context)

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        store.reset()
        store.setPin("1234")
        store.setDeadMode(false)
        store.setLocked(bank, true)
        LockGuard.lockAll()
        LockPresence.watcher = null
        LockPresence.left()
    }

    @After
    fun tearDown() {
        Wallpaper.remove(context)
        AppPrefs.setLockTheme(context, LockTheme.HIRZ)
        AppPrefs.setLockAdjust(context, LockAdjust())
        store.reset()
    }

    private fun lockScreen() = ActivityScenario.launch<LockActivity>(
        Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
    )

    private fun picture(width: Int, height: Int): Uri {
        val file = File(context.cacheDir, "pick.png")
        file.outputStream().use {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        return Uri.fromFile(file)
    }

    private fun shows(tag: String) =
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun hirzIsTheThemeUntilAnotherIsPicked() {
        context.getSharedPreferences("hirz.ui", Context.MODE_PRIVATE).edit().remove("lockTheme").commit()
        assertEquals(LockTheme.HIRZ, AppPrefs.lockTheme(context))
    }

    @Test
    fun everyThemeHasAWorkingPad() {
        LockTheme.entries.forEach { theme ->
            LockGuard.lockAll()
            AppPrefs.setLockTheme(context, theme)
            lockScreen().use { scenario ->
                "1234".forEach { compose.onNodeWithTag("key-$it").performClick() }
                compose.onNodeWithTag("code-done").performClick()
                compose.waitForIdle()
                scenario.onActivity { assertTrue(theme.name, it.isFinishing) }
            }
        }
    }

    @Test
    fun thePhotoStartsSharpAndTheOwnersSettingsAreKept() {
        context.getSharedPreferences("hirz.ui", Context.MODE_PRIVATE).edit()
            .remove("lockBlur").remove("lockShade").remove("lockBar").remove("lockKeys").commit()
        assertEquals(0, AppPrefs.lockAdjust(context).blur)
        val chosen = LockAdjust(blur = 30, shade = 70, bar = 0, keys = 15)
        AppPrefs.setLockAdjust(context, chosen)
        assertEquals(chosen, AppPrefs.lockAdjust(context))
    }

    @Test
    fun aClearBarAndClearKeysOverAPhotoStillWork() {
        assertTrue(Wallpaper.save(context, picture(300, 600)))
        AppPrefs.setLockAdjust(context, LockAdjust(blur = 100, shade = 0, bar = 0, keys = 0))
        LockTheme.entries.forEach { theme ->
            LockGuard.lockAll()
            AppPrefs.setLockTheme(context, theme)
            lockScreen().use { scenario ->
                compose.waitUntil(5_000) { shows("wallpaper") }
                "1234".forEach { compose.onNodeWithTag("key-$it").performScrollTo().performClick() }
                compose.onNodeWithTag("code-done").performScrollTo().performClick()
                compose.waitForIdle()
                scenario.onActivity { assertTrue(theme.name, it.isFinishing) }
            }
        }
    }

    @Test
    fun theTypedCodeSitsInTheMiddleOfTheBar() {
        lockScreen().use {
            compose.waitForIdle()
            val field = compose.onNodeWithTag("code-field").fetchSemanticsNode().boundsInRoot
            val screen = compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().first().boundsInRoot
            assertEquals(screen.center.x, field.center.x, 2f)
        }
    }

    @Test
    fun aLargePhotoIsKeptSmallAndRemovedOnRequest() {
        assertTrue(Wallpaper.save(context, picture(4000, 3000)))
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(Wallpaper.file(context).path, bounds)
        assertEquals(Wallpaper.MAX_SIDE, maxOf(bounds.outWidth, bounds.outHeight))
        // Something that is no picture leaves what was there.
        val junk = File(context.cacheDir, "junk").apply { writeText("not a picture") }
        assertFalse(Wallpaper.save(context, Uri.fromFile(junk)))
        assertTrue(Wallpaper.exists(context))
        Wallpaper.remove(context)
        assertFalse(Wallpaper.exists(context))
    }

    @Test
    fun thePhotoShowsOnTheLockScreenButNeverInDeadModeOrOnTheBlackScreen() {
        assertTrue(Wallpaper.save(context, picture(300, 600)))
        lockScreen().use { compose.waitUntil(5_000) { shows("wallpaper") } }

        store.setDeadMode(true)
        LockGuard.lockAll()
        lockScreen().use {
            compose.waitForIdle()
            assertFalse(shows("wallpaper"))
        }

        store.setDeadMode(false)
        store.setBlackScreen(true)
        LockGuard.lockAll()
        lockScreen().use {
            compose.waitUntil(5_000) { shows("wallpaper") }
            repeat(store.current.blackScreenAfter) {
                // The panel over a photo can push the bottom row below the test's small screen.
                "0000".forEach { compose.onNodeWithTag("key-$it").performScrollTo().performClick() }
                compose.onNodeWithTag("code-done").performClick()
                compose.waitForIdle()
            }
            assertFalse(shows("key-1"))
            assertFalse(shows("wallpaper"))
        }
    }
}
