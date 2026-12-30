package com.deeper.hirz

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.Lifecycle
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.service.replaceThenCancel
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.LanguageMode
import com.deeper.hirz.ui.Session
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class ReviewFixesTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val chat = "com.example.chat"
    private var now = 1_000_000L
    private var boot = 7
    private val defaultLocale = Locale.getDefault()

    private fun store() = HirzStore.newInstance(context).also {
        it.clock = { now }
        it.bootCount = { boot }
    }

    @Before
    fun setUp() {
        HirzStore.get(context).reset()
        LockGuard.lockAll()
        LockPresence.left()
        Session.lock()
    }

    @After
    fun tearDown() {
        Session.lock()
        Session.clock = android.os.SystemClock::elapsedRealtime
        LockGuard.clock = android.os.SystemClock::elapsedRealtime
        Locale.setDefault(defaultLocale)
    }

    private fun lockOut(store: HirzStore) {
        store.setPin("1234")
        repeat(5) { store.verifyOrSetPin("0000") }
    }

    @Test
    fun aLockoutFollowsTimeSinceBootAndSurvivesARestartOfTheApp() {
        lockOut(store())
        now += 10_000
        assertEquals(20_000L, store().lockoutRemainingMs())
        now += 20_000
        assertEquals(0L, store().lockoutRemainingMs())
        assertTrue(store().verifyOrSetPin("1234"))
    }

    @Test
    fun rebootingThePhoneDoesNotEndALockout() {
        lockOut(store())
        now = 5_000
        boot = 8
        assertEquals(30_000L, store().lockoutRemainingMs())
        now += 30_000
        assertEquals(0L, store().lockoutRemainingMs())
    }

    @Test
    fun withoutABootCountAClockThatWentBackStillCountsAsAReboot() {
        boot = -1
        lockOut(store())
        now = 100
        assertEquals(30_000L, store().lockoutRemainingMs())
    }

    @Test
    fun theGracePeriodUsesTheMonotonicClock() {
        LockGuard.clock = { now }
        LockGuard.markUnlocked(chat, 60)
        now += 59_999
        assertTrue(LockGuard.isUnlocked(chat))
        now += 1
        assertFalse(LockGuard.isUnlocked(chat))
    }

    @Test
    fun queuedEntriesKeepTheirOrderAndDoNotUndoOtherChanges() {
        val store = store()
        repeat(20) {
            store.logAsync(ActivityEntry.Kind.AUTO_LOCK, "app$it")
            store.setLocked("app$it", true)
        }
        store.log(ActivityEntry.Kind.UNLOCKED, "last")
        val names = store().current.activity.map { it.packageName }
        assertEquals(listOf("last") + (19 downTo 0).map { "app$it" }, names)
        assertEquals(20, store().current.lockedApps.size)
    }

    @Test
    fun aFailedSaveIsNotShownAsSaved() {
        val store = store()
        store.setPin("1234")
        store.commit = { false }
        assertFalse(store.setLocked(chat, true))
        assertNull(store.createRecoveryCode())
        assertFalse(store.current.isLocked(chat))
        assertFalse(store().current.isLocked(chat))
    }

    @Test
    fun notificationExceptionsAreSavedAndForgottenWhenTheAppIsUnlocked() {
        val store = store()
        store.setLocked(chat, true)
        store.setNotificationException(chat, true)
        assertTrue(chat in store().current.notificationExceptions)
        store.setLocked(chat, false)
        store.setLocked(chat, true)
        assertFalse(chat in store().current.notificationExceptions)
    }

    @Test
    fun theOriginalIsCancelledOnlyOnceItsReplacementIsUp() {
        var cancelled = 0
        assertFalse(replaceThenCancel({ false }) { cancelled++ })
        assertFalse(replaceThenCancel({ error("cannot post") }) { cancelled++ })
        assertEquals(0, cancelled)
        assertTrue(replaceThenCancel({ true }) { cancelled++ })
        assertEquals(1, cancelled)
    }

    @Test
    fun aNoticeThatCannotBeShownIsReported() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(HirzNotifier.showHiddenNotice(context, "Chat", chat))
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(HirzNotifier.showHiddenNotice(context, "Chat", chat))
        shadowOf(manager).setNotificationsEnabled(true)
        manager.deleteNotificationChannel("hirz_hidden")
        manager.createNotificationChannel(NotificationChannel("hirz_hidden", "x", NotificationManager.IMPORTANCE_NONE))
        assertFalse(HirzNotifier.showHiddenNotice(context, "Chat", chat))
    }

    @Test
    fun leavingTheLockScreenAndReopeningAtOnceLocksAgain() {
        HirzStore.get(context).setLocked(chat, true)
        val controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        val service = controller.get()
        fun open() {
            val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            event.packageName = chat
            service.onAccessibilityEvent(event)
        }
        val started = shadowOf(context)
        open()
        assertNotNull(started.nextStartedActivity)
        LockPresence.shown(chat)
        open()
        assertNull(started.nextStartedActivity)
        LockPresence.left()
        open()
        assertNotNull(started.nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun aTripToSettingsDoesNotAskAgain() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Session.unlock()
            Session.beginSystemTrip()
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertTrue(Session.unlocked)
            // Leaving without such a trip does.
            scenario.moveToState(Lifecycle.State.CREATED)
            assertFalse(Session.unlocked)
        }
    }

    @Test
    fun aTripEndsInALockWhenItIsAbandonedOrTooLong() {
        Session.clock = { now }
        Session.unlock()
        Session.beginSystemTrip()
        Session.onHomeScreen()
        assertFalse(Session.unlocked)

        Session.unlock()
        Session.beginSystemTrip()
        now += Session.MAX_TRIP_MS + 1
        Session.onAppResumed()
        assertFalse(Session.unlocked)

        Session.unlock()
        Session.beginSystemTrip()
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(Session.unlocked)
    }

    @Test
    fun followingThePhoneRestoresItsLocale() {
        AppPrefs.setLanguage(context, LanguageMode.ARABIC)
        AppPrefs.localized(context)
        assertEquals("ar", Locale.getDefault().language)
        AppPrefs.setLanguage(context, LanguageMode.SYSTEM)
        AppPrefs.localized(context)
        assertEquals("en", Locale.getDefault().language)
        AppPrefs.setLanguage(context, LanguageMode.ARABIC)
    }
}
