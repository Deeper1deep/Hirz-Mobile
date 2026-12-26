package com.deeper.hirz.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.deeper.hirz.R
import com.deeper.hirz.data.TrustedPlace
import com.deeper.hirz.lock.Trust
import com.deeper.hirz.ui.Access
import com.deeper.hirz.ui.components.ConfirmDialog
import com.deeper.hirz.ui.components.EmptyState
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.components.rememberOnResume
import com.deeper.hirz.ui.rememberAccessRequest
import com.deeper.hirz.ui.theme.HirzTheme
import kotlin.math.roundToInt

@Composable
private fun LocationBanner(granted: Boolean, request: (Access) -> Unit) {
    if (!granted) {
        HirzBanner(
            stringResource(R.string.access_location_why),
            tone = Tone.WARNING,
            title = stringResource(R.string.location_needed),
            action = stringResource(R.string.action_allow),
            onAction = { request(Access.LOCATION) },
        )
    }
}

@Composable
private fun RowActions(name: String, onEdit: () -> Unit, onRemove: () -> Unit) {
    Row {
        IconButton(onClick = onEdit) {
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_named, name), tint = HirzTheme.colors.textSecondary, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onRemove) {
            Icon(painterResource(R.drawable.ic_trash), stringResource(R.string.remove_named, name), tint = HirzTheme.colors.danger, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(32) },
                singleLine = true,
                label = { Text(stringResource(R.string.wifi_name)) },
                supportingText = { Text(stringResource(R.string.wifi_name_exact)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun WifiScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var tick by remember { mutableIntStateOf(0) }
    val request = rememberAccessRequest { tick++ }
    val granted = rememberOnResume { Access.LOCATION.granted(context) }.let { it || (tick > 0 && Access.LOCATION.granted(context)) }
    val current = rememberOnResume { Trust.currentSsid(context) } ?: if (tick > 0) Trust.currentSsid(context) else null
    var editing by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<String?>(null) }

    HirzPage(
        title = stringResource(R.string.wifi_title),
        subtitle = stringResource(R.string.wifi_subtitle),
        modifier = modifier,
        onBack = onBack,
    ) {
        LocationBanner(granted, request)
        SectionTitle(stringResource(R.string.wifi_current))
        HirzCard {
            HirzRow(
                title = current ?: stringResource(R.string.wifi_unknown),
                subtitle = stringResource(
                    when {
                        current == null -> R.string.wifi_unknown_why
                        current in state.trustedWifi -> R.string.wifi_current_trusted
                        else -> R.string.wifi_current_untrusted
                    },
                ),
                icon = R.drawable.ic_wifi,
                tone = if (current in state.trustedWifi) Tone.SUCCESS else Tone.NEUTRAL,
            )
            if (current != null && current !in state.trustedWifi) {
                HirzButton(stringResource(R.string.wifi_trust), { store.trustWifi(current, true) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        SectionTitle(stringResource(R.string.wifi_saved))
        if (state.trustedWifi.isEmpty()) {
            EmptyState(R.drawable.ic_wifi, stringResource(R.string.wifi_empty_title), stringResource(R.string.wifi_empty_body))
        } else {
            HirzCard {
                state.trustedWifi.sorted().forEach { ssid ->
                    HirzRow(
                        title = ssid,
                        subtitle = stringResource(if (ssid == current) R.string.wifi_connected else R.string.wifi_trusted),
                        icon = R.drawable.ic_wifi,
                        tone = if (ssid == current) Tone.SUCCESS else Tone.NEUTRAL,
                        trailing = { RowActions(ssid, { editing = ssid }, { removing = ssid }) },
                    )
                }
            }
        }
        HirzOutlineButton(stringResource(R.string.wifi_add_by_name), { adding = true }, Modifier.padding(horizontal = PageGutter, vertical = 8.dp))
        HirzBanner(stringResource(R.string.wifi_rule), title = stringResource(R.string.when_it_applies))
    }

    if (adding) {
        NameDialog(stringResource(R.string.wifi_add_by_name), "", { store.trustWifi(it, true); adding = false }) { adding = false }
    }
    editing?.let { old ->
        NameDialog(stringResource(R.string.edit_named, old), old, { store.renameWifi(old, it); editing = null }) { editing = null }
    }
    removing?.let { ssid ->
        ConfirmDialog(
            stringResource(R.string.remove_named, ssid),
            stringResource(R.string.wifi_remove_body),
            stringResource(R.string.remove),
            onConfirm = { store.trustWifi(ssid, false); removing = null },
            onDismiss = { removing = null },
        )
    }
}

/** The last fix the system holds, however old: shown so a refusal can be explained. */
@SuppressLint("MissingPermission")
private fun lastFix(context: Context): Location? {
    if (!Trust.hasLocationPermission(context)) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    return runCatching {
        manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
    }.getOrNull()
}

/** Asks for a new fix rather than relying on an old one. */
@SuppressLint("MissingPermission")
private fun freshFix(context: Context, onResult: (Location?) -> Unit) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val provider = manager?.let {
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { name -> runCatching { it.isProviderEnabled(name) }.getOrDefault(false) }
    }
    if (manager == null || provider == null) {
        onResult(null)
        return
    }
    runCatching {
        LocationManagerCompat.getCurrentLocation(
            manager,
            provider,
            null as CancellationSignal?,
            ContextCompat.getMainExecutor(context),
        ) { onResult(it) }
    }.onFailure { onResult(null) }
}

private fun distance(fix: Location, place: TrustedPlace): Float {
    val result = FloatArray(1)
    Location.distanceBetween(fix.latitude, fix.longitude, place.latitude, place.longitude, result)
    return result[0]
}

@Composable
private fun PlaceDialog(
    title: String,
    name: String,
    radius: Float,
    onSave: (String, Float) -> Unit,
    onDismiss: () -> Unit,
    onMoveHere: (() -> Unit)? = null,
) {
    var text by remember { mutableStateOf(name) }
    var meters by remember { mutableFloatStateOf(radius) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it.take(32) }, singleLine = true, label = { Text(stringResource(R.string.place_name)) })
                Text(
                    stringResource(R.string.place_radius, meters.roundToInt().toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Slider(value = meters, onValueChange = { meters = (it / 10).roundToInt() * 10f }, valueRange = 50f..500f)
                if (onMoveHere != null) {
                    TextButton(onClick = onMoveHere) { Text(stringResource(R.string.place_move_here)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim(), meters) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun PlacesScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    var tick by remember { mutableIntStateOf(0) }
    val request = rememberAccessRequest { tick++ }
    val resumed = rememberOnResume { System.nanoTime() }
    val granted = remember(tick, resumed) { Access.LOCATION.granted(context) }
    val fix = remember(tick, resumed) { lastFix(context) }
    val usable = remember(tick, resumed) { Trust.currentLocation(context) }
    var locating by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<Location?>(null) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var removing by remember { mutableStateOf<Int?>(null) }

    fun locate(then: (Location) -> Unit) {
        locating = true
        failed = false
        freshFix(context) { location ->
            locating = false
            tick++
            if (location == null) failed = true else then(location)
        }
    }

    HirzPage(
        title = stringResource(R.string.places_title),
        subtitle = stringResource(R.string.places_subtitle),
        modifier = modifier,
        onBack = onBack,
    ) {
        LocationBanner(granted, request)
        if (granted) {
            SectionTitle(stringResource(R.string.fix_title))
            HirzCard {
                HirzRow(
                    title = if (fix == null) {
                        stringResource(R.string.fix_none)
                    } else {
                        stringResource(
                            R.string.fix_detail,
                            fix.accuracy.roundToInt().toString(),
                            ((System.currentTimeMillis() - fix.time) / 60_000).coerceAtLeast(0).toString(),
                        )
                    },
                    subtitle = stringResource(if (usable != null) R.string.fix_usable else R.string.fix_unusable),
                    icon = R.drawable.ic_place,
                    tone = if (usable != null) Tone.SUCCESS else Tone.WARNING,
                    trailing = {
                        IconButton(onClick = { locate {} }, enabled = !locating) {
                            Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh), tint = HirzTheme.colors.accentText)
                        }
                    },
                )
            }
        }
        SectionTitle(stringResource(R.string.places_saved))
        if (state.places.isEmpty()) {
            EmptyState(R.drawable.ic_place, stringResource(R.string.places_empty_title), stringResource(R.string.places_empty_body))
        } else {
            HirzCard {
                state.places.forEachIndexed { index, place ->
                    val inside = usable?.let { distance(it, place) <= place.radiusMeters }
                    HirzRow(
                        title = place.label,
                        subtitle = stringResource(R.string.place_radius, place.radiusMeters.roundToInt().toString()),
                        leading = {
                            StatusBadge(
                                stringResource(
                                    when (inside) {
                                        true -> R.string.place_inside
                                        false -> R.string.place_outside
                                        null -> R.string.place_unknown
                                    },
                                ),
                                if (inside == true) Tone.SUCCESS else Tone.NEUTRAL,
                            )
                        },
                        trailing = { RowActions(place.label, { editing = index }, { removing = index }) },
                    )
                }
            }
        }
        if (failed) HirzBanner(stringResource(R.string.fix_failed), tone = Tone.DANGER)
        HirzButton(
            stringResource(if (locating) R.string.locating else R.string.place_add),
            enabled = !locating,
            onClick = {
                if (!granted) request(Access.LOCATION) else locate { draft = it }
            },
            modifier = Modifier.padding(horizontal = PageGutter, vertical = 8.dp),
        )
        HirzBanner(stringResource(R.string.places_rule), title = stringResource(R.string.when_it_applies))
    }

    draft?.let { location ->
        val suggested = stringResource(R.string.place_default_name, state.places.size + 1)
        PlaceDialog(
            stringResource(R.string.place_add),
            suggested,
            150f,
            onSave = { name, radius ->
                store.addPlace(TrustedPlace(name, location.latitude, location.longitude, radius))
                draft = null
            },
            onDismiss = { draft = null },
        )
    }
    editing?.let { index ->
        val place = state.places.getOrNull(index) ?: return@let
        PlaceDialog(
            stringResource(R.string.edit_named, place.label),
            place.label,
            place.radiusMeters,
            onSave = { name, radius ->
                store.updatePlaceAt(index, place.copy(label = name, radiusMeters = radius))
                editing = null
            },
            onDismiss = { editing = null },
            onMoveHere = {
                editing = null
                locate { store.updatePlaceAt(index, place.copy(latitude = it.latitude, longitude = it.longitude)) }
            },
        )
    }
    removing?.let { index ->
        val place = state.places.getOrNull(index) ?: return@let
        ConfirmDialog(
            stringResource(R.string.remove_named, place.label),
            stringResource(R.string.place_remove_body),
            stringResource(R.string.remove),
            onConfirm = { store.removePlaceAt(index); removing = null },
            onDismiss = { removing = null },
        )
    }
}
