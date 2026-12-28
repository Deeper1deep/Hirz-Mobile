package com.deeper.hirz.ui.auth

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.PIN_LENGTH
import com.deeper.hirz.ui.components.PinDots
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.theme.HirzTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

fun biometricAvailable(activity: FragmentActivity): Boolean =
    BiometricManager.from(activity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS

fun promptBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_biometric_title))
            .setNegativeButtonText(activity.getString(R.string.lock_use_pin))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build(),
    )
}

/**
 * The one layout behind every code screen: who is asking, the dots, and the pad.
 * It scrolls on short screens, so no key is ever pushed out of reach.
 */
@Composable
fun PinLayout(
    header: @Composable () -> Unit,
    title: String,
    message: String,
    entered: Int,
    error: Boolean,
    onDigit: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    errorCount: Int = 0,
    length: Int = PIN_LENGTH,
    enabled: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    footer: @Composable () -> Unit = {},
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorCount) {
        if (errorCount > 0) {
            listOf(18f, -16f, 12f, -8f, 4f, 0f).forEach { shake.animateTo(it, tween(45)) }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxHeight < 700.dp
        val height = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(if (compact) 20.dp else 56.dp))
                header()
                Spacer(Modifier.height(16.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = HirzTheme.colors.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error) HirzTheme.colors.danger else HirzTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(if (compact) 16.dp else 28.dp))
                PinDots(entered, error, Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }, length)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(16.dp))
                PinPad(
                    onDigit = onDigit,
                    onDelete = onDelete,
                    enabled = enabled,
                    onBiometric = onBiometric,
                    keySize = if (compact) 64.dp else 76.dp,
                )
                footer()
                Spacer(Modifier.height(if (compact) 12.dp else 32.dp))
            }
        }
    }
}

/**
 * Choose a code and type it again. Shared by onboarding, "change code" and
 * recovery, so the three behave identically.
 */
@Composable
fun NewPinFlow(
    header: @Composable () -> Unit,
    onChosen: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = PIN_LENGTH,
    title: String? = null,
    /** Why the last choice was turned down, shown until the next digit. */
    problem: String? = null,
    onTyping: () -> Unit = {},
) {
    var first by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf("") }
    var mismatches by remember { mutableIntStateOf(0) }
    var mismatch by remember { mutableStateOf(false) }

    BackHandler(enabled = first != null) {
        first = null
        entered = ""
    }
    PinLayout(
        header = header,
        title = if (first == null) title ?: stringResource(R.string.pin_setup_title) else stringResource(R.string.pin_confirm_title),
        message = problem ?: stringResource(
            when {
                mismatch -> R.string.pin_mismatch
                first == null -> R.string.pin_setup_body
                else -> R.string.pin_confirm_body
            },
        ),
        entered = entered.length,
        length = length,
        error = mismatch || problem != null,
        errorCount = mismatches,
        modifier = modifier,
        onDigit = { digit ->
            mismatch = false
            onTyping()
            if (entered.length < length) entered += digit
            if (entered.length == length) {
                val chosen = first
                when {
                    chosen == null -> first = entered
                    chosen == entered -> {
                        first = null
                        onChosen(entered)
                    }
                    else -> {
                        first = null
                        mismatch = true
                        mismatches++
                    }
                }
                entered = ""
            }
        },
        onDelete = { entered = entered.dropLast(1) },
    )
}

/**
 * Ask for the code, with the shared rate limit, the fingerprint when the phone
 * has one, and the recovery code when one was created.
 */
