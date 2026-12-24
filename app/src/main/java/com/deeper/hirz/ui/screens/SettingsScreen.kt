package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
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

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenAutoUnlock: () -> Unit = {},
) {
    var fingerprint by remember { mutableStateOf(true) }
    var hideNotifications by remember { mutableStateOf(true) }
    var hideIcon by remember { mutableStateOf(true) }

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
                )
                HirzRow(
                    title = stringResource(R.string.settings_fingerprint),
                    leading = { HirzTile(letter = "\u0628") },
                    trailing = {
                        HirzSwitch(checked = fingerprint, onCheckedChange = { fingerprint = it })
                    },
                )
                HirzRow(
                    title = stringResource(R.string.settings_autolock),
                    leading = { HirzTile(letter = "\u0642") },
                    trailing = {
                        HirzValue(stringResource(R.string.settings_autolock_value))
                        HirzChevron()
                    },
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
                            checked = hideNotifications,
                            onCheckedChange = { hideNotifications = it },
                        )
                    },
                    divider = false,
                )
                HirzRow(
                    title = stringResource(R.string.settings_hide_icon),
                    subtitle = stringResource(R.string.settings_hide_icon_sub),
                    leading = { HirzTile(letter = "\u0623") },
                    trailing = { HirzSwitch(checked = hideIcon, onCheckedChange = { hideIcon = it }) },
                )
                HirzRow(
                    title = stringResource(R.string.settings_dead_mode),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzValue(stringResource(R.string.settings_dead_mode_value))
                        HirzChevron()
                    },
                )
            }

            HirzSectionLabel(stringResource(R.string.settings_section_auto))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_wifi),
                    leading = { HirzTile(letter = "\u0648") },
                    trailing = {
                        HirzValue(stringResource(R.string.value_none))
                        HirzChevron()
                    },
                    divider = false,
                    onClick = onOpenAutoUnlock,
                )
                HirzRow(
                    title = stringResource(R.string.rules_place),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzValue(stringResource(R.string.value_none))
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
