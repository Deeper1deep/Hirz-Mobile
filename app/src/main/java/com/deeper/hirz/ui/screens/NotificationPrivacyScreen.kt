package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme

@Composable
fun NotificationPrivacyScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors
    var notificationAccess by remember { mutableStateOf(SystemAccess.read(context).notificationAccess) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAccess = SystemAccess.read(context).notificationAccess
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.notif_privacy_title),
                subtitle = stringResource(R.string.notif_privacy_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.notif_privacy_protection))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_hide_notifications),
                    subtitle = stringResource(R.string.notif_privacy_toggle_sub),
                    leading = { HirzTile(letter = "\u062E", tinted = state.hideNotificationContent) },
                    divider = false,
                    trailing = {
                        HirzSwitch(
                            checked = state.hideNotificationContent,
                            onCheckedChange = { store.setHideNotificationContent(it) },
                        )
                    },
                )
                HirzRow(
                    title = stringResource(R.string.notif_privacy_access),
                    subtitle = stringResource(R.string.notif_privacy_access_sub),
                    leading = { HirzTile(letter = "\u0635") },
                    trailing = {
                        HirzChip(
                            text = stringResource(
                                if (notificationAccess) R.string.permissions_granted
                                else R.string.permissions_pending,
                            ),
                            positive = notificationAccess,
                        )
                    },
                    onClick = {
                        runCatching { context.startActivity(SystemAccess.notificationSettings(context)) }
                    },
                )
            }

            HirzSectionLabel(stringResource(R.string.notif_privacy_preview))
            Column(Modifier.padding(horizontal = 22.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HirzTile(letter = "\u0648", size = 34, tinted = true)
                        Spacer(Modifier.padding(6.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.notif_privacy_preview_app),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                            Text(
                                text = stringResource(R.string.notif_hidden_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HirzFooterNote(
                text = stringResource(R.string.notif_privacy_preview_note),
                modifier = Modifier.padding(horizontal = 22.dp),
            )

            HirzSectionLabel(stringResource(R.string.notif_privacy_scope))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.notif_privacy_scope_locked),
                    subtitle = stringResource(
                        R.string.notif_privacy_scope_count,
                        formatCount(state.lockedApps.size),
                    ),
                    leading = { HirzTile(letter = "\u0642") },
                    divider = false,
                )
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}
