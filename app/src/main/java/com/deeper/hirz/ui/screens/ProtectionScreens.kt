package com.deeper.hirz.ui.screens

import android.content.ClipData
import android.content.Context
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.deeper.hirz.system.CrashGuard
import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.system.DuressQuiet
import com.deeper.hirz.system.IntruderCamera
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.auth.NewPinFlow
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.ui.components.ConfirmDialog
import com.deeper.hirz.ui.components.EmptyState
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.ToggleRow
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.theme.HirzTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Everything here is off until the owner turns it on. */
@Composable
fun ProtectionScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}, onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var choosing by remember { mutableStateOf(false) }
    var explainCamera by remember { mutableStateOf(false) }
    val resumed = rememberOnResume { System.nanoTime() }
    var tick by remember { mutableStateOf(0) }
    val camera = remember(resumed, tick) { IntruderCamera.hasPermission(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) store.setIntruderPhoto(true)
        tick++
    }
    fun attempts(count: Int) = context.resources.getQuantityString(R.plurals.wrong_attempts, count, count)

    HirzPage(title = stringResource(R.string.protection_title), modifier = modifier, onBack = onBack) {
        SectionTitle(stringResource(R.string.protection_codes))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.guest_title),
                subtitle = stringResource(if (state.guestPinHash != null) R.string.state_on else R.string.state_off),
                icon = R.drawable.ic_person,
                onClick = { onNavigate("guest") },
            )
            HirzRow(
                title = stringResource(R.string.duress_title),
                subtitle = stringResource(if (state.duressHash != null) R.string.state_on else R.string.state_off),
                icon = R.drawable.ic_warning,
                onClick = { onNavigate("duress") },
            )
        }
        SectionTitle(stringResource(R.string.protection_lock_screen))
        HirzCard {
            ToggleRow(
                stringResource(R.string.black_title),
                state.blackScreen,
                { store.setBlackScreen(it) },
                subtitle = stringResource(R.string.black_body),
                icon = R.drawable.ic_hidden,
            )
            if (state.blackScreen) {
                HirzRow(
                    title = stringResource(R.string.black_after_title),
                    subtitle = attempts(state.blackScreenAfter),
                    icon = R.drawable.ic_key,
                    onClick = { choosing = true },
                )
            }
            ToggleRow(
                stringResource(R.string.photo_title),
                state.intruderPhoto && camera,
                { on ->
                    if (on) explainCamera = true else store.setIntruderPhoto(false)
                },
                subtitle = stringResource(R.string.photo_body),
                icon = R.drawable.ic_person,
            )
            HirzRow(title = stringResource(R.string.photos_title), icon = R.drawable.ic_history, onClick = { onNavigate("photos") })
            ToggleRow(
                stringResource(R.string.face_down_title),
                state.faceDownLock,
                { store.setFaceDownLock(it) },
                subtitle = stringResource(R.string.face_down_body),
                icon = R.drawable.ic_fingerprint,
            )
        }
    }

    if (choosing) {
        ChoiceDialog(
            stringResource(R.string.black_after_title),
            HirzState.BLACK_AFTER,
            state.blackScreenAfter,
            { attempts(it) },
            onPick = { store.setBlackScreenAfter(it); choosing = false },
            onDismiss = { choosing = false },
        )
    }
    if (explainCamera) {
        ConfirmDialog(
            stringResource(R.string.photo_title),
            stringResource(R.string.photo_explain),
            stringResource(R.string.action_allow),
            onConfirm = {
                explainCamera = false
                if (IntruderCamera.hasPermission(context)) {
                    store.setIntruderPhoto(true)
                } else {
                    Session.beginSystemTrip()
                    ask.launch(Manifest.permission.CAMERA)
                }
            },
            onDismiss = { explainCamera = false },
            danger = false,
        )
    }
}

