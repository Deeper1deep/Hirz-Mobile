package com.deeper.hirz.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.TrustedPlace
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSoftButton
import com.deeper.hirz.ui.components.HirzTile

/**
 * Where the lock steps aside: the network the phone is on right now, the place
 * it is in right now, or an app's allowed hours. All of it stays on the device.
 */
@SuppressLint("MissingPermission") // guarded by SystemAccess.hasLocation
@Composable
private fun Stepper(hour: Int, onChange: (Int) -> Unit) {
    val colors = HirzTheme.colors
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        HirzSoftButton(text = "-", onClick = { onChange(-1) })
        Text(
            text = "${formatCount(hour)}:00",
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HirzSoftButton(text = "+", onClick = { onChange(1) })
    }
}

@Composable
fun RulesScreen(modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
    var fromHour by remember { mutableStateOf(23) }
    var toHour by remember { mutableStateOf(6) }
    val currentSsid = remember(state.trustedWifi) { Trust.currentSsid(context) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.rules_title),
                subtitle = stringResource(R.string.rules_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.rules_section_trusted))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_wifi),
                    subtitle = currentSsid ?: stringResource(R.string.rules_no_network),
                    leading = { HirzTile(letter = "\u0648") },
                    divider = false,
                    trailing = {
                        HirzSoftButton(
                            text = stringResource(R.string.rules_trust_current),
                            onClick = {
                                if (!SystemAccess.hasLocation(context)) {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                } else {
                                    val ssid = Trust.currentSsid(context)
                                    if (ssid == null) {
                                        message = context.getString(R.string.rules_no_network)
                                    } else {
                                        store.trustWifi(ssid, ssid !in state.trustedWifi)
                                    }
                                }
                            },
                        )
                    },
                )
                state.trustedWifi.forEach { ssid ->
                    HirzRow(
                        title = ssid,
                        subtitle = stringResource(R.string.rules_wifi_sub),
                        leading = { HirzTile(letter = "\u2713") },
                        trailing = {
                            HirzSoftButton(
                                text = stringResource(R.string.rules_remove),
                                onClick = { store.trustWifi(ssid, false) },
                            )
                        },
                    )
                }
                HirzRow(
                    title = stringResource(R.string.rules_place),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = {
                        HirzSoftButton(
                            text = stringResource(R.string.rules_add_place),
                            onClick = {
                                if (!SystemAccess.hasLocation(context)) {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                } else {
                                    val last = Trust.currentLocation(context)
                                    if (last == null) {
                                        message = context.getString(R.string.rules_no_network)
                                    } else {
                                        store.addPlace(
                                            TrustedPlace(
                                                label = context.getString(R.string.place_default_name, state.places.size + 1),
                                                latitude = last.latitude,
                                                longitude = last.longitude,
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                    },
                )
                state.places.forEachIndexed { index, place ->
                    HirzRow(
                        title = place.label,
                        subtitle = stringResource(R.string.rules_place_sub),
                        leading = { HirzTile(letter = "\u2713") },
                        trailing = {
                            HirzSoftButton(
                                text = stringResource(R.string.rules_remove),
                                onClick = { store.removePlaceAt(index) },
                            )
                        },
                    )
                }
            }

            HirzSectionLabel(stringResource(R.string.rules_section_time))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_window_from),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = { Stepper(fromHour) { fromHour = (fromHour + it + 24) % 24 } },
                    divider = false,
                )
                HirzRow(
                    title = stringResource(R.string.rules_window_to),
                    leading = { HirzTile(letter = "\u0625") },
                    trailing = { Stepper(toHour) { toHour = (toHour + it + 24) % 24 } },
                )
                HirzRow(
                    title = stringResource(R.string.rules_window_add),
                    subtitle = stringResource(R.string.rules_window_note),
                    leading = { HirzTile(letter = "\u0633") },
                    trailing = {
                        HirzSoftButton(
                            text = stringResource(R.string.permissions_grant),
                            onClick = {
                                state.lockedApps.forEach { packageName ->
                                    store.addWindow(
                                        TimeWindow(
                                            packageName = packageName,
                                            startMinute = fromHour * 60,
                                            endMinute = toHour * 60,
                                        ),
                                    )
                                }
                            },
                        )
                    },
                )
            }
            if (state.windows.isNotEmpty()) {
                HirzCard {
                    state.windows.forEachIndexed { index, window ->
                        HirzRow(
                            title = window.packageName,
                            subtitle = "${formatCount(window.startMinute / 60)}:00 - " +
                                "${formatCount(window.endMinute / 60)}:00",
                            leading = { HirzTile(letter = "\u2713") },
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
                    HirzRow(
                        title = stringResource(R.string.rules_clear_windows),
                        leading = { HirzTile(letter = "\u2715") },
                        trailing = {
                            HirzSoftButton(
                                text = stringResource(R.string.rules_window_remove),
                                onClick = { store.clearWindows() },
                            )
                        },
                    )
                }
            }
            HirzSectionLabel(stringResource(R.string.rules_section_time))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_time),
                    subtitle = stringResource(R.string.rules_time_sub),
                    leading = { HirzTile(letter = "\u0633") },
                    divider = false,
                    trailing = {
                        Text(
                            text = if (state.windows.isEmpty()) {
                                stringResource(R.string.value_none)
                            } else {
                                state.windows.size.toString()
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary,
                        )
                    },
                )
            }

            if (message != null) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accent,
                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 16.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
            HirzFooterNote(
                text = stringResource(R.string.rules_footer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp),
            )
            Spacer(Modifier.height(120.dp))
        }
    }
}
