package com.deeper.hirz

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The lock screen must not be escapable. Leaving it goes to the home screen and
 * never leaves the protected app unlocked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LockActivityTest {

    private val packageName = "com.example.chat"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        HirzStore.get(context).reset()
        HirzStore.get(context).setLocked(packageName, true)
        LockGuard.lockAll()
    }

    @Test
    fun backClosesTheLockWithoutUnlockingTheApp() {
        val intent = Intent(
            ApplicationProvider.getApplicationContext(),
            LockActivity::class.java,
        ).putExtra(LockActivity.EXTRA_PACKAGE, packageName)

        ActivityScenario.launch<LockActivity>(intent).use { scenario ->
            assertFalse(LockGuard.isUnlocked(packageName))
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            scenario.onActivity { activity ->
                assertTrue(activity.isFinishing)
            }
        }
        assertFalse("Back must not unlock the app", LockGuard.isUnlocked(packageName))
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