@Composable
fun GuestScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var changing by rememberSaveable { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val clash = stringResource(R.string.code_clash)

    if (changing) {
        HirzPage(title = null, modifier = modifier, onBack = { changing = false }, scroll = false) {
            NewPinFlow(
                header = { HirzIcon(R.drawable.ic_person, Tone.ACCENT, 64.dp) },
                title = stringResource(R.string.guest_code_title),
                problem = problem,
                onTyping = { problem = null },
                onChosen = { pin ->
                    scope.launch {
                        if (withContext(Dispatchers.Default) { store.setGuestPin(pin) }) changing = false else problem = clash
                    }
                },
            )
        }
        return
    }
    HirzPage(title = stringResource(R.string.guest_title), modifier = modifier, onBack = onBack) {
        HirzBanner(stringResource(R.string.guest_body))
        HirzCard {
            HirzRow(
                title = stringResource(if (state.guestPinHash == null) R.string.guest_set else R.string.guest_change),
                icon = R.drawable.ic_key,
                onClick = { changing = true },
            )
            if (state.guestPinHash != null) {
                HirzRow(title = stringResource(R.string.remove), icon = R.drawable.ic_hidden, onClick = { store.removeGuestPin() })
                HirzRow(
                    title = stringResource(R.string.guest_idle_title),
                    subtitle = graceLabel(context, state.guestIdleSeconds),
                    icon = R.drawable.ic_clock,
                    onClick = { choosing = true },
                )
            }
        }
        SectionTitle(stringResource(R.string.guest_apps))
        if (state.lockedApps.isEmpty()) {
            HirzBanner(stringResource(R.string.guest_no_apps))
        } else {
            val apps = remember(state.lockedApps) {
                state.lockedApps.map { it to appLabel(context, it) }.sortedBy { it.second.lowercase() }
            }
            HirzCard {
                apps.forEach { (packageName, label) ->
                    ToggleRow(label, packageName in state.guestApps, { store.setGuestApp(packageName, it) })
                }
            }
        }
    }
    if (choosing) {
        ChoiceDialog(
            stringResource(R.string.guest_idle_title),
            HirzState.GUEST_IDLE_SECONDS,
            state.guestIdleSeconds,
            { graceLabel(context, it) },
            onPick = { store.setGuestIdleSeconds(it); choosing = false },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
fun DuressScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var changing by rememberSaveable { mutableStateOf(false) }
    var waiting by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // The real code, typed again so the duress code can be compared with it. Never saved.
    var real by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val clash = stringResource(R.string.duress_refused)
    val resumed = rememberOnResume { System.nanoTime() }
    val access = remember(resumed) { DuressQuiet.allowed(context) }

    // Back from the system's settings: turn the option on only if access was given.
    LaunchedEffect(resumed) {
        if (waiting && DuressQuiet.allowed(context)) {
            store.setDuressQuiet(true)
            waiting = false
        }
    }

    if (changing) {
        val leave = {
            changing = false
            real = null
            problem = null
        }
        HirzPage(title = null, modifier = modifier, onBack = leave, scroll = false) {
            val known = real
            if (known == null) {
                var typed by remember { mutableStateOf("") }
                VerifyPin(
                    store = store,
                    header = { HirzIcon(R.drawable.ic_key, Tone.ACCENT, 64.dp) },
                    title = stringResource(R.string.duress_real_title),
                    onVerified = { real = typed },
                    biometric = false,
                    allowRecovery = false,
                    check = { typed = it; store.checkPin(it) },
                )
            } else {
                NewPinFlow(
                    header = { HirzIcon(R.drawable.ic_warning, Tone.ACCENT, 64.dp) },
                    title = stringResource(R.string.duress_code_title),
                    problem = problem,
                    onTyping = { problem = null },
                    onChosen = { code ->
                        scope.launch {
                            if (withContext(Dispatchers.Default) { store.setDuressCode(code, known) }) leave() else problem = clash
                        }
                    },
                )
            }
        }
        return
    }
    HirzPage(title = stringResource(R.string.duress_title), modifier = modifier, onBack = onBack) {
        HirzBanner(stringResource(R.string.duress_body))
        HirzBanner(stringResource(R.string.duress_how), tone = Tone.WARNING)
        if (state.duressDropped) HirzBanner(stringResource(R.string.duress_dropped), tone = Tone.WARNING)
        HirzCard {
            HirzRow(
                title = stringResource(if (state.duressHash == null) R.string.duress_set else R.string.duress_change),
                icon = R.drawable.ic_key,
                onClick = { changing = true },
            )
            if (state.duressHash != null) {
                HirzRow(title = stringResource(R.string.remove), icon = R.drawable.ic_hidden, onClick = { store.removeDuressCode() })
                ToggleRow(
                    stringResource(R.string.quiet_title),
                    state.duressQuiet && access,
                    { on ->
                        when {
                            !on -> store.setDuressQuiet(false)
                            DuressQuiet.allowed(context) -> store.setDuressQuiet(true)
                            else -> {
                                waiting = true
                                Session.openSystem(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                            }
                        }
                    },
                    subtitle = stringResource(R.string.quiet_body),
                    icon = R.drawable.ic_bell,
                )
            }
        }
    }
}

/** The photos taken after a wrong code. Only the owner removes them. */
@Composable
fun PhotosScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    var photos by remember { mutableStateOf(IntruderCamera.photos(context)) }
    var deleting by remember { mutableStateOf<File?>(null) }
    var failed by remember { mutableStateOf(IntruderCamera.logFile(context).exists()) }
    // A photo can arrive, or fail to, while this screen sits in the background.
    LifecycleResumeEffect(Unit) {
        photos = IntruderCamera.photos(context)
        failed = IntruderCamera.logFile(context).exists()
        onPauseOrDispose { }
    }

    HirzPage(title = stringResource(R.string.photos_title), modifier = modifier, onBack = onBack) {
        if (failed) {
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.photos_log_title),
                    subtitle = stringResource(R.string.photos_log_body),
                    icon = R.drawable.ic_warning,
                    tone = Tone.WARNING,
                    onClick = { shareCameraLog(context) },
                )
            }
        }
        if (photos.isEmpty()) {
            EmptyState(R.drawable.ic_person, stringResource(R.string.photos_empty_title), stringResource(R.string.photos_empty_body))
        }
        photos.forEach { file ->
            var bitmap by remember(file) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(file) {
                bitmap = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 4 })
                }
            }
            HirzCard {
                bitmap?.let {
                    Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                }
                Text(
                    "\u2066" + file.name.removeSuffix(".jpg").replace('_', ' ') + "\u2069",
                    color = HirzTheme.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = PageGutter, vertical = 8.dp),
                )
                TextButton(onClick = { deleting = file }) {
                    Text(stringResource(R.string.remove), color = HirzTheme.colors.danger)
                }
            }
        }
    }
    deleting?.let { file ->
        ConfirmDialog(
            stringResource(R.string.photos_delete_title),
            stringResource(R.string.photos_delete_body),
            stringResource(R.string.remove),
            onConfirm = {
                file.delete()
                photos = IntruderCamera.photos(context)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

private fun shareCameraLog(context: Context) {
    CrashGuard.run(context, "share camera log") {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", IntruderCamera.logFile(context))
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        Session.openSystem(context, Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
