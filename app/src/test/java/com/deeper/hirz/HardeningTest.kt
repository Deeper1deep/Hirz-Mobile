package com.deeper.hirz

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.os.Looper
import android.view.View
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockCover
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.lock.TrustedAccessPoint
import com.deeper.hirz.lock.WifiIdentity
import com.deeper.hirz.lock.WindowBox
import com.deeper.hirz.lock.WindowKind
import com.deeper.hirz.lock.WindowRecord
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.ui.theme.HirzTheme
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

/**
 * The hardening pass. Everything here is read through what the app already offered before
 * it, so that each test could be run against the old code and seen to fail there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35], qualifiers = "w411dp-h891dp")
class HardeningTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private val news = "com.example.news"
    private val home = "com.example.home"
    private val store get() = HirzStore.get(context)
    private val whole = WindowBox(0, 0, 411, 891)
    private var shown = emptyList<WindowRecord>()
    private val realWifi = Trust.readWifi
    private var controller: ServiceController<HirzAccessibilityService>? = null

    @Before
    fun setUp() {
        // The store is one per process and would otherwise keep the last test's files.
        HirzStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        // Other tests check codes in place, and the setting is one per process.
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Default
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
        LockActivity.faultForTest = null
        Trust.readWifi = realWifi
        context.getSharedPreferences("hirz.crash", Context.MODE_PRIVATE).edit().clear().commit()
        store.reset()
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
        started()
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
    private fun started() = starts().isNotEmpty()

    private fun pass(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(millis, TimeUnit.MILLISECONDS)

    private fun raw(file: String) = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    private fun damage(file: String, key: String, change: (String) -> String) {
        val before = raw(file).getString(key, null) ?: "{}"
        raw(file).edit().putString(key, change(before)).commit()
    }

    // Added with the fixes.

    @Test
    @Config(sdk = [29])
    fun onAndroidTenOnlyTheFingerprintSensorIsAsked() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val sensor = activity.getSystemService(android.hardware.fingerprint.FingerprintManager::class.java)
                shadowOf(sensor).setIsHardwareDetected(true)
                // No finger enrolled: a face the system prompt would take must not count.
                assertFalse(com.deeper.hirz.system.Fingerprint.available(activity))
                var opened = false
                com.deeper.hirz.system.Fingerprint.platformPrompt(activity, android.os.CancellationSignal()) { opened = true }
                // The sensor's own answer is what counts, not the system prompt's.
                runCatching { shadowOf(sensor).authenticationSucceeds() }
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(opened)
            }
        }
    }

    @Test
    fun theLockDialogFollowsAWindowThatMoves() {
        val settings = "com.android.permissioncontroller"
        com.deeper.hirz.ui.AppPrefs.setOnboardingStep(context, com.deeper.hirz.ui.AppPrefs.DONE)
        val service = service()
        val behind = WindowRecord(1, WindowKind.APPLICATION, news, whole, layer = 1)
        service.windowsChanged(behind, WindowRecord(2, WindowKind.APPLICATION, settings, WindowBox(20, 100, 391, 780), layer = 2))
        assertEquals(1, starts().size)
        LockPresence.shown(settings)
        service.windowsChanged(behind, WindowRecord(2, WindowKind.APPLICATION, settings, WindowBox(20, 300, 391, 880), layer = 2))
        assertEquals(1, starts().size)
    }

    @Test
    fun protectionThatIsNotRunningIsReportedAfterARestart() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        pass(10_000)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNotNull(shadowOf(manager).getNotification(1102))
    }

    // 1. A damaged or missing state never opens the app.

    @Test
    fun aTruncatedStateIsRecoveredFromTheLastGoodCopy() {
        damage("hirz.state", "state") { it.take(it.length / 2) }
        val again = HirzStore.newInstance(context)
        assertTrue(bank in again.current.lockedApps)
        assertEquals(PinResult.ACCEPTED, again.checkPin("1234"))
    }

    @Test
    fun aStrippedOlderStateDoesNotReplaceTheNewerCopy() {
        damage("hirz.state", "state") { """{"locked":[],"pinHash":""}""" }
        assertTrue(bank in HirzStore.newInstance(context).current.lockedApps)
    }

    @Test
    fun aVanishedStateFileIsRecovered() {
        raw("hirz.state").edit().clear().commit()
        assertTrue(bank in HirzStore.newInstance(context).current.lockedApps)
    }

    @Test
    fun withNoGoodCopyEverythingStaysLocked() {
        damage("hirz.state", "state") { "{" }
        damage("hirz.guard", "backup") { "{" }
        val again = HirzStore.newInstance(context)
        assertTrue(again.current.isLocked(bank))
        assertTrue(again.current.isLocked("com.example.never.chosen"))
        assertNotEquals(PinResult.ACCEPTED, again.checkPin("9999"))
        // His own code is kept apart from the damaged copies, so he is not shut out.
        assertEquals(PinResult.ACCEPTED, again.checkPin("1234"))
    }

    @Test
    fun aCodePadNeverSetsACodeByBeingTypedInto() {
        store.reset()
        val fresh = HirzStore.newInstance(context)
        assertEquals(PinResult.REJECTED, fresh.checkPin("4321"))
        assertNull(fresh.current.pinHash)
    }

    // 2. Crashes do not turn protection off.

    @Test
    fun threeCrashesLeaveTheLockOn() {
        repeat(3) { CrashGuard.countCrash(context) }
        service().front(bank)
        assertTrue(started())
    }

    @Test
    fun aLockScreenThatFailsDoesNotOpenTheApp() {
        LockActivity.faultForTest = { throw IllegalStateException("broken") }
        ActivityScenario.launch<LockActivity>(
            Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
        ).close()
        assertFalse(LockGuard.isUnlocked(bank))
    }

    // 4. Location and Wi-Fi are read away from the main thread.

    @Test
    fun theServiceNeverReadsTheNetworkOnTheMainThread() {
        store.verifyAccessPoint(WifiIdentity.of("Home", "aa:bb:cc:00:00:01", 2)!!)
        store.setWifiApps("Home", setOf(bank))
        var onMain = 0
        var reads = 0
        Trust.readWifi = {
            reads++
            if (Looper.getMainLooper().isCurrentThread) onMain++
            null
        }
        val service = service()
        service.front(bank)
        service.windowsChanged(WindowRecord(1, WindowKind.APPLICATION, bank, whole, layer = 1, active = true))
        repeat(20) {
            Thread.sleep(25)
            pass(50)
        }
        assertEquals(0, onMain)
        assertTrue(reads > 0)
        // Nothing trusted was found, so the lock still comes.
        assertTrue(started())
    }

    // 5 and 6. One lock screen per burst, and a touch while it is coming does nothing.

    @Test
    fun aBurstOfEventsStartsOneLockScreen() {
        val service = service()
        repeat(4) { service.front(bank) }
        assertEquals(1, starts().size)
    }

    @Test
    fun aTouchOnTheCoverWaitsForTheLockThatIsComing() {
        val service = service()
        service.front(bank)
        val field = LockCover::class.java.getDeclaredField("view").apply { isAccessible = true }
        (field.get(service.cover) as View).performClick()
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
        assertTrue(service.cover.isUp)
    }

    // 7. A full-screen window with no name, over a locked app.

    @Test
    fun anUnnamedFullScreenWindowOfALockedAppIsLocked() {
        val service = service()
        service.front(bank)
        started()
        LockPresence.left()
        service.cover.remove()
        service.windowsChanged(WindowRecord(9, WindowKind.APPLICATION, null, whole, layer = 9, active = true))
        assertEquals(bank, starts().singleOrNull()?.getStringExtra(LockActivity.EXTRA_PACKAGE))
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
    }

    // 8. A cover that cannot be confirmed anywhere gives way to the lock screen.

    @Test
    fun aCoverThatNeverHoldsRaisesTheFullScreenLock() {
        val service = service()
        service.windowCovers.placed = { _, _ -> false }
        service.windowsChanged(
            WindowRecord(1, WindowKind.APPLICATION, news, whole, layer = 1),
            WindowRecord(2, WindowKind.APPLICATION, bank, WindowBox(20, 100, 391, 780), layer = 2),
        )
        pass(600)
        pass(600)
        assertEquals(
            LockActivity::class.java.name,
            starts().singleOrNull()?.component?.className,
        )
    }

    // 9. No stand-in notification.

    @Test
    fun thereIsNoChannelForStandInNotices() {
        HirzNotifier.ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertNull(manager.getNotificationChannel("hirz_hidden"))
    }

    // 10. Not every broadcast may bring Hirz forward, and the dialer is asked for nothing.
    //
    // This test used to require BROADCAST_SMS of the sender. That permission is not held by
    // every dialer, and with the icon hidden the dial code is the only way in, so the check
    // was a lockout waiting to happen. What is kept is the code itself: any other broadcast
    // still opens nothing.

    @Test
    fun theDialCodeReceiverAsksNothingOfItsSenderAndOpensOnlyForTheCode() {
        val info = context.packageManager.getReceiverInfo(ComponentName(context, SecretCodeReceiver::class.java), 0)
        assertNull("a permission the dialer may not hold would close the last way in", info.permission)
        SecretCodeReceiver().onReceive(context, Intent("com.example.anything"))
        assertFalse(started())
        SecretCodeReceiver().onReceive(
            context,
            Intent(
                "android.provider.Telephony.SECRET_CODE",
                android.net.Uri.parse("android_secret_code://1234"),
            ),
        )
        assertFalse(started())
        SecretCodeReceiver().onReceive(
            context,
            Intent(
                "android.provider.Telephony.SECRET_CODE",
                android.net.Uri.parse("android_secret_code://4479"),
            ),
        )
        assertEquals(MainActivity::class.java.name, starts().singleOrNull()?.component?.className)
    }

    // 12. The code is checked off the main thread, the lockout is held in memory, reports stay private.

    @Test
    fun theCodeIsCheckedOffTheMainThread() {
        var onMain: Boolean? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    HirzTheme {
                        VerifyPin(
                            store = store,
                            header = {},
                            title = "t",
                            onVerified = {},
                            biometric = false,
                            check = {
                                onMain = Looper.getMainLooper().isCurrentThread
                                PinResult.ACCEPTED
                            },
                        )
                    }
                }
            }
            "1234".forEach { compose.onNodeWithTag("key-$it").performClick() }
            compose.onNodeWithTag("code-done").performClick()
            compose.waitUntil(5_000) { onMain != null }
        }
        assertEquals(false, onMain)
    }

    @Test
    fun theLockoutIsNotReadFromPreferencesEachTime() {
        repeat(5) { store.checkPin("0000") }
        assertTrue(store.lockoutRemainingMs() > 0)
        raw("hirz.state").edit().remove("lockoutDuration").commit()
        assertTrue(store.lockoutRemainingMs() > 0)
    }

    @Test
    fun aCrashReportStaysInTheAppsOwnStorage() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        CrashGuard.forgetReported()
        CrashGuard.handled(context, "test", IllegalStateException("private"))
        assertTrue(File(context.filesDir, "crash").listFiles().orEmpty().isNotEmpty())
    }
}
