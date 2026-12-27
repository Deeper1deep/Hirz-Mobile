package com.deeper.hirz.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.ui.Access
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.auth.NewPinFlow
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.rememberAccessRequest
import com.deeper.hirz.ui.theme.HirzTheme

/** The order of first run. One permission per step, each explained before it is asked. */
fun onboardingAccess(): List<Access> = Access.entries.filter { it != Access.POST_NOTIFICATIONS || Build.VERSION.SDK_INT >= 33 }

private const val STEP_WELCOME = 0
private const val STEP_PIN = 1
private const val STEP_RECOVERY = 2
private const val STEP_FIRST_ACCESS = 3

@Composable
fun OnboardingScreen(modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val accesses = remember { onboardingAccess() }
    val appsStep = STEP_FIRST_ACCESS + accesses.size
    val finishStep = appsStep + 1
    var step by remember {
        val saved = AppPrefs.onboardingStep(context) ?: STEP_WELCOME
        // Never resume past the code if none was stored.
        mutableIntStateOf(if (store.hasPin()) saved.coerceIn(STEP_RECOVERY, finishStep) else saved.coerceIn(STEP_WELCOME, STEP_PIN))
    }

    fun go(next: Int) {
        step = next
        AppPrefs.setOnboardingStep(context, next)
    }

    fun finish() {
        AppPrefs.setOnboardingStep(context, AppPrefs.DONE)
        onDone()
    }

    BackHandler(enabled = step == STEP_PIN) { go(STEP_WELCOME) }
    BackHandler(enabled = step > STEP_FIRST_ACCESS) { go(step - 1) }

    val progress: @Composable () -> Unit = {
        LinearProgressIndicator(
            progress = { step / finishStep.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 8.dp),
        )
    }

    when {
        step == STEP_WELCOME -> HirzPage(
            title = null,
            modifier = modifier,
            bottom = { HirzButton(stringResource(R.string.onboarding_start), { go(STEP_PIN) }) },
        ) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(16.dp))
                Icon(painterResource(R.drawable.ic_hirz_mark), null, tint = Color.Unspecified, modifier = Modifier.size(112.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, color = HirzTheme.colors.text)
                Text(
                    stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = HirzTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            HirzCard {
                HirzRow(title = stringResource(R.string.onboarding_lock), icon = R.drawable.ic_lock, tone = Tone.ACCENT)
                HirzRow(title = stringResource(R.string.onboarding_trust), icon = R.drawable.ic_wifi, tone = Tone.ACCENT)
                HirzRow(title = stringResource(R.string.onboarding_notifications), icon = R.drawable.ic_bell, tone = Tone.ACCENT)
                HirzRow(title = stringResource(R.string.onboarding_offline), icon = R.drawable.ic_shield, tone = Tone.ACCENT)
            }
        }

        step == STEP_PIN -> HirzPage(title = null, modifier = modifier, scroll = false) {
            progress()
            NewPinFlow(
                header = { HirzIcon(R.drawable.ic_key, Tone.ACCENT, 56.dp) },
                onChosen = {
                    store.setPin(it)
                    Session.unlock()
                    go(STEP_RECOVERY)
                },
            )
        }

        step == STEP_RECOVERY -> {
            // Generated here and held only on screen; only its hash is stored.
            var code by remember { mutableStateOf<String?>(null) }
            androidx.compose.runtime.LaunchedEffect(Unit) { code = store.createRecoveryCode() }
            var saved by remember { mutableStateOf(false) }
            HirzPage(
                title = stringResource(R.string.recovery_title),
                modifier = modifier,
                bottom = { HirzButton(stringResource(R.string.next), { go(STEP_FIRST_ACCESS) }, enabled = saved) },
            ) {
                progress()
                HirzBanner(stringResource(R.string.recovery_explain))
                code?.let { RecoveryCodeCard(it) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = saved, role = Role.Checkbox) { saved = it }
                        .padding(horizontal = PageGutter, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = saved, onCheckedChange = null)
                    Text(
                        stringResource(R.string.recovery_confirm),
                        style = MaterialTheme.typography.bodyLarge,
                        color = HirzTheme.colors.text,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }

        step < appsStep -> {
            val access = accesses[step - STEP_FIRST_ACCESS]
            var tick by remember { mutableIntStateOf(0) }
            val request = rememberAccessRequest { tick++ }
            val resumed = rememberOnResume { System.nanoTime() }
            val granted = remember(step, tick, resumed) { access.granted(context) }
            HirzPage(
                title = stringResource(access.title),
                subtitle = stringResource(R.string.onboarding_step, step - STEP_FIRST_ACCESS + 1, accesses.size),
                modifier = modifier,
                bottom = {
                    Column {
                        if (granted) {
                            HirzButton(stringResource(R.string.next), { go(step + 1) })
                        } else {
                            HirzButton(stringResource(R.string.action_allow), { request(access) })
                            TextButton(onClick = { go(step + 1) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text(stringResource(R.string.later), color = HirzTheme.colors.textSecondary)
                            }
                        }
                    }
                },
            ) {
                progress()
                HirzCard {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        HirzIcon(access.icon, if (granted) Tone.SUCCESS else Tone.ACCENT, 72.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(access.why), style = MaterialTheme.typography.bodyLarge, color = HirzTheme.colors.text, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(12.dp))
                        StatusBadge(
                            stringResource(if (granted) R.string.state_verified else R.string.state_off),
                            if (granted) Tone.SUCCESS else Tone.WARNING,
                        )
                    }
                }
                if (!granted) HirzBanner(stringResource(access.recovery), title = stringResource(R.string.help_show))
            }
        }

        step == appsStep -> AddAppsScreenWithSkip(modifier, onNext = { go(finishStep) })

        else -> {
            val count = store.observe().lockedApps.size
            val running = rememberOnResume { Access.ACCESSIBILITY.granted(context) }
            HirzPage(
                title = null,
                modifier = modifier,
                bottom = { HirzButton(stringResource(R.string.onboarding_finish), ::finish) },
            ) {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(40.dp))
                    HirzIcon(if (running) R.drawable.ic_check else R.drawable.ic_warning, if (running) Tone.SUCCESS else Tone.WARNING, 96.dp)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(if (running) R.string.onboarding_done_title else R.string.onboarding_incomplete_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = HirzTheme.colors.text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        if (running) pluralStringResource(R.plurals.apps_protected, count, count) else stringResource(R.string.status_off_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = HirzTheme.colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAppsScreenWithSkip(modifier: Modifier, onNext: () -> Unit) {
    androidx.compose.foundation.layout.Box(modifier) {
        AddAppsScreen(onDone = onNext)
        TextButton(onClick = onNext, modifier = Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 8.dp)) {
            Text(stringResource(R.string.later), color = HirzTheme.colors.accentText)
        }
    }
}
