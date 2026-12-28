package com.deeper.hirz.lock

import androidx.lifecycle.Lifecycle
import android.view.WindowManager
import android.os.Build
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.size
import android.view.HapticFeedbackConstants
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.ThemeMode
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * The lock itself, drawn over the app the user just opened. A correct code or a
 * fingerprint unlocks that app for the grace period and drops back into it.
 * With dead mode on, an intruder only ever sees a plain error.
 */
class LockActivity : FragmentActivity() {

    companion object {
        const val EXTRA_PACKAGE = "com.deeper.hirz.extra.PACKAGE"
    }

    private var targetPackage by mutableStateOf("")

    /** The app this lock is currently guarding. Exposed for the test. */
    @androidx.annotation.VisibleForTesting
    fun lockedPackage(): String = targetPackage

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppPrefs.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverKeyguard()
        enableEdgeToEdge()
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (targetPackage.isEmpty()) {
            finish()
            return
        }

        val store = HirzStore.get(this)
        LockGuard.lockNow(targetPackage)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    leave()
                }
            },
        )

        setContent {
            val mode by AppPrefs.theme(this).collectAsState()
            val dark = when (mode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }
            HirzTheme(darkTheme = dark) {
                // A retarget starts the screen over: no half-typed code carries across.
                key(targetPackage) {
                    var revealed by remember { mutableStateOf(!store.current.deadMode) }
                    Box(Modifier.fillMaxSize().background(HirzTheme.colors.background).systemBarsPadding()) {
                        if (revealed) {
                            LockContent(store, targetPackage, onUnlocked = ::unlock)
                            val state by store.state.collectAsState()
                            if (state.decoyEnabled) {
                                // Physically top left in both languages: it is empty in this layout.
                                SecretCorner(store, Modifier.align(AbsoluteAlignment.TopLeft))
                            }
                        } else {
                            DeadScreen(onClose = ::leave, onReveal = { revealed = true })
                        }
                    }
                }
            }
        }
    }

    private fun showOverKeyguard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
    }

    override fun onDestroy() {
        Decoy.restartCount()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (targetPackage.isNotEmpty()) LockPresence.shown(targetPackage)
    }

    override fun onPause() {
        LockPresence.left()
        super.onPause()
    }

    private fun unlock() {
        LockPresence.left()
        val store = HirzStore.get(this)
        Decoy.clear()
        LockGuard.markUnlocked(targetPackage, store.current.autoLockSeconds)
        store.log(ActivityEntry.Kind.UNLOCKED, targetPackage)
        finish()
    }

    /**
     * Back, and the close button in dead mode, go to the home screen. The app
     * behind the lock is never brought back to the front, so leaving the lock
     * cannot reveal it.
     */
    private fun leave() {
        LockPresence.left()
        Decoy.restartCount()
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(home) }
        finish()
    }

    /** A second lock request while this screen is alive targets the new app. */
    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val next = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (next.isEmpty() || next == targetPackage) return
        targetPackage = next
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) LockPresence.shown(next)
    }
}

@Composable
fun LockContent(store: HirzStore, packageName: String, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val label = remember(packageName) { appLabel(context, packageName) }
    VerifyPin(
        store = store,
        header = { AppIcon(packageName, 76.dp) },
        title = label,
        onVerified = onUnlocked,
        // Queued, so a wrong code is not slower on screen than a decoy refusal.
        onRefused = { store.logAsync(ActivityEntry.Kind.REFUSED, packageName) },
        check = { pin -> store.checkPin(pin) { Decoy.refuse(store.current) } },
        onInput = { Decoy.input(store.current) },
        fingerprintAllowed = { Decoy.fingerprintAllowed(store.current) },
    )
}

/**
 * An unmarked square: a double tap switches the fingerprint off or back on. It draws
 * nothing and has no semantics, so accessibility services cannot find it.
 */
@Composable
private fun SecretCorner(store: HirzStore, modifier: Modifier) {
    val view = LocalView.current
    Box(
        modifier.size(44.dp).pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = {
                    Decoy.input(store.current)
                    Decoy.toggleFingerprint()
                    // The system skips this when touch feedback is off. No permission is needed.
                    view.performHapticFeedback(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            HapticFeedbackConstants.TEXT_HANDLE_MOVE
                        } else {
                            HapticFeedbackConstants.CLOCK_TICK
                        },
                    )
                },
            )
        },
    )
}

/**
 * Dead mode: what an intruder sees. Deliberately blank, no branding.
 * A long press on the message brings the real code pad back for the owner.
 */
@Composable
private fun DeadScreen(onClose: () -> Unit, onReveal: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.dead_title),
            style = MaterialTheme.typography.titleMedium,
            color = HirzTheme.colors.textSecondary,
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { onReveal() })
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.dead_body),
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 48.dp),
        )
        Spacer(Modifier.height(32.dp))
        HirzOutlineButton(stringResource(R.string.dead_close), onClose, Modifier.padding(horizontal = 64.dp))
    }
}
