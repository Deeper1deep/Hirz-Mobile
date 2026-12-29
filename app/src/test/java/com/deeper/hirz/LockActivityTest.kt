package com.deeper.hirz

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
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
 * The lock screen must not be escapable, and it must follow the app that
 * actually came to the front.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class LockActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val first = "com.example.chat"
    private val second = "com.example.bank"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        HirzStore.get(context).reset()
        HirzStore.get(context).setLocked(first, true)
        HirzStore.get(context).setLocked(second, true)
        LockGuard.lockAll()
    }

    private fun intentFor(packageName: String) = Intent(
        ApplicationProvider.getApplicationContext(),
        LockActivity::class.java,
    ).putExtra(LockActivity.EXTRA_PACKAGE, packageName)

    @Test
    fun backClosesTheLockWithoutUnlockingTheApp() {
        ActivityScenario.launch<LockActivity>(intentFor(first)).use { scenario ->
            assertFalse(LockGuard.isUnlocked(first))
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            scenario.onActivity { activity -> assertTrue(activity.isFinishing) }
        }
        assertFalse("Back must not unlock the app", LockGuard.isUnlocked(first))
    }

    @Test
    fun aNewLockRequestRetargetsTheScreen() {
        ActivityScenario.launch<LockActivity>(intentFor(first)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(first, activity.lockedPackage())
                activity.onNewIntent(intentFor(second))
            }
            scenario.onActivity { activity ->
                assertEquals(second, activity.lockedPackage())
                assertFalse(LockGuard.isUnlocked(second))
            }
        }
        assertFalse(LockGuard.isUnlocked(first))
        assertFalse(LockGuard.isUnlocked(second))
    }

    @Test
    fun aSecondLockedAppRenamesTheScreen() {
        // The decoy screen hides the name, so it is off for this check.
        HirzStore.get(ApplicationProvider.getApplicationContext()).setDeadMode(false)
        ActivityScenario.launch<LockActivity>(intentFor(first)).use { scenario ->
            compose.onNodeWithText(first).assertExists()
            scenario.onActivity { it.onNewIntent(intentFor(second)) }
            compose.onNodeWithText(second).assertExists()
            compose.onNodeWithText(first).assertDoesNotExist()
        }
    }

    @Test
    fun aLockRequestWithoutAPackageClosesImmediately() {
        val intent = Intent(
            ApplicationProvider.getApplicationContext(),
            LockActivity::class.java,
        )
        ActivityScenario.launch<LockActivity>(intent).use { scenario ->
            assertEquals(androidx.lifecycle.Lifecycle.State.DESTROYED, scenario.state)
        }
    }
}
