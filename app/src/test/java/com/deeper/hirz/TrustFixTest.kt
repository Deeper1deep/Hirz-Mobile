package com.deeper.hirz

import com.deeper.hirz.lock.Trust
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A trusted place may only open the app on the phone's own, fresh, exact position.
 * Anything else - a faked fix, a rough one, an old one, or a coarse-only permission -
 * has to open nothing.
 */
class TrustFixTest {

    @Test
    fun aFreshExactRealFixIsUsable() {
        assertTrue(Trust.fixIsUsable(mock = false, ageMs = 30_000, accuracyM = 25f, precise = true))
    }

    @Test
    fun aFakedFixOpensNothing() {
        assertFalse(Trust.fixIsUsable(mock = true, ageMs = 1_000, accuracyM = 5f, precise = true))
    }

    @Test
    fun aRoughFixOpensNothing() {
        assertFalse(Trust.fixIsUsable(mock = false, ageMs = 30_000, accuracyM = 900f, precise = true))
    }

    @Test
    fun anOldFixOpensNothing() {
        assertFalse(Trust.fixIsUsable(mock = false, ageMs = 10 * 60_000L, accuracyM = 15f, precise = true))
    }

    @Test
    fun aFixFromTheFutureOpensNothing() {
        assertFalse(Trust.fixIsUsable(mock = false, ageMs = -60_000L, accuracyM = 15f, precise = true))
    }

    @Test
    fun aCoarseOnlyPermissionOpensNothing() {
        assertFalse(Trust.fixIsUsable(mock = false, ageMs = 1_000, accuracyM = 15f, precise = false))
    }
}
