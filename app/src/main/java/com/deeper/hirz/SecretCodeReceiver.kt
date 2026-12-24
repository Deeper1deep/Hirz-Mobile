package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Opens Hirz from the dialer code *#*#4479#*#* once the launcher icon is removed.
 */
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(launch)
    }
}
