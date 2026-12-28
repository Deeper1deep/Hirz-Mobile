package com.deeper.hirz

import com.deeper.hirz.ui.Session
import android.content.IntentFilter
import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import android.app.Application
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider

class HirzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Turning the screen off always locks Hirz, even in the middle of a settings trip.
        registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = Session.lock()
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
        )
        HirzNotifier.ensureChannels(this)
        // Keep the launcher entry and the saved setting in step after a restart.
        val store = HirzStore.get(this)
        IconHider.setVisible(this, !store.current.hideIcon)
        HirzNotifier.showStatus(this, store.current.lockedApps.size)
    }
}
