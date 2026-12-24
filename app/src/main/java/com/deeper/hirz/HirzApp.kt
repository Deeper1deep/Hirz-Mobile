package com.deeper.hirz

import android.app.Application
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider

class HirzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        HirzNotifier.ensureChannels(this)
        // Keep the launcher entry and the saved setting in step after a restart.
        val store = HirzStore.get(this)
        IconHider.setVisible(this, !store.current.hideIcon)
        HirzNotifier.showStatus(this, store.current.lockedApps.size)
    }
}
