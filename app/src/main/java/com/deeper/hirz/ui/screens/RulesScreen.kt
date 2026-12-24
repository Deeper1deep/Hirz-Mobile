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
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzTextFaint

/**
 * Where the lock steps aside: the network the phone is on right now, the place
 * it is in right now, or an app's allowed hours. All of it stays on the device.
 */
@SuppressLint("MissingPermission") // guarded by SystemAccess.hasLocation
@Composable
fun RulesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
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
                                    val manager = context.getSystemService(
                                        android.content.Context.LOCATION_SERVICE,
                                    ) as? LocationManager
                                    val last = manager?.getLastKnownLocation(
                                        LocationManager.NETWORK_PROVIDER,
                                    ) ?: manager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                                    if (last == null) {
                                        message = context.getString(R.string.rules_no_network)
                                    } else {
                                        store.addPlace(
                                            TrustedPlace(
                                                label = "المنزل",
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
                state.places.forEach { place ->
                    HirzRow(
                        title = place.label,
                        subtitle = stringResource(R.string.rules_place_sub),
                        leading = { HirzTile(letter = "\u2713") },
                        trailing = {
                            HirzSoftButton(
                                text = stringResource(R.string.rules_remove),
                                onClick = { store.removePlace(place.label) },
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
                            color = HirzTextFaint,
                        )
                    },
                )
            }

            if (message != null) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HirzPrimary,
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
