package com.deeper.hirz.ui

import androidx.annotation.VisibleForTesting
import android.os.SystemClock
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the person in front of Hirz itself has proved they know the code.
 * Without this, anyone could open Hirz and switch every lock off. Held in memory only.
 *
 * It is dropped on a genuine lock event: the screen going off, leaving Hirz, or going
 * to the home screen. A trip Hirz itself starts into system settings or a permission
 * dialog is not one, so returning from it does not ask again.
 */
object Session {
    /** How long one trip to system settings may take before the code is asked again. */
    const val MAX_TRIP_MS = 5 * 60_000L

    var unlocked by mutableStateOf(false)
        private set

    private var tripStartedAt: Long? = null

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    fun unlock() {
        unlocked = true
        tripStartedAt = null
    }

    fun lock() {
        unlocked = false
        tripStartedAt = null
    }

    fun beginSystemTrip() {
        tripStartedAt = clock()
    }

    /** Hirz's window stopped being visible. */
    fun onAppStopped() {
        if (tripStartedAt == null) lock()
    }

    /** Hirz is in front again. */
    fun onAppResumed() {
        val started = tripStartedAt ?: return
        tripStartedAt = null
        if (clock() - started > MAX_TRIP_MS) unlocked = false
    }

    /** The home screen came up in the middle of a trip: the person walked away from it. */
    fun onHomeScreen() {
        if (tripStartedAt != null) lock()
    }

    fun openSystem(context: Context, intent: Intent): Boolean {
        beginSystemTrip()
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) tripStartedAt = null
        return opened
    }
}
