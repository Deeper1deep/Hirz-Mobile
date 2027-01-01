package com.deeper.hirz.ui.screens

import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deeper.hirz.BuildConfig
import com.deeper.hirz.R
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.system.UpdateChecker
import com.deeper.hirz.system.UpdateStage
import com.deeper.hirz.system.Updater
import com.deeper.hirz.system.UpdateStatus
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.LanguageMode
import com.deeper.hirz.ui.ThemeMode
import com.deeper.hirz.ui.auth.NewPinFlow
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.ConfirmDialog
import com.deeper.hirz.ui.components.EmptyState
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.RadioRow
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.ToggleRow
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.findActivity
import com.deeper.hirz.ui.formatDay
import com.deeper.hirz.ui.formatTime
import com.deeper.hirz.ui.theme.HirzTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

// Zero is "immediately": the guard treats a grace that has already expired as no grace at
// all, so the lock comes back the moment he leaves the app.
internal val graceOptions = listOf(0, 15, 30, 60, 120, 300)

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun languageLabel(mode: LanguageMode) = when (mode) {
    LanguageMode.ARABIC -> R.string.language_arabic
    LanguageMode.ENGLISH -> R.string.language_english
    LanguageMode.SYSTEM -> R.string.language_system
}

internal fun graceLabel(context: Context, seconds: Int): String = when {
    seconds <= 0 -> context.getString(R.string.grace_immediately)
    seconds < 60 -> context.resources.getQuantityString(R.plurals.seconds, seconds, seconds)
    else -> context.resources.getQuantityString(R.plurals.minutes, seconds / 60, seconds / 60)
}

private fun decoyCountLabel(context: Context, count: Int): String =
    context.resources.getQuantityString(R.plurals.decoy_times, count, count)

