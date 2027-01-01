package com.deeper.hirz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.LockGuard
import com.deeper.hirz.ui.screens.graceLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * He asked for the lock to be able to come back the moment he leaves a locked app, instead of
 * the shortest delay the app offered. The shortest choice reads as "Immediately" and is stored
 * as zero seconds, which the guard already understands as "already expired".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class GraceOptionTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        HirzStore.get(context).reset()
        LockGuard.lockAll()
    }

    @Test
    fun theShortestGraceIsImmediately() {
        assertEquals("Immediately", graceLabel(context, 0))
    }

    @Test
    @Config(sdk = [34, 35], qualifiers = "ar")
    fun theShortestGraceIsImmediatelyInArabic() {
        assertEquals("فوراً", graceLabel(context, 0))
    }

    @Test
    fun aGraceOfZeroLocksTheMomentHeLeaves() {
        val store = HirzStore.get(context)
        store.setAutoLockSeconds(0)
        assertEquals(0, store.current.autoLockSeconds)
        LockGuard.markUnlocked("com.example.locked", store.current.autoLockSeconds)
        assertFalse(LockGuard.isUnlocked("com.example.locked"))
    }
}
