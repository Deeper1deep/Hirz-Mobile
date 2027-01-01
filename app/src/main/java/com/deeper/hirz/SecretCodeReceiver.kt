package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Opens Hirz from the dialer code *#*#4479#*#* once the launcher icon is removed.
 *
 * It has to be exported, because the phone's telephony process sends the code. The manifest
 * asks the sender for BROADCAST_SMS, which that process holds and an installed app cannot,
 * and anything but this code is ignored. All it does is open Hirz, which asks for the code.
 */
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != "android.provider.Telephony.SECRET_CODE" || intent.data?.host != "4479") return
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(launch)
    }
}
