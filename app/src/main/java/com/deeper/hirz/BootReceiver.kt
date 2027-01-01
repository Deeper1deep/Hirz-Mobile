package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.DuressQuiet
import com.deeper.hirz.system.Health
import com.deeper.hirz.system.Updater

/** Makes sure a restart or an update never leaves the phone silenced by Hirz. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CrashGuard.run(context, "boot receiver") {
            if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                DuressQuiet.restore(context)
                val pending = goAsync()
                Health.checkSoon(context.applicationContext) { pending?.finish() }
            }
            // The downloaded update has been installed; it is not needed any more.
            if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Updater.directory(context).deleteRecursively()
        }
    }
}
