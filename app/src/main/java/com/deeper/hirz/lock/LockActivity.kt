package com.deeper.hirz.lock

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.HirzWhiteLow

/**
 * The lock itself: drawn over the app the user just opened. A correct code (or a
 * fingerprint) marks the app unlocked for the grace period and drops back into it.
 */
class LockActivity : FragmentActivity() {

    companion object {
        const val EXTRA_PACKAGE = "com.deeper.hirz.extra.PACKAGE"
        private const val PIN_LENGTH = 4
    }

    private var packageName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (packageName.isEmpty()) {
            finish()
            return
        }

        val store = HirzStore.get(this)
        val label = appLabel(this, packageName)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Never reveal the app behind the lock.
                    moveTaskToBack(true)
                    finish()
                }
            },
        )

        setContent {
            HirzTheme {
                var entered by remember { mutableStateOf("") }
                var wrong by remember { mutableStateOf(false) }

                fun submit(pin: String) {
                    if (store.verifyOrSetPin(pin)) {
                        LockGuard.markUnlocked(packageName, store.current.autoLockSeconds)
                        store.log(ActivityEntry.Kind.UNLOCKED, packageName)
                        finish()
                    } else {
                        wrong = true
                        entered = ""
                        store.log(ActivityEntry.Kind.REFUSED, packageName)
                    }
                }

                LockScreen(
                    appLabel = label,
                    entered = entered,
                    wrong = wrong,
                    biometricEnabled = biometricAvailable(),
                    onDigit = { digit ->
                        if (entered.length < PIN_LENGTH) {
                            entered += digit
                            if (entered.length == PIN_LENGTH) submit(entered)
                        }
                    },
                    onDelete = {
                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                        wrong = false
                    },
                    onBiometric = { promptBiometric() },
                )
            }
        }
    }

    private fun biometricAvailable(): Boolean {
        val manager = BiometricManager.from(this)
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometric() {
        val store = HirzStore.get(this)
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    LockGuard.markUnlocked(packageName, store.current.autoLockSeconds)
                    store.log(ActivityEntry.Kind.UNLOCKED, packageName)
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

@Composable
private fun LockScreen(
    appLabel: String,
    entered: String,
    wrong: Boolean,
    biometricEnabled: Boolean,
    onDigit: (String) -> Unit,
    onDelete: () -> Unit,
    onBiometric: () -> Unit,
) {
    HirzScreen {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            HirzTile(letter = appLabel.take(1), size = 74)
            Spacer(Modifier.height(20.dp))
            Text(text = appLabel, style = MaterialTheme.typography.titleLarge, color = HirzText)
            Spacer(Modifier.height(7.dp))
            Text(
                text = if (wrong) {
                    "الرمز غير صحيح" // replaced by string resource in the next pass
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = HirzPrimary,
            )

            Spacer(Modifier.height(40.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { index ->
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(if (index < entered.length) HirzPrimary else HirzWhiteLow),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.padding(horizontal = 40.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KeypadRow(listOf("1", "2", "3"), onDigit)
                KeypadRow(listOf("4", "5", "6"), onDigit)
                KeypadRow(listOf("7", "8", "9"), onDigit)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KeypadKey(
                        label = if (biometricEnabled) "بصمة" else "",
                        muted = true,
                        modifier = Modifier.weight(1f),
                        onClick = { if (biometricEnabled) onBiometric() },
                    )
                    KeypadKey(
                        label = "0",
                        modifier = Modifier.weight(1f),
                        onClick = { onDigit("0") },
                    )
                    KeypadKey(
                        label = "حذف",
                        muted = true,
                        modifier = Modifier.weight(1f),
                        onClick = onDelete,
                    )
                }
            }
            Spacer(Modifier.height(44.dp))
        }
    }
}

@Composable
private fun KeypadRow(digits: List<String>, onDigit: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        digits.forEach { digit ->
            KeypadKey(label = digit, modifier = Modifier.weight(1f), onClick = { onDigit(digit) })
        }
    }
}

@Composable
private fun KeypadKey(
    label: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(CircleShape)
            .background(if (muted) androidx.compose.ui.graphics.Color.Transparent else HirzWhiteLow.copy(alpha = 0.08f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (muted) {
                MaterialTheme.typography.labelLarge
            } else {
                MaterialTheme.typography.titleLarge
            },
            fontWeight = if (muted) FontWeight.Medium else FontWeight.Normal,
            color = if (muted) HirzTextFaint else HirzText,
            textAlign = TextAlign.Center,
        )
    }
}
