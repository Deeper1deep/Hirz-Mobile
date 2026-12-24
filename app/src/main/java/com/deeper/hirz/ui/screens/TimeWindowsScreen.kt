package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSoftButton
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * Time windows: pick the days, the start and the end, and apply it to the apps
 * that are locked now. Every schedule is listed and can be removed.
 */
@Composable
fun TimeWindowsScreen(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors
    var days by remember { mutableStateOf(TimeWindow.ALL_DAYS) }
    var startHour by remember { mutableStateOf(23) }
    var endHour by remember { mutableStateOf(6) }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.time_title),
                subtitle = stringResource(R.string.time_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.time_days))
            HirzCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val labels = listOf(
                        R.string.day_mon, R.string.day_tue, R.string.day_wed, R.string.day_thu,
                        R.string.day_fri, R.string.day_sat, R.string.day_sun,
                    )
                    labels.forEachIndexed { index, label ->
                        val on = days and (1 shl index) != 0
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (on) colors.accent else colors.surfaceHigh)
                                .clickable {
                                    days = if (on) days and (1 shl index).inv() else days or (1 shl index)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(label),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (on) colors.onAccent else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            HirzSectionLabel(stringResource(R.string.time_hours))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_window_from),
                    divider = false,
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = { HourStepper(startHour) { startHour = (startHour + it + 24) % 24 } },
                )
                HirzRow(
                    title = stringResource(R.string.rules_window_to),
                    leading = { HirzTile(letter = "\u0625") },
                    trailing = { HourStepper(endHour) { endHour = (endHour + it + 24) % 24 } },
                )
            }

            Spacer(Modifier.height(16.dp))
            HirzPrimaryButton(
                text = stringResource(R.string.time_apply),
                enabled = days != 0 && state.lockedApps.isNotEmpty(),
                onClick = {
                    state.lockedApps.forEach { packageName ->
                        store.addWindow(
                            TimeWindow(
                                packageName = packageName,
                                startMinute = startHour * 60,
                                endMinute = endHour * 60,
                                days = days,
                            ),
                        )
                    }
                },
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(10.dp))
            HirzFooterNote(
                text = stringResource(R.string.rules_window_note),
                modifier = Modifier.padding(horizontal = 22.dp),
            )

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
                            trailing = {
                                HirzSoftButton(
                                    text = stringResource(R.string.rules_window_remove),
                                    onClick = {
                                        store.removeWindow(
                                            window.packageName,
                                            window.startMinute,
                                            window.endMinute,
                                        )
                                    },
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HirzSoftButton(
                    text = stringResource(R.string.rules_clear_windows),
                    onClick = { store.clearWindows() },
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun HourStepper(hour: Int, onChange: (Int) -> Unit) {
    val colors = HirzTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        HirzSoftButton(text = "-", onClick = { onChange(-1) })
        Text(
            text = formatCount(hour) + ":00",
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HirzSoftButton(text = "+", onClick = { onChange(1) })
        Spacer(Modifier.width(2.dp))
    }
}
