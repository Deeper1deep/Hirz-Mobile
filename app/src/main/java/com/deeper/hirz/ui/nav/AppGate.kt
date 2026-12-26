package com.deeper.hirz.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the code has been entered for Hirz itself. Held in memory only, so a
 * new process always starts closed.
 */
object AppGate {
    var unlocked by mutableStateOf(false)
        private set

    fun unlock() {
        unlocked = true
    }

    fun lock() {
        unlocked = false
    }
}
