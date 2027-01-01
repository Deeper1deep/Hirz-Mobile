package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Opens Hirz from the dialer code *#*#4479#*#* once the launcher icon is removed.
 *
 * It has to be exported, because the phone's telephony process sends the code. No permission is
 * asked of the sender: some dialers do not hold one, and with the icon hidden this is the only
 * way in, so a check the dialer cannot pass would lock the owner out of his own app. Anything
 * but this code is ignored, and all it does is open Hirz, which asks for the code.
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
