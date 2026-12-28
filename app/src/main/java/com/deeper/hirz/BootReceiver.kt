package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.deeper.hirz.system.DuressQuiet

/** Makes sure a restart or an update never leaves the phone silenced by Hirz. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            DuressQuiet.restore(context)
        }
    }
}
