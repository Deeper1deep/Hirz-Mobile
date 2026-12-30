package com.deeper.hirz

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.lock.LockPresence
import com.deeper.hirz.service.HirzAccessibilityService
import com.deeper.hirz.ui.AppPrefs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The pages that can switch Hirz off ask for the code, whatever the owner has chosen to
 * lock, and a grace period does not survive the screen going off.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class SettingsAreProtectedTest {

    private val context: android.app.Application = ApplicationProvider.getApplicationContext()
    private val store get() = HirzStore.get(context)

    @Before
    fun setUp() {
        store.reset()
        store.setPin("147258")
        AppPrefs.setOnboardingStep(context, AppPrefs.DONE)
    }

    /** Whether opening [app] brings up a lock screen. */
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

    @Test
    fun theSettingsAskForTheCodeWithNoAppsChosen() {
        assertTrue(store.current.lockedApps.isEmpty())
        assertTrue(asksFor("com.android.settings"))
    }

    @Test
    fun theInstallerAndThePermissionControllerAreProtectedToo() {
        assertTrue(asksFor("com.android.packageinstaller"))
        assertTrue(asksFor("com.android.permissioncontroller"))
    }

    @Test
    fun anOrdinaryAppIsLeftAloneUnlessItWasChosen() {
        assertFalse(asksFor("com.example.chat"))
    }

    @Test
    fun settingTheAppUpDoesNotAskAtTheSettings() {
        // Halfway through setup he is being sent to the settings to grant permissions.
        AppPrefs.setOnboardingStep(context, 2)
        assertFalse(asksFor("com.android.settings"))
    }

    @Test
    fun theScreenGoingOffEndsTheGracePeriod() {
        LockGuard.markUnlocked("com.example.chat", 600)
        assertTrue(LockGuard.isUnlocked("com.example.chat"))
        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("the next unlock has to ask again", LockGuard.isUnlocked("com.example.chat"))
    }
}
