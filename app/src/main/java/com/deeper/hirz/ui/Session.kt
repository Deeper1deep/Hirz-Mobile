package com.deeper.hirz.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the person in front of Hirz itself has proved they know the code.
 * Without this, anyone could open Hirz and switch every lock off. Held in memory
 * only, and dropped whenever the app is left, system settings included.
 */
object Session {
    var unlocked by mutableStateOf(false)
        private set

    fun unlock() {
        unlocked = true
    }

    fun lock() {
        unlocked = false
    }

    fun openSystem(context: Context, intent: Intent): Boolean =
        runCatching { context.startActivity(intent) }.isSuccess
}