@Composable
fun VerifyPin(
    store: HirzStore,
    header: @Composable () -> Unit,
    title: String,
    onVerified: () -> Unit,
    modifier: Modifier = Modifier,
    biometric: Boolean = true,
    allowRecovery: Boolean = true,
    onRefused: () -> Unit = {},
    check: (String) -> PinResult = { store.checkPin(it) },
    onInput: () -> Unit = {},
    // Hirz's own screens take the real code, not a finger, while guest or duress is on.
    fingerprintAllowed: () -> Boolean = { !store.current.duressActive && !Guest.isActive(store.current) },
    onGuest: () -> Boolean = { false },
    onDuress: (String) -> Boolean = { false },
) {
    val activity = LocalContext.current as? FragmentActivity
    var entered by remember { mutableStateOf("") }
    var wrongCount by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    var lockedFor by remember { mutableLongStateOf(store.lockoutRemainingMs()) }
    var recovering by remember { mutableStateOf(false) }
    // The last entry, when it was the start of the duress code.
    var started by remember { mutableStateOf<String?>(null) }

    // Counts the lockout down on screen and re-enables the pad when it ends.
    LaunchedEffect(lockedFor > 0, recovering) {
        while (lockedFor > 0) {
            delay(500)
            lockedFor = store.lockoutRemainingMs()
        }
    }

    if (recovering) {
        RecoveryFlow(store, header, onCancel = { recovering = false }, onDone = onVerified, modifier = modifier)
        return
    }

    PinLayout(
        header = header,
        title = title,
        message = when {
            lockedFor > 0 -> stringResource(R.string.lock_locked_out, ((lockedFor + 999) / 1000).toString())
            wrong -> stringResource(R.string.lock_wrong_pin)
            else -> stringResource(R.string.lock_enter_pin)
        },
        entered = entered.length,
        error = wrong || lockedFor > 0,
        errorCount = wrongCount,
        enabled = lockedFor == 0L,
        modifier = modifier,
        onBiometric = if (biometric && activity != null && biometricAvailable(activity)) {
            {
                onInput()
                // When not allowed the key stays as it is and does nothing beyond its own tap feedback.
                if (fingerprintAllowed()) {
                    promptBiometric(activity) { if (fingerprintAllowed()) onVerified() }
                }
            }
        } else {
            null
        },
        onDigit = { digit ->
            onInput()
            wrong = false
            lockedFor = store.lockoutRemainingMs()
            if (lockedFor == 0L && entered.length < PIN_LENGTH) {
                entered += digit
                fun showWrong() {
                    wrong = true
                    wrongCount++
                    lockedFor = store.lockoutRemainingMs()
                }
                val prefix = started
                val rest = HirzState.DURESS_DIGITS - PIN_LENGTH
                if (prefix != null && entered.length == rest && onDuress(prefix + entered)) {
                    started = null
                    entered = ""
                    showWrong()
                } else if (entered.length == PIN_LENGTH) {
                    val typed = entered
                    val result = check(typed)
                    entered = ""
                    started = typed.takeIf { result == PinResult.DURESS_PREFIX }
                    when {
                        result == PinResult.ACCEPTED -> onVerified()
                        result == PinResult.GUEST && onGuest() -> Unit
                        else -> {
                            showWrong()
                            if (result == PinResult.REJECTED) onRefused()
                        }
                    }
                }
            }
        },
        onDelete = {
            onInput()
            entered = entered.dropLast(1)
        },
        footer = {
            if (allowRecovery && store.current.recoveryHash != null) {
                TextButton(onClick = { recovering = true }, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.lock_forgot), color = HirzTheme.colors.accentText)
                }
            }
        },
    )
}

@Composable
private fun RecoveryFlow(
    store: HirzStore,
    header: @Composable () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    var input by remember { mutableStateOf("") }
    var accepted by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    if (accepted) {
        NewPinFlow(
            header = header,
            modifier = modifier,
            onChosen = {
                if (store.resetPinAfterRecovery(it)) onDone()
            },
        )
        return
    }
    BackHandler(onBack = onCancel)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        header()
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.recovery_enter_title), style = MaterialTheme.typography.titleLarge, color = HirzTheme.colors.text)
        Text(
            stringResource(R.string.recovery_enter_body),
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it.take(20)
                error = null
            },
            label = { Text(stringResource(R.string.recovery_field)) },
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Center),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        HirzButton(
            stringResource(R.string.recovery_verify),
            enabled = input.isNotBlank(),
            onClick = {
                if (store.verifyRecoveryCode(input)) {
                    accepted = true
                } else {
                    val wait = store.lockoutRemainingMs()
                    error = if (wait > 0) {
                        context.getString(R.string.lock_locked_out, ((wait + 999) / 1000).toString())
                    } else {
                        context.getString(R.string.recovery_wrong)
                    }
                }
            },
        )
        TextButton(onClick = onCancel) { Text(stringResource(R.string.lock_use_pin), color = HirzTheme.colors.accentText) }
    }
}
