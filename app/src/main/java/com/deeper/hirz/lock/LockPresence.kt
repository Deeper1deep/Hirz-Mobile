package com.deeper.hirz.lock

/**
 * Which app the lock screen is in front of right now. There is no timer: once the
 * lock screen is left, the next entry into the app launches it again.
 */
object LockPresence {
    /** Told when a lock screen that was in front goes, and when one has been drawn. */
    interface Watcher {
        fun onLeft()
        fun onDrawn()

        /** The lock screen was closed on purpose, to go home. */
        fun onDismissed()
    }

    var watcher: Watcher? = null

    private var visible: String? = null
    private var requested: String? = null

    fun shown(packageName: String) {
        visible = packageName
        requested = null
    }

    fun left() {
        val wasShowing = visible != null
        visible = null
        requested = null
        if (wasShowing) watcher?.onLeft()
    }

    /** The lock screen's own window is on the glass, so nothing needs to cover the app for it. */
    fun drawn() {
        watcher?.onDrawn()
    }

    fun dismissed() {
        watcher?.onDismissed()
    }

    /** True while the lock screen for this app is in front, so there is nothing to do. */
    fun isShowing(packageName: String): Boolean = visible == packageName

    /**
     * True while a lock screen for this app has been asked for and has not arrived yet.
     * A cold start can take seconds, and going home during that wait is what threw the
     * owner out of the app he had just opened.
     */
    fun isComing(packageName: String): Boolean = requested == packageName && visible == null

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
