package com.deeper.hirz

import com.deeper.hirz.ui.westernDigits
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.data.TrustedPlace
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.Trust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

/**
 * The parts of Hirz that must be right for the lock to mean anything: the code,
 * the grace period, the rate limit, and the windows that suspend the lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class HirzLogicTest {

    private lateinit var context: Context
    private lateinit var store: HirzStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store = HirzStore.get(context)
        store.reset()
        LockGuard.lockAll()
    }

    @Test
    fun aChosenCodeIsStoredAndLaterCodesAreChecked() {
        assertFalse(store.hasPin())
        assertFalse(store.verifyPin("1234"))
        assertFalse(store.hasPin())
        assertTrue(store.setPin("1234"))
        assertTrue(store.verifyPin("1234"))
        assertFalse(store.verifyPin("9999"))
    }

    @Test
    fun theStoredCodeIsSaltedAndHashed() {
        store.setPin("1234")
        val stored = store.current.pinHash.orEmpty()
        assertTrue(stored.startsWith("pbkdf2$"))
        assertFalse(stored.contains("1234"))
        // A second PIN with the same digits must hash differently: the salt is new.
        val first = stored
        store.setPin("1234")
        assertFalse(first == store.current.pinHash)
    }

    @Test
    fun repeatedWrongCodesLockTheKeypadOut() {
        store.setPin("1234")
        repeat(5) { store.verifyPin("0000") }
        assertTrue(store.lockoutRemainingMs() > 0)
        // Even the right code is refused while the lockout runs.
        assertFalse(store.verifyPin("1234"))
        store.clearFailures()
        assertEquals(0L, store.lockoutRemainingMs())
        assertTrue(store.verifyPin("1234"))
    }

    @Test
    fun lockingAnAppSurvivesANewStoreInstance() {
        // Two independent instances over the same preferences: this is the
        // restart case, where the first object is gone and only storage remains.
        val first = HirzStore.newInstance(context)
        first.setLocked("com.example.chat", true)
        first.setPin("1234")
        val reopened = HirzStore.newInstance(context)
        assertTrue(reopened.current.isLocked("com.example.chat"))
        assertNotNull(reopened.current.pinHash)
        assertTrue(reopened.verifyPin("1234"))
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
        assertTrue(Trust.insideWindow(covering, "com.example.chat"))
        assertFalse(Trust.insideWindow(covering, "com.example.other"))
    }

    @Test
    fun everyWindowForAnAppIsChecked() {
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val state = HirzState(
            windows = listOf(
                TimeWindow("com.example.chat", (now + 300) % 1440, (now + 360) % 1440),
                TimeWindow("com.example.chat", (now + 1439) % 1440, (now + 1) % 1440),
            ),
        )
        // The second window covers now even though the first does not.
        assertTrue(Trust.insideWindow(state, "com.example.chat"))
    }

    @Test
    fun theSameWindowIsNotStoredTwice() {
        val window = TimeWindow("com.example.chat", 1380, 360)
        store.addWindow(window)
        store.addWindow(window)
        assertEquals(1, store.current.windows.count { it.packageName == "com.example.chat" })
        store.clearWindows()
        assertTrue(store.current.windows.isEmpty())
    }

    @Test
    fun anOvernightWindowBelongsToTheDayItStarts() {
        // Thursday only, 22:00 to 01:00. Monday is day 0, so Thursday is 3.
        val window = TimeWindow("com.example.chat", 22 * 60, 60, days = 1 shl 3)
        assertTrue(window.covers(22 * 60 + 30, 3))
        assertTrue(window.covers(30, 4)) // 00:30 Friday
        assertFalse(window.covers(30, 3)) // 00:30 Thursday
        assertFalse(window.covers(22 * 60 + 30, 4))
        assertFalse(window.covers(2 * 60, 4))
    }

    @Test
    fun anOvernightSundayWindowRunsIntoMonday() {
        val window = TimeWindow("com.example.chat", 23 * 60, 60, days = 1 shl 6)
        assertTrue(window.covers(30, 0))
        assertFalse(window.covers(30, 6))
    }

    @Test
    fun scheduleDaysAreShownAsNames() {
        val window = TimeWindow("com.example.chat", 0, 60, days = 0b0001001)
        assertEquals("Mon, Thu", window.dayLabels(Locale.ENGLISH))
    }

    @Test
    fun removingAPlaceLeavesTheOtherOneWithTheSameName() {
        val first = TrustedPlace("Home", 30.0, 31.0)
        val second = TrustedPlace("Home", 29.0, 30.0)
        // A fresh instance for both sides: the shared one may hold another test's storage.
        val writer = HirzStore.newInstance(context)
        writer.addPlace(first)
        writer.addPlace(second)
        writer.removePlaceAt(0)
        assertEquals(listOf(second), writer.current.places)
        assertEquals(listOf(second), HirzStore.newInstance(context).current.places)
    }

    @Test
    fun noTrustedNetworkMeansNoBypass() {
        val state = HirzState(trustedWifi = emptyList())
        assertFalse(Trust.onTrustedWifi(context, state, "com.example.bank"))
        assertFalse(Trust.atTrustedPlace(context, state, "com.example.bank"))
    }
}

class DigitsTest {
    @Test
    fun arabicAndPersianDigitsBecomeWestern() {
        org.junit.Assert.assertEquals(
            "10:05 م - 26",
            "\u0661\u0660:\u0660\u0665 م - \u06F2\u06F6".westernDigits(),
        )
    }
}
