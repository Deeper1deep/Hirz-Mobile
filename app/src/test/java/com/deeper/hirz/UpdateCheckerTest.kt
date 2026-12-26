package com.deeper.hirz

import com.deeper.hirz.system.UpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun newerVersionsAreDetected() {
        assertTrue(UpdateChecker.isNewer("0.2.0", "0.1.0"))
        assertTrue(UpdateChecker.isNewer("1.0.0", "0.9.9"))
        assertTrue(UpdateChecker.isNewer("0.1.1", "0.1.0"))
        assertTrue(UpdateChecker.isNewer("0.1.0.1", "0.1.0"))
    }

    @Test
    fun sameOrOlderVersionsAreNotUpdates() {
        assertFalse(UpdateChecker.isNewer("0.1.0", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.1", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.0.9", "0.1.0"))
        assertFalse(UpdateChecker.isNewer(null, "0.1.0"))
        assertFalse(UpdateChecker.isNewer("", "0.1.0"))
    }
}