@Composable
internal fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option -> RadioRow(label(option), option == selected) { onPick(option) } }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private enum class Picker { THEME, LANGUAGE, GRACE, DECOY_COUNT, DECOY_IDLE }

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    val theme by AppPrefs.theme(context).collectAsStateWithLifecycle()
    var language by remember { mutableStateOf(AppPrefs.language(context)) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }

    HirzPage(title = stringResource(R.string.nav_settings), modifier = modifier) {
        SectionTitle(stringResource(R.string.settings_appearance))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.settings_theme),
                subtitle = stringResource(themeLabel(theme ?: ThemeMode.SYSTEM)),
                icon = R.drawable.ic_settings,
                onClick = { picker = Picker.THEME },
            )
            HirzRow(
                title = stringResource(R.string.settings_language),
                subtitle = stringResource(languageLabel(language)),
                icon = R.drawable.ic_info,
                onClick = { picker = Picker.LANGUAGE },
            )
            HirzRow(
                title = stringResource(R.string.lockstyle_title),
                subtitle = stringResource(AppPrefs.lockTheme(context).title),
                icon = R.drawable.ic_key,
                onClick = { onNavigate("looks") },
            )
        }
        SectionTitle(stringResource(R.string.settings_authentication))
        HirzCard {
            HirzRow(title = stringResource(R.string.lockcode_title), icon = R.drawable.ic_key, onClick = { onNavigate("lockcode") })
            HirzRow(
                title = stringResource(R.string.recovery_title),
                subtitle = stringResource(if (state.recoveryHash != null) R.string.recovery_set else R.string.recovery_unset),
                icon = R.drawable.ic_shield,
                tone = if (state.recoveryHash != null) Tone.NEUTRAL else Tone.WARNING,
                onClick = { onNavigate("recovery") },
            )
            ToggleRow(
                stringResource(R.string.decoy_title),
                state.decoyEnabled,
                { store.setDecoyEnabled(it) },
                subtitle = stringResource(R.string.decoy_body),
                icon = R.drawable.ic_hidden,
            )
            if (state.decoyEnabled) {
                HirzRow(
                    title = stringResource(R.string.decoy_count_title),
                    subtitle = decoyCountLabel(context, state.decoyCount),
                    icon = R.drawable.ic_key,
                    onClick = { picker = Picker.DECOY_COUNT },
                )
                HirzRow(
                    title = stringResource(R.string.decoy_idle_title),
                    subtitle = graceLabel(context, state.decoyIdleSeconds),
                    icon = R.drawable.ic_clock,
                    onClick = { picker = Picker.DECOY_IDLE },
                )
            }
            HirzRow(
                title = stringResource(R.string.grace_title),
                subtitle = graceLabel(context, state.autoLockSeconds),
                icon = R.drawable.ic_clock,
                onClick = { picker = Picker.GRACE },
            )
            HirzRow(
                title = stringResource(R.string.biometric_title),
                subtitle = stringResource(R.string.biometric_body),
                icon = R.drawable.ic_fingerprint,
            )
            HirzRow(title = stringResource(R.string.protection_title), icon = R.drawable.ic_shield, onClick = { onNavigate("protection") })
        }
        SectionTitle(stringResource(R.string.security_privacy))
        HirzCard {
            ToggleRow(
                stringResource(R.string.dead_mode_title),
                state.deadMode,
                { store.setDeadMode(it) },
                subtitle = stringResource(R.string.dead_mode_body),
                icon = R.drawable.ic_warning,
            )
            HirzRow(title = stringResource(R.string.notifications_title), icon = R.drawable.ic_bell, onClick = { onNavigate("notifications") })
            HirzRow(title = stringResource(R.string.hidden_title), icon = R.drawable.ic_hidden, onClick = { onNavigate("hidden") })
            HirzRow(title = stringResource(R.string.activity_title), icon = R.drawable.ic_history, onClick = { onNavigate("activity") })
            HirzRow(title = stringResource(R.string.nav_security), icon = R.drawable.ic_shield, onClick = { onNavigate("security") })
        }
        SectionTitle(stringResource(R.string.settings_app))
        HirzCard {
            HirzRow(title = stringResource(R.string.updates_title), icon = R.drawable.ic_download, onClick = { onNavigate("updates") })
            HirzRow(title = stringResource(R.string.about_title), icon = R.drawable.ic_info, onClick = { onNavigate("about") })
        }
    }

    when (picker) {
        Picker.THEME -> ChoiceDialog(
            stringResource(R.string.settings_theme),
            ThemeMode.entries,
            theme ?: ThemeMode.SYSTEM,
            { stringResource(themeLabel(it)) },
            onPick = { AppPrefs.setTheme(context, it); picker = null },
            onDismiss = { picker = null },
        )
        Picker.LANGUAGE -> ChoiceDialog(
            stringResource(R.string.settings_language),
            LanguageMode.entries,
            language,
            { stringResource(languageLabel(it)) },
            onPick = {
                picker = null
                if (it != language) {
                    AppPrefs.setLanguage(context, it)
                    language = it
                    context.findActivity()?.recreate()
                }
            },
            onDismiss = { picker = null },
        )
        Picker.GRACE -> ChoiceDialog(
            stringResource(R.string.grace_title),
            graceOptions,
            state.autoLockSeconds,
            { graceLabel(context, it) },
            onPick = { store.setAutoLockSeconds(it); picker = null },
            onDismiss = { picker = null },
        )
        Picker.DECOY_COUNT -> ChoiceDialog(
            stringResource(R.string.decoy_count_title),
            HirzState.DECOY_COUNTS,
            state.decoyCount,
            { decoyCountLabel(context, it) },
            onPick = { store.setDecoyCount(it); picker = null },
            onDismiss = { picker = null },
        )
        Picker.DECOY_IDLE -> ChoiceDialog(
            stringResource(R.string.decoy_idle_title),
            HirzState.DECOY_IDLE_SECONDS,
            state.decoyIdleSeconds,
            { graceLabel(context, it) },
            onPick = { store.setDecoyIdleSeconds(it); picker = null },
            onDismiss = { picker = null },
        )
        null -> Unit
    }
}

@Composable
private fun PinHeaderIcon() {
    HirzIcon(R.drawable.ic_key, Tone.ACCENT, 64.dp)
}

