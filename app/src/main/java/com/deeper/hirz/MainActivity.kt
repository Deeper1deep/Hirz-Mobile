package com.deeper.hirz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.deeper.hirz.ui.nav.AppGate
import com.deeper.hirz.ui.nav.HirzNavHost
import com.deeper.hirz.ui.theme.HirzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HirzTheme {
                HirzNavHost()
            }
        }
    }

    /** Leaving Hirz closes it again. A rotation is not leaving. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppGate.lock()
    }
}
