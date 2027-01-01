package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.deeper.hirz.R
import com.deeper.hirz.system.CrashGuard
import com.deeper.hirz.system.Health
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.theme.HirzTheme

/** What is wrong with Hirz itself, if anything: a failure, or a service that is not connected. */
@Composable
internal fun ProblemBanners() {
    val context = LocalContext.current
    val disconnected = rememberOnResume { Health.Problem.SERVICE_DISCONNECTED in Health.problems(context) }
    if (disconnected) {
        HirzBanner(
            stringResource(R.string.health_disconnected),
            tone = Tone.WARNING,
            title = stringResource(R.string.health_title),
            action = stringResource(R.string.action_turn_on),
            onAction = { runCatching { context.startActivity(SystemAccess.accessibilitySettings(context)) } },
        )
    }
    var trouble by remember { mutableStateOf(CrashGuard.hasTrouble(context)) }
    if (trouble) {
        HirzBanner(
            stringResource(R.string.trouble_banner),
            tone = Tone.DANGER,
            title = stringResource(R.string.trouble_title),
            action = stringResource(R.string.trouble_share),
            onAction = {
                CrashGuard.shareLatest(context)?.let { runCatching { context.startActivity(it) } }
            },
        )
        TextButton(
            onClick = {
                CrashGuard.dismiss(context)
                trouble = false
            },
            modifier = Modifier.padding(horizontal = PageGutter),
        ) {
            Text(stringResource(R.string.trouble_dismiss), color = HirzTheme.colors.accentText)
        }
    }
}
