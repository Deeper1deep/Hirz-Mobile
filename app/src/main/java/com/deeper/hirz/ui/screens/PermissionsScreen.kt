package com.deeper.hirz.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deeper.hirz.R
import com.deeper.hirz.system.AccessState
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSoftButton
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzPrimary

/**
 * Every permission, with its real state, read again whenever the screen comes
 * back to the front after the user returns from a system settings page.
 */
@Composable
fun PermissionsScreen(modifier: Modifier = Modifier, onContinue: (() -> Unit)? = null) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var state by remember { mutableStateOf(SystemAccess.read(context)) }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state = SystemAccess.read(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { state = SystemAccess.read(context) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { state = SystemAccess.read(context) }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.permissions_title),
                subtitle = stringResource(
                    R.string.permissions_count,
                    formatCount(state.grantedCount),
                    formatCount(5),
                ),
            )

            Spacer(Modifier.height(22.dp))
            HirzCard {
                PermissionRow(
                    title = stringResource(R.string.permissions_accessibility),
                    body = stringResource(R.string.permissions_accessibility_body),
                    granted = state.accessibility,
                    letter = "\u0661",
                    divider = false,
                    onGrant = { context.startActivity(SystemAccess.accessibilitySettings(context)) },
                )
                PermissionRow(
                    title = stringResource(R.string.permissions_overlay),
                    body = stringResource(R.string.permissions_overlay_body),
                    granted = state.notificationAccess,
                    letter = "\u0662",
                    onGrant = { context.startActivity(SystemAccess.notificationSettings(context)) },
                )
                PermissionRow(
                    title = stringResource(R.string.permissions_location),
                    body = stringResource(R.string.permissions_location_body),
                    granted = state.location,
                    letter = "\u0663",
                    onGrant = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
                PermissionRow(
                    title = stringResource(R.string.permissions_battery),
                    body = stringResource(R.string.permissions_battery_body),
                    granted = state.batteryExempt,
                    letter = "\u0664",
                    onGrant = { context.startActivity(SystemAccess.batterySettings(context)) },
                )
                PermissionRow(
                    title = stringResource(R.string.permissions_admin),
                    body = stringResource(R.string.permissions_admin_body),
                    granted = state.deviceAdmin,
                    letter = "\u0665",
                    onGrant = { context.startActivity(SystemAccess.deviceAdminIntent(context)) },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(Modifier.height(16.dp))
                HirzRow(
                    title = stringResource(R.string.permissions_post_notifications),
                    subtitle = stringResource(R.string.permissions_post_notifications_body),
                    divider = false,
                    onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    trailing = { HirzChevron() },
                )
            }

            Spacer(Modifier.height(22.dp))
            HirzFooterNote(stringResource(R.string.permissions_footer))
            if (onContinue != null) {
                Spacer(Modifier.height(26.dp))
                HirzSoftButton(
                    text = stringResource(R.string.permissions_continue),
                    onClick = onContinue,
                    modifier = Modifier
                        .padding(horizontal = 26.dp)
                        .fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    body: String,
    granted: Boolean,
    letter: String,
    divider: Boolean = true,
    onGrant: () -> Unit,
) {
    HirzRow(
        title = title,
        subtitle = body,
        leading = { HirzTile(letter = letter) },
        divider = divider,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (granted) {
                    Text(
                        text = stringResource(R.string.permissions_granted),
                        style = MaterialTheme.typography.labelLarge,
                        color = HirzPrimary,
                    )
                } else {
                    HirzSoftButton(
                        text = stringResource(R.string.permissions_grant),
                        onClick = onGrant,
                    )
                }
            }
        },
        onClick = if (granted) null else onGrant,
    )
}

@Suppress("unused")
private fun AccessState.summary(): String =
    "accessibility=$accessibility notification=$notificationAccess location=$location " +
        "battery=$batteryExempt admin=$deviceAdmin"
