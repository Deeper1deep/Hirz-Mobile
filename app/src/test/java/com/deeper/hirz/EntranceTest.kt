package com.deeper.hirz

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.net.Uri
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowRecord
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.ui.AppPrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * Two ways in and out of trouble. First: there is always a way into Hirz, even with the icon
 * hidden and notifications off, so the dial code must not ask the dialer for a permission some
 * dialers do not hold. Second: a window Android will not name must never be left bare over a
 * locked app, and knowing which app it sits over must survive a restart of the service.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35], qualifiers = "w411dp-h891dp")
class EntranceTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val news = "com.example.news"
    private val home = "com.example.home"
    private val store get() = HirzStore.get(context)
    private val whole = WindowBox(0, 0, 411, 891)
    private var shown = emptyList<WindowRecord>()
    private var controller: ServiceController<HirzAccessibilityService>? = null

    @Before
    fun setUp() {
        HirzStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        store.reset()
        store.setPin("1234")
        store.setDeadMode(false)
        store.setLocked(bank, true)
        LockGuard.lockAll()
        LockPresence.watcher = null
        LockPresence.left()
        launchable(home, Intent.CATEGORY_HOME)
        launchable(bank, Intent.CATEGORY_LAUNCHER)
        launchable(news, Intent.CATEGORY_LAUNCHER)
    }

    @After
    fun tearDown() {
        controller?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
        store.reset()
        context.getSharedPreferences("hirz.ui", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun launchable(app: String, category: String) {
        val activity = ComponentName(app, "$app.Main")
        shadowOf(context.packageManager).addActivityIfNotPresent(activity)
        shadowOf(context.packageManager).addIntentFilterForActivity(
            activity,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(category)
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
    }

    private fun service(): HirzAccessibilityService {
        val built = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        controller = built
        built.get().windowSource = { shown }
        built.get().screenSource = { Point(411, 891) }
        starts()
        return built.get()
    }

    private fun HirzAccessibilityService.front(app: String) {
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = app
        onAccessibilityEvent(event)
    }

    private fun HirzAccessibilityService.windowsChanged(vararg windows: WindowRecord) {
        shown = windows.toList()
        onAccessibilityEvent(AccessibilityEvent(AccessibilityEvent.TYPE_WINDOWS_CHANGED))
    }

    private fun starts(): List<Intent> = generateSequence { shadowOf(context).nextStartedActivity }.toList()
    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun dial(code: String) = Intent(
        "android.provider.Telephony.SECRET_CODE",
        Uri.parse("android_secret_code://$code"),
    )

    // 1. The way in.

    @Test
    fun theDialerIsAskedForNoPermission() {
        val info = context.packageManager.getReceiverInfo(
            ComponentName(context, SecretCodeReceiver::class.java),
            0,
        )
        assertNull(
            "a permission the dialer may not hold would close the last way in",
            info.permission,
        )
    }

    @Test
    fun theCodeOpensHirzWithTheIconHiddenAndNotificationsOff() {
        store.setHideIcon(true)
        store.setHideNotificationContent(true)
        SecretCodeReceiver().onReceive(context, dial("4479"))
        assertEquals(
            MainActivity::class.java.name,
            starts().firstOrNull()?.component?.className,
        )
    }

    @Test
    fun anyOtherCodeOpensNothing() {
        SecretCodeReceiver().onReceive(context, dial("1234"))
        assertTrue(starts().isEmpty())
    }

    // 2. A window Android will not name.

    @Test
    fun anUnnamedWindowThatIsNeverNamedIsLockedOverRatherThanLeftBare() {
        val service = service()
        service.front(news) // not a locked app: the old code gave up and left it bare
        starts()
        repeat(3) {
            service.windowsChanged(
                WindowRecord(9, WindowKind.APPLICATION, null, whole, layer = 9, active = true),
            )
            pass(50)
        }
        assertEquals(news, starts().lastOrNull()?.getStringExtra(LockActivity.EXTRA_PACKAGE))
        assertTrue(
            "he is not sent home: the lock goes up over the window",
            shadowOf(service).globalActionsPerformed.isEmpty(),
        )
    }

    @Test
    fun aRestartStillKnowsWhichAppTheWindowSitsOver() {
        // What the service wrote before it was restarted.
        AppPrefs.setLastApp(context, bank)
        val service = service()
        service.windowsChanged(
            WindowRecord(9, WindowKind.APPLICATION, null, whole, layer = 9, active = true),
        )
        assertEquals(bank, starts().lastOrNull()?.getStringExtra(LockActivity.EXTRA_PACKAGE))
    }
}
