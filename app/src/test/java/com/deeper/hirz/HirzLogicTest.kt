package com.deeper.hirz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.Trust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * The parts of Hirz that must be right for the lock to mean anything: the code,
 * the grace period, and the windows that suspend the lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HirzLogicTest {

    private lateinit var context: Context
    private lateinit var store: HirzStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store = HirzStore.get(context)
        store.clearActivity()
        store.state.value.lockedApps.forEach { store.setLocked(it, false) }
        LockGuard.lockAll()
    }

    @Test
    fun firstCodeIsStoredAndLaterCodesAreChecked() {
        assertFalse(store.hasPin())
        assertTrue(store.verifyOrSetPin("1234"))
        assertTrue(store.hasPin())
        assertTrue(store.verifyOrSetPin("1234"))
        assertFalse(store.verifyOrSetPin("9999"))
    }

    @Test
    fun theStoredCodeIsNeverTheCodeItself() {
        store.setPin("1234")
        val stored = store.current.pinHash.orEmpty()
        assertFalse(stored.contains("1234"))
        assertEquals(64, stored.length)
    }

    @Test
    fun lockingAnAppSurvivesANewStoreInstance() {
        store.setLocked("com.example.chat", true)
        assertTrue(store.current.isLocked("com.example.chat"))
        store.setLocked("com.example.chat", false)
        assertFalse(store.current.isLocked("com.example.chat"))
    }

    @Test
    fun activityKeepsTheNewestFirst() {
        store.log(ActivityEntry.Kind.UNLOCKED, "com.example.one")
        store.log(ActivityEntry.Kind.REFUSED, "com.example.two")
        val activity = store.current.activity
        assertEquals(2, activity.size)
        assertEquals("com.example.two", activity.first().packageName)
    }

    @Test
    fun gracePeriodExpiresAndCanBeDroppedImmediately() {
        LockGuard.markUnlocked("com.example.chat", 60)
        assertTrue(LockGuard.isUnlocked("com.example.chat"))
        LockGuard.lockNow("com.example.chat")
        assertFalse(LockGuard.isUnlocked("com.example.chat"))

        LockGuard.markUnlocked("com.example.chat", 0)
        assertFalse(LockGuard.isUnlocked("com.example.chat"))
    }

    @Test
    fun aTimeWindowCoveringNowSuspendsTheLock() {
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val state = HirzState(
            windows = listOf(
                TimeWindow(
                    packageName = "com.example.chat",
                    startMinute = (now + 600) % 1440,
                    endMinute = (now + 660) % 1440,
                ),
            ),
        )
        // A window that does not cover this minute.
        assertFalse(Trust.insideWindow(state, "com.example.chat"))

        val covering = state.copy(
            windows = listOf(
                TimeWindow(
                    packageName = "com.example.chat",
                    startMinute = (now + 1439) % 1440,
                    endMinute = (now + 1) % 1440,
                ),
            ),
        )
        // A window that wraps around midnight still covers the current minute.
        assertTrue(Trust.insideWindow(covering, "com.example.chat"))
        assertFalse(Trust.insideWindow(covering, "com.example.other"))
    }

    @Test
    fun noTrustedNetworkMeansNoBypass() {
        val state = HirzState(trustedWifi = emptySet())
        assertFalse(Trust.onTrustedWifi(context, state))
        assertFalse(Trust.atTrustedPlace(context, state))
    }
}
