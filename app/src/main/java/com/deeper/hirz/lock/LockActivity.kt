package com.deeper.hirz.lock

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.components.PinDots
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * The lock itself, drawn over the app the user just opened. A correct code or a
 * fingerprint unlocks that app for the grace period and drops back into it.
 * With dead mode on, an intruder only ever sees a plain error.
 */
class LockActivity : FragmentActivity() {

    companion object {
        const val EXTRA_PACKAGE = "com.deeper.hirz.extra.PACKAGE"
        private const val PIN_LENGTH = 4
    }

    private var targetPackage by mutableStateOf("")

    /** The app this lock is currently guarding. Exposed for the test. */
    @androidx.annotation.VisibleForTesting
    fun lockedPackage(): String = targetPackage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            HirzTheme(darkTheme = true) {
                // Read here, so a second locked app arriving through onNewIntent renames the screen.
                val label = remember(targetPackage) { appLabel(this@LockActivity, targetPackage) }
                var entered by remember(targetPackage) { mutableStateOf("") }
                var wrong by remember(targetPackage) { mutableStateOf(false) }
                var revealed by remember(targetPackage) { mutableStateOf(!store.current.deadMode) }
                var lockedFor by remember { mutableStateOf(store.lockoutRemainingMs()) }

                fun submit(pin: String) {
                    if (store.lockoutRemainingMs() > 0) {
                        lockedFor = store.lockoutRemainingMs()
                        entered = ""
                        return
                    }
                    if (store.verifyOrSetPin(pin)) {
                        LockGuard.markUnlocked(targetPackage, store.current.autoLockSeconds)
                        store.log(ActivityEntry.Kind.UNLOCKED, targetPackage)
                        finish()
                    } else {
                        wrong = true
                        entered = ""
                        lockedFor = store.lockoutRemainingMs()
                        store.log(ActivityEntry.Kind.REFUSED, targetPackage)
                    }
                }

                if (!revealed) {
                    DeadScreen(
                        onClose = { leave() },
                        onReveal = { revealed = true },
                    )
                } else {
                    HirzScreen {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(Modifier.height(64.dp))
                            HirzTile(letter = label.take(1), size = 74)
                            Spacer(Modifier.height(20.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleLarge,
                                color = HirzText,
                            )
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = when {
                                    lockedFor > 0 -> stringResource(
                                        R.string.lock_locked_out,
                                        ((lockedFor + 999) / 1000).toString(),
                                    )
                                    wrong -> stringResource(R.string.lock_wrong_pin)
                                    else -> stringResource(R.string.settings_pin_value)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (wrong) HirzPrimary else HirzTextFaint,
                            )
                            Spacer(Modifier.height(36.dp))
                            PinDots(length = PIN_LENGTH, filled = entered.length)
                            Spacer(Modifier.weight(1f))
                            PinPad(
                                onDigit = { digit ->
                                    lockedFor = store.lockoutRemainingMs()
                                    if (lockedFor == 0L && entered.length < PIN_LENGTH) {
                                        entered += digit
                                        if (entered.length == PIN_LENGTH) submit(entered)
                                    }
                                },
                                onDelete = {
                                    if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                    wrong = false
                                },
                                onBiometric = if (biometricAvailable()) {
                                    { promptBiometric() }
                                } else {
                                    null
                                },
                                biometricLabel = if (biometricAvailable()) {
                                    stringResource(R.string.lock_biometric_short)
                                } else {
                                    ""
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 40.dp),
                            )
                            Spacer(Modifier.height(44.dp))
                        }
                    }
                }
            }
        }
    }

    /**
     * Back, and the close button in dead mode, go to the home screen. The app
     * behind the lock is never brought back to the front, so leaving the lock
     * cannot reveal it.
     */
    private fun leave() {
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
    }

    private fun biometricAvailable(): Boolean =
        BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

    private fun promptBiometric() {
        val store = HirzStore.get(this)
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    LockGuard.markUnlocked(targetPackage, store.current.autoLockSeconds)
                    store.log(ActivityEntry.Kind.UNLOCKED, targetPackage)
                    finish()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = Unit
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_biometric_title))
                .setNegativeButtonText(getString(R.string.lock_use_pin))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build(),
        )
    }
}

/**
 * Dead mode: what an intruder sees. Deliberately blank, no branding, no green.
 * A long press on the message brings the real code pad back for the owner.
 */
@Composable
private fun DeadScreen(onClose: () -> Unit, onReveal: () -> Unit) {
    HirzScreen {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.dead_title),
                style = MaterialTheme.typography.titleMedium,
                color = HirzTextMuted,
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onReveal() })
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.dead_body),
                style = MaterialTheme.typography.bodyMedium,
                color = HirzTextFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 46.dp),
            )
            Spacer(Modifier.height(34.dp))
            HirzPrimaryButton(
                text = stringResource(R.string.dead_close),
                onClick = onClose,
                modifier = Modifier.padding(horizontal = 60.dp),
            )
        }
    }
}
