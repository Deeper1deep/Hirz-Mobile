package com.deeper.hirz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.deeper.hirz.data.HirzStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The recovery code can replace the lock code, so it has to be as strict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
class RecoveryCodeTest {

    private lateinit var store: HirzStore

    @Before
    fun setUp() {
        store = HirzStore.newInstance(ApplicationProvider.getApplicationContext<Context>())
        store.reset()
        store.setPin("1234")
    }

    @Test
    fun onlyTheHashIsKeptAndTypingStyleDoesNotMatter() {
        assertFalse(store.verifyRecoveryCode("AAAA-AAAA-AAAA"))
        val code = store.createRecoveryCode()!!
        assertFalse(store.current.recoveryHash.orEmpty().contains(code.replace("-", "")))
        assertTrue(store.verifyRecoveryCode(code.lowercase().replace("-", " ")))
    }

    @Test
    fun itWorksOnce() {
        val code = store.createRecoveryCode()!!
        store.resetPinAfterRecovery("5678")
        assertNull(store.current.recoveryHash)
        assertFalse(store.verifyRecoveryCode(code))
        assertTrue(store.verifyOrSetPin("5678"))
    }

    @Test
    fun wrongGuessesShareTheLockout() {
        val code = store.createRecoveryCode()!!
        repeat(5) { store.verifyRecoveryCode("0000-0000-0000") }
        assertTrue(store.lockoutRemainingMs() > 0)
        assertFalse(store.verifyRecoveryCode(code))
        assertFalse(store.verifyOrSetPin("1234"))
    }
}
