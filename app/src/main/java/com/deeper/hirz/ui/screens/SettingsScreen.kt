package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.components.HirzValue
import com.deeper.hirz.ui.formatCount

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenAutoLock: () -> Unit = {},
    onOpenAutoUnlock: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenActivity: () -> Unit = {},
    onOpenLockCode: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    var adminActive by remember { mutableStateOf(SystemAccess.isDeviceAdmin(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                adminActive = SystemAccess.isDeviceAdmin(context)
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
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_version_short),
            )

            HirzSectionLabel(stringResource(R.string.settings_section_security))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_pin),
                    leading = { HirzTile(letter = "\u0664") },
                    trailing = {
                        HirzValue(stringResource(R.string.settings_pin_value))
                        HirzChevron()
                    },
                    divider = false,
                    onClick = onOpenLockCode,
                )
                HirzRow(
                    title = stringResource(R.string.settings_autolock),
                    leading = { HirzTile(letter = "\u0642") },
                    trailing = {
                        HirzValue(
                            stringResource(
                                R.string.settings_autolock_seconds,
                                formatCount(state.autoLockSeconds),
                            ),
                        )
                        HirzChevron()
                    },
                    onClick = onOpenAutoLock,
                )
                HirzRow(
                    title = stringResource(R.string.settings_uninstall_guard),
                    subtitle = stringResource(R.string.settings_uninstall_guard_sub),
                    leading = { HirzTile(letter = "\u062D") },
                    trailing = {
                        HirzSwitch(
                            checked = adminActive,
                            onCheckedChange = { wanted ->
                                if (wanted) {
                                    runCatching { context.startActivity(SystemAccess.deviceAdminIntent(context)) }
                                } else {
                                    runCatching {
                                        val manager = context.getSystemService(
                                            android.content.Context.DEVICE_POLICY_SERVICE,
                                        ) as? android.app.admin.DevicePolicyManager
                                        manager?.removeActiveAdmin(
                                            android.content.ComponentName(
                                                context,
                                                com.deeper.hirz.admin.HirzDeviceAdminReceiver::class.java,
                                            ),
                                        )
                                    }
                                }
                                adminActive = SystemAccess.isDeviceAdmin(context)
                            },
                        )
                    },
                )
                HirzRow(
                    title = stringResource(R.string.settings_permissions),
                    leading = { HirzTile(letter = "\u0635") },
                    trailing = { HirzChevron() },
                    onClick = onOpenPermissions,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_privacy))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_hide_notifications),
                    subtitle = stringResource(R.string.settings_hide_notifications_sub),
                    leading = { HirzTile(letter = "\u062E") },
                    trailing = {
                        HirzSwitch(
                            checked = state.hideNotificationContent,
                            onCheckedChange = { store.setHideNotificationContent(it) },
                        )
                    },
                    divider = false,
                )
                HirzRow(
                    title = stringResource(R.string.settings_hide_icon),
                    subtitle = stringResource(R.string.settings_hide_icon_sub),
                    leading = { HirzTile(letter = "\u0623") },
                    trailing = {
                        HirzSwitch(
                            checked = state.hideIcon,
                            onCheckedChange = {
                                store.setHideIcon(it)
                                IconHider.setVisible(context, !it)
                                if (it) {
                                    HirzNotifier.showStatus(context, state.lockedApps.size)
                                } else {
                                    HirzNotifier.hideStatus(context)
                                }
                            },
                        )
                    },
                )
                HirzRow(
                    title = stringResource(R.string.settings_dead_mode),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzSwitch(
                            checked = state.deadMode,
                            onCheckedChange = { store.setDeadMode(it) },
                        )
                    },
                )
                HirzRow(
                    title = stringResource(R.string.settings_activity),
                    leading = { HirzTile(letter = "\u0633") },
                    trailing = { HirzChevron() },
                    onClick = onOpenActivity,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_auto))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_wifi),
                    leading = { HirzTile(letter = "\u0648") },
                    trailing = {
                        HirzValue(
                            if (state.trustedWifi.isEmpty()) {
                                stringResource(R.string.value_none)
                            } else {
                                formatCount(state.trustedWifi.size)
                            },
                        )
                        HirzChevron()
                    },
                    divider = false,
                    onClick = onOpenAutoUnlock,
                )
                HirzRow(
                    title = stringResource(R.string.rules_place),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzValue(
                            if (state.places.isEmpty()) {
                                stringResource(R.string.value_none)
                            } else {
                                formatCount(state.places.size)
                            },
                        )
                        HirzChevron()
                    },
                    onClick = onOpenAutoUnlock,
                )
                HirzRow(
                    title = stringResource(R.string.rules_time),
                    leading = { HirzTile(letter = "\u0633") },
                    trailing = { HirzChevron() },
                    onClick = onOpenAutoUnlock,
                )
            }

            Spacer(Modifier.height(28.dp))
            HirzFooterNote(stringResource(R.string.settings_footer))
            Spacer(Modifier.height(120.dp))
        }
    }
}
