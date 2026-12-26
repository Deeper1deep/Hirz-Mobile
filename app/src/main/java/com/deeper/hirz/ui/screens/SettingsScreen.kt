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
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.system.UpdateChecker
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenPermissions: () -> Unit = {},
    onOpenNotificationPrivacy: () -> Unit = {},
    onOpenHiddenAccess: () -> Unit = {},
    onOpenAutomation: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenLockCode: () -> Unit = {},
    onOpenAutoLock: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    var protection by remember { mutableStateOf(SystemAccess.isAccessibilityEnabled(context)) }
    var adminActive by remember { mutableStateOf(SystemAccess.isDeviceAdmin(context)) }
    val version = remember { com.deeper.hirz.BuildConfig.VERSION_NAME }
    var update by remember { mutableStateOf(com.deeper.hirz.system.UpdateStatus()) }
    var checking by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                protection = SystemAccess.isAccessibilityEnabled(context)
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
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_version_short),
            )

            HirzSectionLabel(stringResource(R.string.settings_section_security))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_protection),
                    subtitle = stringResource(
                        if (protection) R.string.settings_protection_on
                        else R.string.settings_protection_off,
                    ),
                    leading = { HirzTile(letter = "\u062D", tinted = protection) },
                    divider = false,
                    onClick = onOpenPermissions,
                    trailing = {
                        HirzChip(
                            text = stringResource(
                                if (protection) R.string.permissions_granted
                                else R.string.permissions_pending,
                            ),
                            positive = protection,
                        )
                    },
                )
                HirzRow(
                    title = stringResource(R.string.settings_uninstall_guard),
                    subtitle = stringResource(R.string.settings_uninstall_guard_sub),
                    leading = { HirzTile(letter = "\u0623") },
                    trailing = {
                        HirzSwitch(
                            checked = adminActive,
                            onCheckedChange = { wanted ->
                                if (wanted) {
                                    runCatching {
                                        context.startActivity(SystemAccess.deviceAdminIntent(context))
                                    }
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
                    title = stringResource(R.string.settings_prevent_bypass),
                    subtitle = stringResource(R.string.settings_prevent_bypass_sub),
                    leading = { HirzTile(letter = "\u0635") },
                    trailing = { HirzChevron() },
                    onClick = onOpenPermissions,
                )
                HirzRow(
                    title = stringResource(R.string.settings_pin),
                    subtitle = stringResource(R.string.settings_pin_value),
                    leading = { HirzTile(letter = "\u0664") },
                    trailing = { HirzChevron() },
                    onClick = onOpenLockCode,
                )
                HirzRow(
                    title = stringResource(R.string.settings_autolock),
                    subtitle = stringResource(
                        R.string.settings_autolock_seconds,
                        formatCount(state.autoLockSeconds),
                    ),
                    leading = { HirzTile(letter = "\u0642") },
                    trailing = { HirzChevron() },
                    onClick = onOpenAutoLock,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_privacy))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_hide_notifications),
                    subtitle = stringResource(R.string.settings_hide_notifications_sub),
                    leading = { HirzTile(letter = "\u062E") },
                    divider = false,
                    trailing = {
                        HirzSwitch(
                            checked = state.hideNotificationContent,
                            onCheckedChange = { store.setHideNotificationContent(it) },
                        )
                    },
                    onClick = onOpenNotificationPrivacy,
                )
                HirzRow(
                    title = stringResource(R.string.settings_hide_icon),
                    subtitle = stringResource(R.string.settings_hide_icon_sub),
                    leading = { HirzTile(letter = "\u0639") },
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
                    title = stringResource(R.string.settings_hidden_access),
                    subtitle = stringResource(R.string.settings_hidden_access_sub),
                    leading = { HirzTile(letter = "\u0631") },
                    trailing = { HirzChevron() },
                    onClick = onOpenHiddenAccess,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_automation))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_wifi_unlock),
                    subtitle = stringResource(R.string.settings_wifi_unlock_sub),
                    leading = { HirzTile(letter = "\u0648") },
                    divider = false,
                    trailing = {
                        HirzChip(
                            text = formatCount(state.trustedWifi.size),
                            positive = state.trustedWifi.isNotEmpty(),
                        )
                    },
                    onClick = onOpenAutomation,
                )
                HirzRow(
                    title = stringResource(R.string.settings_places_unlock),
                    subtitle = stringResource(R.string.settings_places_unlock_sub),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzChip(
                            text = formatCount(state.places.size),
                            positive = state.places.isNotEmpty(),
                        )
                    },
                    onClick = onOpenAutomation,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_schedule))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_schedule),
                    subtitle = stringResource(R.string.settings_schedule_sub),
                    leading = { HirzTile(letter = "\u0633") },
                    divider = false,
                    trailing = {
                        HirzChip(
                            text = formatCount(state.windows.size),
                            positive = state.windows.isNotEmpty(),
                        )
                    },
                    onClick = onOpenSchedule,
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_about))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_update),
                    subtitle = when {
                        update.failed -> stringResource(R.string.update_failed)
                        update.checked && UpdateChecker.isNewer(update.latestVersion, version) ->
                            stringResource(R.string.update_available, update.latestVersion ?: "")
                        update.checked -> stringResource(R.string.update_current)
                        else -> stringResource(R.string.settings_update_sub)
                    },
                    leading = { HirzTile(letter = "\u062A") },
                    divider = false,
                    trailing = {
                        if (update.checked && UpdateChecker.isNewer(update.latestVersion, version)) {
                            HirzChip(text = stringResource(R.string.update_chip), positive = true)
                        } else {
                            HirzChevron()
                        }
                    },
                    onClick = {
                        if (update.checked && UpdateChecker.isNewer(update.latestVersion, version)) {
                            update.downloadUrl?.let { UpdateChecker.openDownload(context, it) }
                        } else {
                            scope.launch {
                                checking = true
                                update = UpdateChecker.check(version)
                                checking = false
                            }
                        }
                    },
                )
            }

            Spacer(Modifier.height(26.dp))
            HirzFooterNote(stringResource(R.string.settings_footer))
            Spacer(Modifier.height(120.dp))
        }
    }
}
