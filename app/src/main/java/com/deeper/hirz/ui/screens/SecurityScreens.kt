package com.deeper.hirz.ui.screens

import com.deeper.hirz.data.appLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider
import com.deeper.hirz.ui.Access
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.appDetailsIntent
import com.deeper.hirz.ui.components.ConfirmDialog
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.ToggleRow
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.rememberAccessRequest
import com.deeper.hirz.ui.theme.HirzTheme

@Composable
private fun PermissionCard(access: Access, granted: Boolean, required: Boolean, onAction: () -> Unit) {
    val context = LocalContext.current
    var help by rememberSaveable(access) { mutableStateOf(false) }
    val tone = when {
        granted -> Tone.SUCCESS
        required -> Tone.WARNING
        else -> Tone.NEUTRAL
    }
    HirzCard {
        HirzRow(
            title = stringResource(access.title),
            subtitle = stringResource(access.why),
            leading = { HirzIcon(access.icon, tone) },
            stackTrailing = true,
            trailing = {
                StatusBadge(
                    stringResource(
                        when {
                            granted -> R.string.state_on
                            required -> R.string.state_required
                            else -> R.string.state_optional
                        },
                    ),
                    tone,
                )
            },
        )
        if (!granted) {
            HirzButton(stringResource(R.string.action_allow), onAction, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        TextButton(onClick = { help = !help }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(stringResource(if (help) R.string.help_hide else R.string.help_show), color = HirzTheme.colors.accentText)
        }
        AnimatedVisibility(help) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                Text(stringResource(access.recovery), style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
                TextButton(onClick = { Session.openSystem(context, appDetailsIntent(context)) }) {
                    Text(stringResource(R.string.open_app_info), color = HirzTheme.colors.accentText)
                }
            }
        }
    }
}

/** Readiness and every permission, each with its real state read from the system. */
@Composable
fun SecurityScreen(modifier: Modifier = Modifier, onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var tick by remember { mutableIntStateOf(0) }
    val request = rememberAccessRequest { tick++ }
    val resumed = rememberOnResume { System.nanoTime() }
    val access = remember(tick, resumed) { Access.entries.associateWith { it.granted(context) } }

    // What the current settings actually depend on.
    val required = buildSet {
        add(Access.ACCESSIBILITY)
        if (state.hideNotificationContent) add(Access.NOTIFICATION_ACCESS)
        if (state.hideNotificationContent || state.hideIcon) add(Access.POST_NOTIFICATIONS)
        if (state.trustedWifi.isNotEmpty() || state.places.isNotEmpty()) add(Access.LOCATION)
    }
    val missing = required.count { access[it] != true }

    HirzPage(
        title = stringResource(R.string.nav_security),
        subtitle = stringResource(R.string.security_subtitle),
        modifier = modifier,
    ) {
        HirzBanner(
            if (missing == 0) {
                stringResource(R.string.ready_body)
            } else {
                pluralStringResource(R.plurals.missing_permissions, missing, missing)
            },
            tone = if (missing == 0) Tone.SUCCESS else Tone.WARNING,
            title = stringResource(if (missing == 0) R.string.ready_title else R.string.not_ready_title),
        )
        SectionTitle(stringResource(R.string.security_permissions))
        Access.entries.forEach { item ->
            PermissionCard(item, access[item] == true, item in required) { request(item) }
        }
        Text(
            stringResource(R.string.no_overlay_note),
            style = MaterialTheme.typography.bodySmall,
            color = HirzTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontal = PageGutter + 4.dp, vertical = 4.dp),
        )
        SectionTitle(stringResource(R.string.security_unlock_conditions))
        HirzCard {
            HirzRow(title = stringResource(R.string.wifi_title), icon = R.drawable.ic_wifi, onClick = { onNavigate("wifi") })
            HirzRow(title = stringResource(R.string.places_title), icon = R.drawable.ic_place, onClick = { onNavigate("places") })
            HirzRow(title = stringResource(R.string.schedules_title), icon = R.drawable.ic_clock, onClick = { onNavigate("schedules") })
        }
        SectionTitle(stringResource(R.string.security_privacy))
        HirzCard {
            HirzRow(title = stringResource(R.string.notifications_title), icon = R.drawable.ic_bell, onClick = { onNavigate("notifications") })
            HirzRow(title = stringResource(R.string.hidden_title), icon = R.drawable.ic_hidden, onClick = { onNavigate("hidden") })
            HirzRow(title = stringResource(R.string.activity_title), icon = R.drawable.ic_history, onClick = { onNavigate("activity") })
        }
        HirzBanner(stringResource(R.string.limits_body), title = stringResource(R.string.limits_title))
    }
}

