package com.deeper.hirz

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.lock.LockActivity
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.components.cleanCode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class CodeAndCrashTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val bank = "com.example.bank"
    private lateinit var store: HirzStore
    private var now = 1_000_000L

    @Before
    fun setUp() {
        com.deeper.hirz.ui.auth.codeDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        // The provider remembers the first test's folders for the life of the process.
        androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            .apply { isAccessible = true }
            .let { (it.get(null) as MutableMap<*, *>).clear() }
        store = HirzStore.get(context)
        store.reset()
        store.setDeadMode(false)
        store.setLocked(bank, true)
        CrashGuard.clock = { now }
        context.getSharedPreferences("hirz.crash", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        CrashGuard.forgetReported()
        LockGuard.lockAll()
        LockPresence.left()
    }

    @After
    fun tearDown() {
        LockActivity.faultForTest = null
        context.getSharedPreferences("hirz.crash", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        store.reset()
    }

    private fun lockScreen() = ActivityScenario.launch<LockActivity>(
        Intent(context, LockActivity::class.java).putExtra(LockActivity.EXTRA_PACKAGE, bank),
    )

    private fun asksFor(app: String): Boolean {
        val controller = Robolectric.buildService(HirzAccessibilityService::class.java).create()
        val service = controller.get()
        while (shadowOf(context).nextStartedActivity != null) Unit
        LockPresence.left()
        val event = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        event.packageName = app
        service.onAccessibilityEvent(event)
        val asked = shadowOf(context).nextStartedActivity != null
        controller.destroy()
        return asked
    }

    private fun notifications() = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    @Test
    fun aCodeMayHoldLettersAndHasNoShortLength() {
        assertFalse(store.setPin("ab1"))
        assertTrue(store.setPin("Ab12cdEF9"))
        assertEquals(PinResult.ACCEPTED, store.checkPin("Ab12cdEF9"))
        assertEquals(PinResult.REJECTED, store.checkPin("ab12cdef9"))
        assertEquals("12ab", cleanCode("\u0661\u0662 a-b\u0628"))
    }

    @Test
    fun aDuressCodeNearALetterCodeIsRefused() {
        store.setPin("Falcon42")
        assertFalse(store.setDuressCode("Falc", "Falcon42"))
        assertFalse(store.setDuressCode("falcon42", "Falcon42"))
        assertFalse(store.setDuressCode("Falcon4", "Falcon42"))
        assertFalse(store.setDuressCode("Falcon422", "Falcon42"))
        assertFalse(store.setDuressCode("Falocn42", "Falcon42"))
        assertFalse(store.setDuressCode("Falcox42", "Falcon42"))
        assertTrue(store.setDuressCode("sparrow7", "Falcon42"))
    }

    @Test
    fun theFourDigitCodeAlreadyOnThePhoneStillWorks() {
        // Stored exactly as the shipped build wrote it.
        val salt = ByteArray(16) { it.toByte() }
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(javax.crypto.spec.PBEKeySpec("4479".toCharArray(), salt, 120_000, 256)).encoded
        val hash = "pbkdf2$120000$" + Base64.encodeToString(salt, Base64.NO_WRAP) + "$" +
            key.joinToString("") { "%02x".format(it) }
        context.getSharedPreferences("hirz.state", Context.MODE_PRIVATE).edit()
            .putString("state", "{\"pinHash\":\"" + hash.replace("/", "\\/") + "\",\"duressPrefix\":\"old\"}")
            .commit()
        val upgraded = HirzStore.newInstance(context)
        assertEquals(PinResult.ACCEPTED, upgraded.checkPin("4479"))
    }

    @Test
    fun lettersTypedIntoTheLineUnlockWithTheKeyboardsDone() {
        store.setPin("Falcon42")
        lockScreen().use { scenario ->
            compose.onNodeWithTag("code-field").performTextInput("Falcon42")
            compose.onNodeWithTag("code-field").performImeAction()
            compose.waitForIdle()
            scenario.onActivity { assertTrue(it.isFinishing) }
        }
    }

    @Test
    fun aTooShortEntryCostsNoAttempt() {
        store.setPin("1234")
        lockScreen().use { scenario ->
            compose.onNodeWithTag("key-1").performClick()
            compose.onNodeWithTag("code-done").performClick()
            compose.onNodeWithText(AppPrefs.localized(context).getString(R.string.lock_wrong_pin)).assertIsDisplayed()
            scenario.onActivity { assertFalse(it.isFinishing) }
        }
        assertEquals(0, store.failedAttempts())
    }

    @Test
    fun threeCrashesInAMinuteTellTheOwnerAndLeaveTheLockOn() {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        CrashGuard.countCrash(context)
        now += 30_000
        CrashGuard.countCrash(context)
        now += 31_000
        CrashGuard.countCrash(context) // the first is more than a minute old
        assertNull(notifications().getNotification(1101))
        CrashGuard.countCrash(context)
        assertNotNull(notifications().getNotification(1101))
        assertTrue(CrashGuard.hasTrouble(context))
        assertTrue(asksFor(bank))
        CrashGuard.dismiss(context)
        assertFalse(CrashGuard.hasTrouble(context))
    }

    @Test
    fun aLockScreenThatFailsGoesHomeAndSaysSo() {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        LockActivity.faultForTest = { throw IllegalStateException("broken") }
        lockScreen().use { assertEquals(androidx.lifecycle.Lifecycle.State.DESTROYED, it.state) }
        assertFalse(LockGuard.isUnlocked(bank))
        assertTrue(CrashGuard.hasTrouble(context))
        assertNotNull(notifications().getNotification(1100))
        assertNotNull(CrashGuard.shareLatest(context))
    }

    @Test
    fun anUncaughtFailureIsReportedAndHandedOn() {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        var passedOn: Throwable? = null
        val original = Thread.getDefaultUncaughtExceptionHandler()
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, error -> passedOn = error }
            CrashGuard.install(context)
            val boom = RuntimeException("boom")
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), boom)
            assertEquals(boom, passedOn)
            assertNotNull(notifications().getNotification(1100))
            assertNull(notifications().getNotification(1101))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }
}
