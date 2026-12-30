package com.deeper.hirz

import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.deeper.hirz.system.Wallpaper
import androidx.lifecycle.lifecycleScope
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.ThemeMode
import com.deeper.hirz.ui.nav.HirzRoot
import com.deeper.hirz.ui.theme.HirzTheme

class MainActivity : ComponentActivity() {

    /**
     * The system's photo picker, which needs no permission. Registered here and not on the
     * settings screen, so the choice still arrives if the code was asked for on the way back.
     */
    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val app = applicationContext
            lifecycleScope.launch(Dispatchers.IO) { Wallpaper.save(app, uri) }
        }
    }

    fun pickWallpaper() {
        Session.beginSystemTrip()
        val opened = runCatching {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure { CrashGuard.handled(this, "photo picker", it) }.isSuccess
        if (!opened) Session.onAppResumed()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppPrefs.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Everything here shows a code, a photo or how the owner set the lock up.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val mode by AppPrefs.theme(this).collectAsState()
            val dark = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            HirzTheme(darkTheme = dark) {
                HirzRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Opening Hirz is what ends the pause after repeated crashes.
        CrashGuard.appOpened(this)
        Session.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        // Leaving Hirz's own code screen counts like closing a lock screen.
        Decoy.restartCount()
        // With the decoy on, even a trip to system settings ends with the code being asked again.
        if (HirzStore.get(this).current.decoyEnabled) Session.lock() else Session.onAppStopped()
    }
}