@Composable
fun NotificationsScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}, onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var tick by remember { mutableIntStateOf(0) }
    val request = rememberAccessRequest { tick++ }
    val resumed = rememberOnResume { System.nanoTime() }
    val listener = remember(tick, resumed) { Access.NOTIFICATION_ACCESS.granted(context) }
    val post = remember(tick, resumed) { Access.POST_NOTIFICATIONS.granted(context) }
    val count = state.lockedApps.size

    HirzPage(
        title = stringResource(R.string.notifications_title),
        subtitle = stringResource(R.string.notifications_subtitle),
        modifier = modifier,
        onBack = onBack,
    ) {
        HirzCard {
            ToggleRow(
                stringResource(R.string.notifications_toggle),
                state.hideNotificationContent,
                { store.setHideNotificationContent(it) },
                subtitle = stringResource(R.string.notifications_toggle_sub),
                icon = R.drawable.ic_hidden,
            )
        }
        if (state.hideNotificationContent && !listener) {
            HirzBanner(
                stringResource(R.string.notifications_inactive),
                tone = Tone.WARNING,
                title = stringResource(R.string.access_listener),
                action = stringResource(R.string.action_allow),
                onAction = { request(Access.NOTIFICATION_ACCESS) },
            )
        }
        if (state.hideNotificationContent && !post) {
            HirzBanner(
                stringResource(R.string.notifications_no_post),
                tone = Tone.DANGER,
                action = stringResource(R.string.action_allow),
                onAction = { request(Access.POST_NOTIFICATIONS) },
            )
        }
        SectionTitle(stringResource(R.string.notifications_preview))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.notifications_preview_app),
                subtitle = stringResource(
                    if (state.hideNotificationContent) R.string.notif_hidden_text else R.string.notifications_preview_shown,
                ),
                icon = R.drawable.ic_bell,
                tone = Tone.ACCENT,
            )
        }
        HirzBanner(stringResource(R.string.notifications_tradeoff), title = stringResource(R.string.notifications_tradeoff_title), tone = Tone.WARNING)
        SectionTitle(stringResource(R.string.notifications_apps))
        if (count == 0 || !state.hideNotificationContent) {
            HirzCard {
                HirzRow(
                    title = pluralStringResource(R.plurals.apps_protected, count, count),
                    subtitle = stringResource(R.string.notifications_exceptions_hint),
                    icon = R.drawable.ic_apps,
                    onClick = { onNavigate("apps") },
                )
            }
        } else {
            val apps = remember(state.lockedApps) {
                state.lockedApps.map { it to appLabel(context, it) }.sortedBy { it.second.lowercase() }
            }
            HirzCard {
                apps.forEach { (packageName, label) ->
                    ToggleRow(
                        label,
                        packageName in state.notificationExceptions,
                        { store.setNotificationException(packageName, it) },
                        subtitle = stringResource(
                            if (packageName in state.notificationExceptions) {
                                R.string.notifications_app_shown
                            } else {
                                R.string.notifications_app_hidden
                            },
                        ),
                    )
                }
            }
            HirzBanner(stringResource(R.string.notifications_exceptions_hint))
        }
    }
}

@Composable
fun HiddenAccessScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    val canNotify = rememberOnResume { Access.POST_NOTIFICATIONS.granted(context) }
    var confirm by remember { mutableStateOf(false) }

    fun apply(hide: Boolean) {
        if (!store.setHideIcon(hide)) return
        IconHider.setVisible(context, !hide)
        if (hide) HirzNotifier.showStatus(context, state.lockedApps.size) else HirzNotifier.hideStatus(context)
    }

    HirzPage(
        title = stringResource(R.string.hidden_title),
        subtitle = stringResource(R.string.hidden_subtitle),
        modifier = modifier,
        onBack = onBack,
    ) {
        HirzCard {
            ToggleRow(
                stringResource(R.string.hidden_toggle),
                state.hideIcon,
                { if (it) confirm = true else apply(false) },
                subtitle = stringResource(if (state.hideIcon) R.string.hidden_on else R.string.hidden_off),
                icon = R.drawable.ic_hidden,
            )
        }
        SectionTitle(stringResource(R.string.hidden_ways))
        HirzCard {
            HirzRow(title = stringResource(R.string.hidden_dial), subtitle = "\u2066*#*#4479#*#*\u2069", icon = R.drawable.ic_key)
            HirzRow(
                title = stringResource(R.string.hidden_notification),
                subtitle = stringResource(if (canNotify) R.string.hidden_notification_on else R.string.hidden_notification_off),
                icon = R.drawable.ic_bell,
                tone = if (canNotify) Tone.SUCCESS else Tone.WARNING,
            )
        }
        HirzBanner(stringResource(R.string.hidden_warning), tone = Tone.WARNING)
    }

    if (confirm) {
        ConfirmDialog(
            stringResource(R.string.hidden_confirm_title),
            stringResource(if (canNotify) R.string.hidden_confirm_body else R.string.hidden_confirm_no_notification),
            stringResource(R.string.hidden_confirm),
            onConfirm = { apply(true); confirm = false },
            onDismiss = { confirm = false },
        )
    }
}
