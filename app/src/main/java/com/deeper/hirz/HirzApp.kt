package com.deeper.hirz

import com.deeper.hirz.ui.Session
import android.content.IntentFilter
import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import android.app.Application
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider
import com.deeper.hirz.system.DuressQuiet
import com.deeper.hirz.system.Health
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.LockGuard

private const val DAMAGED_ID = 1103

class HirzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // First of all, so that anything failing below is written down.
        CrashGuard.install(this)
        CrashGuard.run(this, "app start: screen receiver") {
            // Turning the screen off always locks Hirz, even in the middle of a settings trip.
            registerReceiver(
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        CrashGuard.run(context, "screen off") {
                            Session.lock()
                            Guest.end()
                            // A grace period must not survive the screen going off: coming back
                            // later has to ask for the code again.
                            LockGuard.lockAll()
                        }
                    }
                },
                IntentFilter(Intent.ACTION_SCREEN_OFF),
            )
        }
        // A crash or restart must not leave the phone silenced.
        CrashGuard.run(this, "app start: sound") { DuressQuiet.restore(this) }
        CrashGuard.run(this, "app start: notifications") { HirzNotifier.ensureChannels(this) }
        CrashGuard.run(this, "app start: icon and status") {
            // Keep the launcher entry and the saved setting in step after a restart.
            val store = HirzStore.get(this)
            IconHider.setVisible(this, !store.current.hideIcon)
            HirzNotifier.showStatus(this, store.current.lockedApps.size)
        }
        CrashGuard.run(this, "app start: health") {
            if (HirzStore.get(this).current.damaged) {
                CrashGuard.notifyProblem(this, DAMAGED_ID, R.string.damaged_title, R.string.damaged_notice)
            }
            Health.schedule(this)
        }
    }
}
