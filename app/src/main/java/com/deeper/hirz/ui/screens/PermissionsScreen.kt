package com.deeper.hirz.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSoftButton
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme

private data class PermissionStep(
    val titleRes: Int,
    val bodyRes: Int,
    val letter: String,
    val granted: (android.content.Context) -> Boolean,
    val open: (android.content.Context) -> Unit,
)

/**
 * The permission wizard: one permission at a time, its real state, and the
 * system screen that grants it. Nothing is ever shown as granted before the
 * system confirms it.
 */
@Composable
fun PermissionsScreen(modifier: Modifier = Modifier, onContinue: (() -> Unit)? = null) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var state by remember { mutableStateOf(SystemAccess.read(context)) }
    var step by remember { mutableStateOf(0) }
    val colors = HirzTheme.colors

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

    val steps = listOf(
        PermissionStep(
            R.string.permissions_accessibility,
            R.string.permissions_accessibility_body,
            com.deeper.hirz.ui.formatCount(1),
            { SystemAccess.isAccessibilityEnabled(it) },
            { it.startActivity(SystemAccess.accessibilitySettings(it)) },
        ),
        PermissionStep(
            R.string.permissions_overlay,
            R.string.permissions_overlay_body,
            com.deeper.hirz.ui.formatCount(2),
            { SystemAccess.read(it).notificationAccess },
            { it.startActivity(SystemAccess.notificationSettings(it)) },
        ),
        PermissionStep(
            R.string.permissions_location,
            R.string.permissions_location_body,
            com.deeper.hirz.ui.formatCount(3),
            { SystemAccess.hasLocation(it) },
            {
                // Handled by the launcher below; this fallback opens app settings.
                it.startActivity(SystemAccess.accessibilitySettings(it))
            },
        ),
        PermissionStep(
            R.string.permissions_battery,
            R.string.permissions_battery_body,
            com.deeper.hirz.ui.formatCount(4),
            { SystemAccess.isBatteryExempt(it) },
            { it.startActivity(SystemAccess.batterySettings(it)) },
        ),
        PermissionStep(
            R.string.permissions_admin,
            R.string.permissions_admin_body,
            com.deeper.hirz.ui.formatCount(5),
            { SystemAccess.isDeviceAdmin(it) },
            { it.startActivity(SystemAccess.deviceAdminIntent(it)) },
        ),
    )

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.permissions_title),
                subtitle = stringResource(
                    R.string.permissions_count,
                    formatCount(state.grantedCount),
                    formatCount(5),
                ),
            )

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                repeat(steps.size) { index ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (index <= step) colors.accent else colors.surfaceHigh,
                            ),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            val current = steps[step.coerceIn(0, steps.size - 1)]
            val granted = current.granted(context)
            HirzCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HirzTile(letter = current.letter, tinted = granted)
                        Spacer(Modifier.padding(6.dp))
                        Text(
                            text = stringResource(current.titleRes),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text,
                        )
                        Spacer(Modifier.weight(1f))
                        HirzChip(
                            text = stringResource(
                                if (granted) R.string.permissions_granted
                                else R.string.permissions_pending,
                            ),
                            positive = granted,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(current.bodyRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row {
                        HirzSoftButton(
                            text = stringResource(R.string.permissions_open_settings),
                            onClick = {
                                when (step) {
                                    2 -> locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                    else -> current.open(context)
                                }
                            },
                        )
                        if (step == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Spacer(Modifier.padding(4.dp))
                            HirzSoftButton(
                                text = stringResource(R.string.permissions_post_notifications),
                                onClick = {
                                    notificationLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
            ) {
                if (step > 0) {
                    HirzSoftButton(
                        text = stringResource(R.string.permissions_back),
                        onClick = { step -= 1 },
                    )
                }
                Spacer(Modifier.weight(1f))
                if (step < steps.size - 1) {
                    HirzSoftButton(
                        text = stringResource(R.string.permissions_next),
                        onClick = { step += 1 },
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            HirzFooterNote(
                text = stringResource(R.string.permissions_footer),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            if (onContinue != null) {
                Spacer(Modifier.height(20.dp))
                HirzPrimaryButton(
                    text = stringResource(R.string.permissions_continue),
                    onClick = onContinue,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}
