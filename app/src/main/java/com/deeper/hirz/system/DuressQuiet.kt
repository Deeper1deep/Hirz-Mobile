package com.deeper.hirz.system

import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Quiets the phone during duress and puts it back. The earlier setting is written to disk
 * before anything changes, so a crash or a restart can still restore it.
 */
object DuressQuiet {

    private const val PREFS = "hirz.quiet"
    private const val KEY = "previous"

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun allowed(context: Context): Boolean = manager(context).isNotificationPolicyAccessGranted

    /** Alarms only: calls and alerts are silent, alarms still ring. */
    fun apply(context: Context) {
        val manager = manager(context)
        if (!manager.isNotificationPolicyAccessGranted) return
        val now = manager.currentInterruptionFilter
        // Already as quiet, or unknown: leave the person's own setting alone.
        if (now != NotificationManager.INTERRUPTION_FILTER_ALL && now != NotificationManager.INTERRUPTION_FILTER_PRIORITY) return
        if (!prefs(context).edit().putInt(KEY, now).commit()) return
        runCatching { manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS) }
    }

    fun restore(context: Context) {
        val previous = prefs(context).getInt(KEY, -1)
        if (previous == -1) return
        val manager = manager(context)
        // Without the access nothing can be changed; keep the note for another try.
        if (!manager.isNotificationPolicyAccessGranted) return
        val done = runCatching {
            if (Build.VERSION.SDK_INT >= 35) {
                // From Android 15 an app only switches its own rule on and off.
                manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            } else if (manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                manager.setInterruptionFilter(previous)
            }
        }.isSuccess
        if (done) prefs(context).edit().remove(KEY).commit()
    }
}
