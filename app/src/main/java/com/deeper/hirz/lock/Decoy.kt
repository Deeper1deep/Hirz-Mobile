package com.deeper.hirz.lock

import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.deeper.hirz.data.HirzState

/**
 * Decoy unlock: the right code is turned down a few times before it works, and the
 * fingerprint can be silently switched off. All of this lives in memory only, so a
 * new process starts with the full number of refusals and a working fingerprint.
 *
 * Nothing here counts failures, locks out or writes to the activity log.
 */
object Decoy {

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    /** Refusals still to give. Null means the full configured number. */
    private var remaining: Int? = null
    private var lastInput: Long? = null

    @VisibleForTesting
    internal var fingerprintOff = false
        private set

    /** Call on every input, before acting on it: a long enough pause starts the count over. */
    fun input(state: HirzState) {
        val now = clock()
        val last = lastInput
        if (last != null && now - last > state.decoyIdleSeconds * 1000L) remaining = null
        lastInput = now
    }

    /** For a code already known to be right: true if it must be turned down this time. */
    fun refuse(state: HirzState): Boolean {
        if (!state.decoyEnabled) return false
        val left = remaining ?: state.decoyCount
        if (left <= 0) return false
        remaining = left - 1
        return true
    }

    /** The lock screen went away: the next one starts with the full count. */
    fun restartCount() {
        remaining = null
        lastInput = null
    }

    /** After a successful unlock, or when the feature is turned off: everything is normal again. */
    fun clear() {
        restartCount()
        fingerprintOff = false
    }

    fun toggleFingerprint() {
        fingerprintOff = !fingerprintOff
    }

    // The corner's switch works with the decoy on or off.
    fun fingerprintAllowed(): Boolean = !fingerprintOff
}
