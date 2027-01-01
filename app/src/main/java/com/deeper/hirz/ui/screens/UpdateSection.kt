package com.deeper.hirz.ui.screens

import android.app.Activity
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.system.InstallNotice
import com.deeper.hirz.system.UpdateProblem
import com.deeper.hirz.system.UpdateStage
import com.deeper.hirz.system.UpdateStatus
import com.deeper.hirz.system.Updater
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.components.ConfirmDialog
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.theme.HirzTheme
import kotlinx.coroutines.launch

/** Download, check and install, for a release that is newer than this one. */
@Composable
internal fun UpdateSection(status: UpdateStatus) {
    val context = LocalContext.current
    val stage by Updater.stage.collectAsState()
    val scope = rememberCoroutineScope()
    var explaining by rememberSaveable { mutableStateOf(false) }
    val button = Modifier.padding(horizontal = PageGutter, vertical = 8.dp)

    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // A finished self-update ends this process, so coming back without OK means it did not happen.
        if (result.resultCode != Activity.RESULT_OK) Updater.note(InstallNotice.REFUSED)
    }
    val install: () -> Unit = {
        scope.launch {
            val intent = Updater.prepareInstall(context) ?: return@launch
            Session.beginSystemTrip()
            if (runCatching { installer.launch(intent) }.isFailure) Updater.note(InstallNotice.REFUSED)
        }
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Updater.mayInstall(context)) install() else Updater.note(InstallNotice.NOT_ALLOWED)
    }

    when (val now = stage) {
        UpdateStage.Idle, is UpdateStage.Failed -> {
            if (now is UpdateStage.Failed) Problem(now)
            if (status.apkUrl == null) {
                HirzBanner(stringResource(R.string.update_no_apk))
            } else {
                HirzButton(
                    stringResource(if (now is UpdateStage.Failed) R.string.update_download_again else R.string.update_download),
                    { Updater.download(context, status) },
                    button,
                )
            }
        }
        is UpdateStage.Downloading -> {
            SectionTitle(stringResource(R.string.update_downloading))
            HirzCard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    if (now.total > 0) {
                        val fraction = (now.done.toFloat() / now.total).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                        Text(
                            stringResource(
                                R.string.update_progress,
                                Formatter.formatShortFileSize(context, now.done),
                                Formatter.formatShortFileSize(context, now.total),
                                (fraction * 100).toInt(),
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            color = HirzTheme.colors.text,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(Formatter.formatShortFileSize(context, now.done), color = HirzTheme.colors.text)
                    }
                }
            }
            HirzOutlineButton(stringResource(R.string.cancel), { Updater.cancel() }, button)
        }
        UpdateStage.Verifying -> HirzBanner(stringResource(R.string.update_verifying))
        is UpdateStage.Ready -> {
            when (now.notice) {
                InstallNotice.NOT_ALLOWED ->
                    HirzBanner(stringResource(R.string.update_not_allowed), tone = Tone.DANGER)
                InstallNotice.REFUSED ->
                    HirzBanner(stringResource(R.string.update_refused), tone = Tone.DANGER)
                null -> HirzBanner(stringResource(R.string.update_ready), tone = Tone.SUCCESS)
            }
            HirzButton(
                stringResource(R.string.update_install),
                { if (Updater.mayInstall(context)) install() else explaining = true },
                button,
            )
        }
    }

    if (explaining) {
        ConfirmDialog(
            stringResource(R.string.update_allow_title),
            stringResource(R.string.update_allow_body),
            stringResource(R.string.update_open_settings),
            onConfirm = {
                explaining = false
                Session.beginSystemTrip()
                if (runCatching { settings.launch(Updater.unknownSourcesSettings(context)) }.isFailure) {
                    Updater.note(InstallNotice.NOT_ALLOWED)
                }
            },
            onDismiss = {
                explaining = false
                Updater.note(InstallNotice.NOT_ALLOWED)
            },
            danger = false,
        )
    }
}

@Composable
private fun Problem(failed: UpdateStage.Failed) {
    val message = when (failed.problem) {
        UpdateProblem.NO_NETWORK -> R.string.update_no_network
        UpdateProblem.INTERRUPTED -> R.string.update_interrupted
        UpdateProblem.NO_SPACE -> R.string.update_no_space
        UpdateProblem.NO_CHECKSUM -> R.string.update_no_checksum
        UpdateProblem.CHECKSUM_MISMATCH -> R.string.update_bad_checksum
        UpdateProblem.CERTIFICATE_MISMATCH -> R.string.update_bad_certificate
        UpdateProblem.WRONG_APK -> R.string.update_wrong_apk
    }
    HirzBanner(stringResource(message), tone = Tone.DANGER)
    // Only after a failed check: the published value, for anyone who wants to look by hand.
    val checksum = failed.checksum ?: return
    SectionTitle(stringResource(R.string.updates_checksum))
    HirzCard {
        Text(
            checksum,
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
            color = HirzTheme.colors.textSecondary,
            modifier = Modifier.padding(16.dp),
        )
    }
}
