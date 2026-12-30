package com.deeper.hirz.ui.auth

import com.deeper.hirz.ui.theme.DesignStyle
import com.deeper.hirz.ui.theme.LocalDesignStyle
import com.deeper.hirz.ui.components.sealWatermark
import com.deeper.hirz.ui.components.litRim
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.deeper.hirz.ui.components.overPhoto
import com.deeper.hirz.ui.components.softShade
import com.deeper.hirz.ui.theme.HirzDarkColors
import androidx.compose.foundation.background
import com.deeper.hirz.ui.theme.LocalLockLook
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.rememberUpdatedState
import android.app.Activity
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.data.PinResult
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.components.CodeLine
import com.deeper.hirz.ui.components.cleanCode
import com.deeper.hirz.system.Fingerprint
import com.deeper.hirz.ui.theme.Corner
import com.deeper.hirz.ui.theme.HirzTheme
import kotlinx.coroutines.delay

/**
 * The one layout behind every code screen: who is asking, the compose line, and the pad.
 * It scrolls on short screens, so no key is ever pushed out of reach. With the keyboard
 * up the pad steps away, because the keyboard has its own digits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinLayout(
    header: @Composable () -> Unit,
    title: String,
    message: String,
    code: String,
    error: Boolean,
    onCode: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    footer: @Composable () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    // Only the line's own keyboard moves the pad away, and closing it brings the pad back.
    val typing = focused && WindowInsets.isImeVisible
    val bold = LocalDesignStyle.current == DesignStyle.BOLD
    val page = if (bold && !LocalLockLook.current.overPhoto) Modifier.sealWatermark() else Modifier
    BoxWithConstraints(modifier.fillMaxSize().then(page).imePadding()) {
        val compact = maxHeight < 700.dp
        val height = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(if (typing) 8.dp else if (compact) 20.dp else 56.dp))
                if (!typing) {
                    header()
                    Spacer(Modifier.height(16.dp))
                }
                val look = LocalLockLook.current
                // Over a photo, a soft shade sits behind the words only. Some themes have a panel otherwise.
                val behind = when {
                    look.overPhoto -> Modifier.padding(horizontal = 32.dp).softShade(look.shade).padding(vertical = 4.dp)
                    look.theme.panel -> Modifier.padding(horizontal = 24.dp)
                        .clip(Corner.card)
                        .background(HirzTheme.colors.surface.copy(alpha = 0.92f))
                        .padding(vertical = 4.dp)
                    else -> Modifier
                }
                Column(behind, horizontalAlignment = Alignment.CenterHorizontally) {
                    val heading = if (bold) {
                        MaterialTheme.typography.headlineLarge
                    } else if (look.theme.largeTitle) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    }
                    val body = MaterialTheme.typography.bodyMedium
                    Text(
                        title,
                        style = if (look.overPhoto) heading.overPhoto() else heading,
                        color = if (look.overPhoto) Color.White else HirzTheme.colors.text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = if (look.overPhoto) 12.dp else 24.dp),
                    )
                    if (bold) {
                        Box(
                            Modifier.padding(vertical = 6.dp).size(width = 40.dp, height = 3.dp)
                                .clip(CircleShape).background(HirzTheme.colors.accent),
                        )
                    }
                    Text(
                        message,
                        style = if (look.overPhoto) body.overPhoto() else body,
                        color = when {
                            look.overPhoto -> if (error) Color(0xFFFF9AA0) else Color.White
                            error -> HirzTheme.colors.danger
                            else -> HirzTheme.colors.textSecondary
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = if (look.overPhoto) 12.dp else 32.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            val colors = HirzTheme.colors
            val tray = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
            val under = if (bold && !LocalLockLook.current.overPhoto && !typing) {
                Modifier.fillMaxWidth().shadow(24.dp, tray).clip(tray)
                    .background(Brush.verticalGradient(listOf(lerp(colors.surface, colors.surfaceHigh, 0.5f), colors.surface)))
                    .border(1.dp, litRim(colors.isDark), tray)
            } else {
                Modifier.fillMaxWidth()
            }
            Column(under, horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
                CodeLine(code, onCode, onDone, Modifier.padding(horizontal = 16.dp), enabled, onFocus = { focused = it })
                if (typing) {
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
                    PinPad(
                        onDigit = { onCode(cleanCode(code + it)) },
                        onDelete = { onCode(code.dropLast(1)) },
                        enabled = enabled,
                        onBiometric = onBiometric,
                        keySize = if (compact) 60.dp else 76.dp,
                    )
                    if (LocalLockLook.current.overPhoto) {
                        Column(
                            Modifier.softShade(LocalLockLook.current.shade),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            HirzTheme(darkTheme = true, palette = HirzDarkColors) { footer() }
                        }
                    } else {
                        footer()
                    }
                    Spacer(Modifier.height(if (compact) 8.dp else 32.dp))
                }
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
    title: String? = null,
    /** Why the last choice was turned down, shown until the next key. */
    problem: String? = null,
    onTyping: () -> Unit = {},
) {
    var first by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    var short by remember { mutableStateOf(false) }

    BackHandler(enabled = first != null) {
        first = null
        entered = ""
    }
    PinLayout(
        header = header,
        title = if (first == null) title ?: stringResource(R.string.pin_setup_title) else stringResource(R.string.pin_confirm_title),
        message = problem ?: stringResource(
            when {
                short -> R.string.code_short
                mismatch -> R.string.pin_mismatch
                first == null -> R.string.pin_setup_body
                else -> R.string.pin_confirm_body
            },
        ),
        code = entered,
        error = short || mismatch || problem != null,
        modifier = modifier,
        onCode = {
            mismatch = false
            short = false
            onTyping()
            entered = it
        },
        onDone = {
            val chosen = first
            when {
                entered.isEmpty() -> Unit
                entered.length < HirzState.MIN_CODE -> short = true
                chosen == null -> {
                    first = entered
                    entered = ""
                }
                chosen == entered -> {
                    first = null
                    entered = ""
                    onChosen(chosen)
                }
                else -> {
                    first = null
                    entered = ""
                    mismatch = true
                }
            }
        },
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
    onDuress: () -> Unit = {},
    // Asks for the finger by itself, as the phone's own lock screen does.
    autoBiometric: Boolean = false,
) {
    val activity = LocalContext.current as? Activity
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var lockedFor by remember { mutableLongStateOf(store.lockoutRemainingMs()) }
    var recovering by remember { mutableStateOf(false) }
    var prompting by remember { mutableStateOf<CancellationSignal?>(null) }
    // A prompt left open goes away with the screen that asked for it.
    DisposableEffect(Unit) { onDispose { prompting?.cancel() } }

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

    val sensor = biometric && activity != null && Fingerprint.available(activity)

    fun askFingerprint() {
        // When not allowed nothing happens at all.
        if (activity == null || !fingerprintAllowed()) return
        prompting?.cancel()
        val cancel = CancellationSignal()
        prompting = cancel
        Fingerprint.prompt(activity, cancel) { if (fingerprintAllowed()) onVerified() }
    }

    // Once each time the screen comes into view. Turning the prompt down is not such a time,
    // so it does not come back until the next wrong code.
    if (autoBiometric && sensor) {
        val owner = LocalLifecycleOwner.current
        val ask by rememberUpdatedState(::askFingerprint)
        DisposableEffect(owner) {
            var due = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> due = true
                    Lifecycle.Event.ON_RESUME -> if (due) {
                        due = false
                        ask()
                    }
                    Lifecycle.Event.ON_STOP -> prompting?.cancel()
                    else -> Unit
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
    }

    fun showWrong() {
        wrong = true
        lockedFor = store.lockoutRemainingMs()
        if (autoBiometric && sensor) askFingerprint()
    }

    PinLayout(
        header = header,
        title = title,
        message = when {
            lockedFor > 0 -> stringResource(R.string.lock_locked_out, ((lockedFor + 999) / 1000).toString())
            wrong -> stringResource(R.string.lock_wrong_pin)
            else -> stringResource(R.string.lock_enter_pin)
        },
        code = entered,
        error = wrong || lockedFor > 0,
        enabled = lockedFor == 0L,
        modifier = modifier,
        onBiometric = if (sensor) {
            {
                onInput()
                // When not allowed the key stays as it is and does nothing beyond its own tap feedback.
                askFingerprint()
            }
        } else {
            null
        },
        onCode = {
            onInput()
            wrong = false
            lockedFor = store.lockoutRemainingMs()
            if (lockedFor == 0L) entered = it
        },
        onDone = done@{
            onInput()
            lockedFor = store.lockoutRemainingMs()
            val typed = entered
            if (lockedFor > 0 || typed.isEmpty()) return@done
            entered = ""
            // Too short to be any code: said so without spending an attempt.
            if (typed.length < HirzState.MIN_CODE) {
                showWrong()
                return@done
            }
            val result = check(typed)
            when {
                result == PinResult.ACCEPTED -> onVerified()
                result == PinResult.GUEST && onGuest() -> Unit
                else -> {
                    if (result == PinResult.DURESS) onDuress()
                    showWrong()
                    if (result == PinResult.REJECTED) onRefused()
                }
            }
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
