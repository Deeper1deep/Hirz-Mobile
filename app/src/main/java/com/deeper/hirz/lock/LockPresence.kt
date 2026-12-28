package com.deeper.hirz.lock

/**
 * Which app the lock screen is in front of right now. There is no timer: once the
 * lock screen is left, the next entry into the app launches it again.
 */
object LockPresence {
    private var visible: String? = null
    private var requested: String? = null

    fun shown(packageName: String) {
        visible = packageName
        requested = null
    }

    fun left() {
        visible = null
        requested = null
    }

    /** True while the lock screen for this app is in front, so there is nothing to do. */
    fun isShowing(packageName: String): Boolean = visible == packageName

    /**
     * Notes a launch and says whether it is a new one. A repeat still launches (the
     * activity is single-top, so it cannot stack) but is not logged a second time.
     */
    fun request(packageName: String): Boolean {
        if (requested == packageName) return false
        requested = packageName
        return true
    }
}