/** Change the code: prove the current one, then choose the new one twice. */
@Composable
fun LockCodeScreen(modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val store = rememberStore()
    var verified by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var dropped by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clash = stringResource(R.string.code_clash)

    if (dropped) {
        AlertDialog(
            onDismissRequest = onDone,
            title = { Text(stringResource(R.string.duress_title)) },
            text = { Text(stringResource(R.string.duress_dropped)) },
            confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.ok)) } },
        )
    }

    HirzPage(title = null, modifier = modifier, onBack = onDone, scroll = false) {
        if (!verified) {
            VerifyPin(
                store = store,
                header = { PinHeaderIcon() },
                title = stringResource(R.string.lockcode_current),
                onVerified = { verified = true },
                biometric = false,
                allowRecovery = false,
            )
        } else {
            NewPinFlow(
                header = { PinHeaderIcon() },
                problem = problem,
                onTyping = { problem = null },
                onChosen = { pin ->
                    val state = store.current
                    val hadDuress = state.duressHash != null
                    fun done(saved: Boolean) {
                        when {
                            !saved -> problem = clash
                            // Say it now: the duress code stopped working with the old code.
                            hadDuress -> dropped = true
                            else -> onDone()
                        }
                    }
                    if (state.guestPinHash == null && state.duressHash == null) {
                        done(store.setPin(pin))
                    } else {
                        // Comparing with the other codes takes a moment: keep it off the screen's thread.
                        scope.launch { done(withContext(Dispatchers.Default) { store.setPin(pin) }) }
                    }
                },
            )
        }
    }
}

/** Shows a new recovery code once. */
@Composable
fun RecoveryCodeCard(code: String) {
    HirzCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                code,
                style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Ltr),
                color = HirzTheme.colors.accentText,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.recovery_once),
                style = MaterialTheme.typography.bodySmall,
                color = HirzTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * The code is typed back before Hirz treats it as saved, which proves that what was
 * written down is what unlocks. [onConfirmed] receives whether the two match.
 */
@Composable
fun RecoveryConfirmField(store: HirzStore, code: String, onConfirmed: (Boolean) -> Unit) {
    var typed by rememberSaveable(code) { mutableStateOf("") }
    val matches = store.sameRecoveryCode(typed, code)
    OutlinedTextField(
        value = typed,
        onValueChange = {
            typed = it.take(20)
            onConfirmed(store.sameRecoveryCode(typed, code))
        },
        label = { Text(stringResource(R.string.recovery_type_back)) },
        supportingText = {
            Text(stringResource(if (matches) R.string.recovery_matches else R.string.recovery_type_back_hint))
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 8.dp).testTag("recovery-type-back"),
    )
}

