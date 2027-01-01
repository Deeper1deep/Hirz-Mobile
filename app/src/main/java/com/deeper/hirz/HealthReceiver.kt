package com.deeper.hirz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.Health

/** The hourly look at whether protection is running. */
class HealthReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CrashGuard.run(context, "health receiver") {
            val pending = goAsync()
            Health.checkSoon(context.applicationContext) { pending?.finish() }
        }
    }
}
