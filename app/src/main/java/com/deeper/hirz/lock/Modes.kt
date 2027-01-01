package com.deeper.hirz.lock

import android.content.Context
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.service.HirzNotificationService
import com.deeper.hirz.system.DuressQuiet
import com.deeper.hirz.ui.Session

/**
 * Guest mode: the apps on the guest list open, everything else stays locked. Held in
 * memory only, so a new process is never in it.
 */
object Guest {

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    /** When the guest last did something Hirz could see. Null outside guest mode. */
    private var lastSeen: Long? = null

    fun start() {
        // Grace periods earned with the real code do not carry over to the guest.
        LockGuard.lockAll()
        Session.lock()
        lastSeen = clock()
    }

    fun end() {
        lastSeen = null
    }

    fun seen() {
        if (lastSeen != null) lastSeen = clock()
    }

    fun isActive(state: HirzState): Boolean {
        val seen = lastSeen ?: return false
        if (state.guestPinHash == null || clock() - seen > state.guestIdleSeconds * 1000L) {
            end()
            return false
        }
        return true
    }
}

/**
 * Duress: every locked app locks at once and notifications are put away. It is saved, so
 * restarting the phone does not lift it. Only the real code ends it. Nothing is deleted.
 */
object Duress {

    fun start(context: Context) {
        val store = HirzStore.get(context)
        store.setDuressActive(true)
        Guest.end()
        LockGuard.lockAll()
        Session.lock()
        HirzNotificationService.sweep()
        if (store.current.duressQuiet) DuressQuiet.apply(context)
    }

    fun end(context: Context) {
        val store = HirzStore.get(context)
        if (store.current.duressActive) store.setDuressActive(false)
        DuressQuiet.restore(context)
    }
}

/** The owner proved who they are: both restricted states are over. */
fun ownerUnlocked(context: Context) {
    Guest.end()
    Duress.end(context)
}
