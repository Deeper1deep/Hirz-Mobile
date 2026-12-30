package com.deeper.hirz.ui.screens

import com.deeper.hirz.ui.theme.DesignStyle
import com.deeper.hirz.ui.theme.LocalDesignStyle
import com.deeper.hirz.ui.components.Seal
import com.deeper.hirz.ui.components.sealWatermark
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.Access
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzSurface
import com.deeper.hirz.ui.theme.Space
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.components.toneColor
import com.deeper.hirz.ui.formatDay
import com.deeper.hirz.ui.formatTime
import com.deeper.hirz.ui.theme.HirzTheme
import java.util.Calendar

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    val access = rememberOnResume { Access.entries.associateWith { it.granted(context) } }
    val running = access[Access.ACCESSIBILITY] == true
    val count = state.lockedApps.size
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    HirzPage(title = null, modifier = modifier) {
        Row(
            Modifier.padding(start = PageGutter, end = PageGutter, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (LocalDesignStyle.current == DesignStyle.BOLD) {
                Seal(48.dp) {
                    Icon(painterResource(R.drawable.ic_hirz_mark), null, tint = HirzTheme.colors.accentText, modifier = Modifier.size(30.dp))
                }
            } else {
                Icon(
                    painterResource(R.drawable.ic_hirz_mark),
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.Unspecified,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = HirzTheme.colors.text)
        }
        Column(Modifier.padding(horizontal = PageGutter, vertical = 8.dp)) {
            Text(
                stringResource(if (hour in 5..16) R.string.greeting_morning else R.string.greeting_evening),
                style = MaterialTheme.typography.headlineMedium,
                color = HirzTheme.colors.text,
            )
            Text(formatDay(System.currentTimeMillis()), style = MaterialTheme.typography.bodyMedium, color = HirzTheme.colors.textSecondary)
        }

        // The one card that answers "am I protected right now?".
        val tone = when {
            !running -> Tone.WARNING
            count == 0 -> Tone.NEUTRAL
            else -> Tone.ACCENT
        }
        val color = toneColor(tone)
        HirzSurface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 6.dp).animateContentSize(),
            raised = true,
            edge = color.copy(alpha = 0.45f),
        ) {
            val bold = LocalDesignStyle.current == DesignStyle.BOLD
            Column((if (bold) Modifier.sealWatermark(0.2f, 0.12f, 0.2f) else Modifier).padding(Space.xl)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HirzIcon(if (running) R.drawable.ic_shield else R.drawable.ic_warning, tone, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            stringResource(
                                when {
                                    !running -> R.string.status_off
                                    count == 0 -> R.string.status_no_apps
                                    else -> R.string.status_on
                                },
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = color,
                        )
                        Text(
                            pluralStringResource(
                                if (running) R.plurals.apps_protected else R.plurals.apps_chosen,
                                count,
                                count,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HirzTheme.colors.textSecondary,
                        )
                    }
                }
                if (!running) {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.status_off_body), style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
                }
                Spacer(Modifier.height(16.dp))
                HirzButton(
                    stringResource(
                        when {
                            !running -> R.string.action_turn_on
                            count == 0 -> R.string.action_add_apps
                            else -> R.string.action_manage_apps
                        },
                    ),
                    onClick = { onNavigate(if (!running) "security" else if (count == 0) "add-apps" else "apps") },
                )
            }
        }

        if (state.hasPinWithoutRecovery()) {
            HirzBanner(
                stringResource(R.string.recovery_missing_body),
                tone = Tone.WARNING,
                title = stringResource(R.string.recovery_missing_title),
                action = stringResource(R.string.recovery_create),
                onAction = { onNavigate("recovery") },
            )
        }

        SectionTitle(stringResource(R.string.home_health))
        HirzCard {
            listOf(Access.ACCESSIBILITY, Access.NOTIFICATION_ACCESS, Access.BATTERY).forEach { item ->
                val ok = access[item] == true
                HirzRow(
                    title = stringResource(item.title),
                    icon = item.icon,
                    tone = if (ok) Tone.SUCCESS else Tone.WARNING,
                    trailing = {
                        StatusBadge(
                            stringResource(if (ok) R.string.state_on else R.string.state_off),
                            if (ok) Tone.SUCCESS else Tone.WARNING,
                        )
                    },
                    onClick = { onNavigate("security") },
                )
            }
        }

        SectionTitle(stringResource(R.string.home_quick))
        Column(Modifier.padding(horizontal = PageGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction(R.drawable.ic_plus, R.string.action_add_apps, Modifier.weight(1f)) { onNavigate("add-apps") }
                QuickAction(R.drawable.ic_wifi, R.string.wifi_title, Modifier.weight(1f)) { onNavigate("wifi") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction(R.drawable.ic_clock, R.string.schedules_title, Modifier.weight(1f)) { onNavigate("schedules") }
                QuickAction(R.drawable.ic_bell, R.string.notifications_title, Modifier.weight(1f)) { onNavigate("notifications") }
            }
        }

        SectionTitle(
            stringResource(R.string.home_recent),
            action = if (state.activity.isEmpty()) null else stringResource(R.string.see_all),
            onAction = { onNavigate("activity") },
        )
        HirzCard {
            if (state.activity.isEmpty()) {
                Text(
                    stringResource(R.string.activity_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HirzTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                )
            } else {
                state.activity.take(3).forEach { entry ->
                    val label = remember(entry.packageName) { entry.packageName?.let { appLabel(context, it) } }
                    HirzRow(
                        title = stringResource(eventTitle(entry.kind)),
                        subtitle = listOfNotNull(label, formatTime(context, entry.at)).joinToString(" · "),
                        leading = entry.packageName?.let { name -> { AppIcon(name, 40.dp) } },
                        trailing = { Icon(painterResource(eventIcon(entry.kind)), null, tint = toneColor(eventTone(entry.kind)), modifier = Modifier.size(20.dp)) },
                    )
                }
            }
        }
    }
}

private fun com.deeper.hirz.data.HirzState.hasPinWithoutRecovery() = pinHash != null && recoveryHash == null

@Composable
private fun QuickAction(@DrawableRes icon: Int, label: Int, modifier: Modifier, onClick: () -> Unit) {
    HirzSurface(modifier) {
        Column(Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 96.dp).padding(14.dp)) {
            HirzIcon(icon, Tone.ACCENT, 36.dp)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = HirzTheme.colors.text)
        }
    }
}