@Composable
fun RecoveryScreen(modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val store = rememberStore()
    val state = store.observe()
    var verified by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }

    HirzPage(
        title = if (verified) stringResource(R.string.recovery_title) else null,
        modifier = modifier,
        onBack = onDone,
        scroll = verified,
    ) {
        if (!verified) {
            // A recovery code can reset the lock, so creating one needs the current code.
            VerifyPin(
                store = store,
                header = { PinHeaderIcon() },
                title = stringResource(R.string.lockcode_current),
                onVerified = { verified = true },
                biometric = false,
                allowRecovery = false,
            )
        } else {
            HirzBanner(stringResource(R.string.recovery_explain))
            val shown = code
            if (shown != null) {
                var confirmed by remember(shown) { mutableStateOf(false) }
                RecoveryCodeCard(shown)
                HirzBanner(stringResource(R.string.recovery_how))
                RecoveryConfirmField(store, shown) { confirmed = it }
                HirzButton(
                    stringResource(R.string.recovery_saved),
                    onDone,
                    Modifier.padding(horizontal = PageGutter, vertical = 8.dp),
                    enabled = confirmed,
                )
            } else {
                if (state.recoveryHash != null) HirzBanner(stringResource(R.string.recovery_replace), tone = Tone.WARNING)
                HirzButton(
                    stringResource(R.string.recovery_create),
                    { code = store.createRecoveryCode() },
                    Modifier.padding(horizontal = PageGutter, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun ActivityScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var confirm by remember { mutableStateOf(false) }

    HirzPage(
        title = stringResource(R.string.activity_title),
        subtitle = stringResource(R.string.activity_subtitle),
        modifier = modifier,
        onBack = onBack,
        scroll = false,
        bottom = if (state.activity.isEmpty()) {
            null
        } else {
            { HirzOutlineButton(stringResource(R.string.activity_clear), { confirm = true }) }
        },
    ) {
        if (state.activity.isEmpty()) {
            EmptyState(R.drawable.ic_history, stringResource(R.string.activity_empty_title), stringResource(R.string.activity_empty_body))
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                // No key: two events can share a millisecond, and a duplicate key would crash.
                items(state.activity) { entry ->
                    val label = remember(entry.packageName) { entry.packageName?.let { appLabel(context, it) } }
                    HirzRow(
                        title = stringResource(eventTitle(entry.kind)),
                        subtitle = listOfNotNull(label, formatDay(entry.at), formatTime(context, entry.at)).joinToString(" · "),
                        leading = entry.packageName?.let { name -> { AppIcon(name, 40.dp) } },
                        trailing = { HirzIcon(eventIcon(entry.kind), eventTone(entry.kind), 32.dp) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
    if (confirm) {
        ConfirmDialog(
            stringResource(R.string.activity_clear),
            stringResource(R.string.activity_clear_body),
            stringResource(R.string.clear),
            onConfirm = { store.clearActivity(); confirm = false },
            onDismiss = { confirm = false },
        )
    }
}

/**
 * The update check, and for a newer release the download, the checks on it and the
 * hand-over to Android's installer (see [UpdateSection]).
 */
@Composable
fun UpdatesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    initial: UpdateStatus = UpdateStatus(),
) {
    val context = LocalContext.current
    val version = BuildConfig.VERSION_NAME
    var status by remember { mutableStateOf(Updater.release?.takeIf { Updater.busy || Updater.stage.value != UpdateStage.Idle } ?: initial) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val newer = status.checked && UpdateChecker.isNewer(status.latestVersion, version)

    HirzPage(title = stringResource(R.string.updates_title), modifier = modifier, onBack = onBack) {
        HirzCard {
            HirzRow(title = stringResource(R.string.updates_installed), subtitle = version, icon = R.drawable.ic_info)
            if (status.checked) {
                HirzRow(
                    title = stringResource(R.string.updates_latest),
                    subtitle = status.latestVersion ?: stringResource(R.string.updates_none),
                    icon = R.drawable.ic_download,
                    tone = if (newer) Tone.ACCENT else Tone.NEUTRAL,
                )
            }
            if (checking) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            }
        }
        if (status.failed) {
            HirzBanner(
                stringResource(if (status.offline) R.string.update_no_network else R.string.updates_failed),
                tone = Tone.DANGER,
            )
        }
        if (status.checked && !newer) HirzBanner(stringResource(R.string.updates_current), tone = Tone.SUCCESS)
        if (newer) {
            status.notes?.let {
                SectionTitle(stringResource(R.string.updates_notes))
                HirzCard {
                    // Release notes may be in either language: lay them out by their own direction.
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                        color = HirzTheme.colors.text,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                }
            }
            UpdateSection(status)
        }
        val check = {
            scope.launch {
                checking = true
                status = UpdateStatus()
                status = UpdateChecker.check(version)
                if (status.checked) {
                    if (UpdateChecker.isNewer(status.latestVersion, version)) Updater.restore(context, status)
                    else Updater.clear(context)
                }
                checking = false
            }
            Unit
        }
        val label = stringResource(
            when {
                checking -> R.string.updates_checking
                status.failed -> R.string.retry
                else -> R.string.updates_check
            },
        )
        HirzOutlineButton(label, { if (!checking) check() }, Modifier.padding(horizontal = PageGutter, vertical = 8.dp))
        HirzBanner(stringResource(R.string.updates_network))
    }
}

@Composable
fun AboutScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    HirzPage(title = null, modifier = modifier, onBack = onBack) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_hirz_mark), null, tint = Color.Unspecified, modifier = Modifier.size(96.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = HirzTheme.colors.text)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = HirzTheme.colors.textSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelMedium, color = HirzTheme.colors.textSecondary)
        }
        // The developer, by hand and not by any network call: the row hands the link to
        // Telegram or to a browser and does nothing else.
        val context = LocalContext.current
        HirzRow(
            title = stringResource(R.string.about_developer),
            subtitle = stringResource(R.string.about_developer_handle),
            icon = R.drawable.ic_info,
            onClick = { openDeveloper(context) },
        )
        HirzBanner(stringResource(R.string.about_privacy), title = stringResource(R.string.security_privacy))
        HirzBanner(stringResource(R.string.limits_body), title = stringResource(R.string.limits_title))
        HirzBanner(stringResource(R.string.about_licences))
    }
}

/** Hands the developer's link to Telegram or a browser. No network of our own. */
private fun openDeveloper(context: Context) {
    val url = context.getString(R.string.about_developer_link)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
