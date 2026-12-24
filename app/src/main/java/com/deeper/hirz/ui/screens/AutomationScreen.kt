package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount

/**
 * Automation hub: where the lock steps aside, on a network, at a place, or in
 * chosen hours.
 */
@Composable
fun AutomationScreen(
    modifier: Modifier = Modifier,
    onOpenWifiLocation: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.nav_automation),
                subtitle = stringResource(R.string.automation_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.rules_section_trusted))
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
                    onClick = onOpenWifiLocation,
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
                    onClick = onOpenWifiLocation,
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

            if (state.windows.isNotEmpty()) {
                HirzSectionLabel(stringResource(R.string.time_active_schedules))
                HirzCard {
                    state.windows.forEachIndexed { index, window ->
                        HirzRow(
                            title = window.packageName,
                            subtitle = stringResource(
                                R.string.time_window_summary,
                                formatCount(window.startMinute / 60),
                                formatCount(window.endMinute / 60),
                                window.dayLabels(),
                            ),
                            leading = { HirzTile(letter = "\u2713", tinted = true) },
                            divider = index != 0,
                            trailing = { HirzChevron() },
                            onClick = onOpenSchedule,
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            HirzFooterNote(stringResource(R.string.automation_footer))
            Spacer(Modifier.height(120.dp))
        }
    }
}
