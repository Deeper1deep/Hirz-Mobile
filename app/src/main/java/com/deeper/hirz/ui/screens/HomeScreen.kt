package com.deeper.hirz.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appIcon
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzEmptyState
import com.deeper.hirz.ui.components.HirzFab
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzShieldVisual
import com.deeper.hirz.ui.components.HirzSpacedRow
import com.deeper.hirz.ui.components.HirzStatCard
import com.deeper.hirz.ui.components.HirzStatusLine
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    protectionOn: Boolean = true,
    onOpenActivity: () -> Unit = {},
    onOpenApps: () -> Unit = {},
    onAddApps: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = stringResource(
        if (hour in 5..16) R.string.home_greeting_morning else R.string.home_greeting_evening,
    )
    val dateLine = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date())

    val startOfDay = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val today = state.activity.filter { it.at >= startOfDay }
    val unlocksToday = today.count { it.kind == ActivityEntry.Kind.UNLOCKED }
    val refused = today.count { it.kind == ActivityEntry.Kind.REFUSED }
    val hidden = today.count { it.kind == ActivityEntry.Kind.NOTIFICATION_HIDDEN }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(24.dp))
            Column(Modifier.padding(horizontal = 22.dp)) {
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_title_new),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.text,
                )
            }

            Spacer(Modifier.height(20.dp))
            HirzCard {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HirzShieldVisual(size = 96, active = protectionOn)
                    Spacer(Modifier.height(16.dp))
                    HirzStatusLine(
                        text = stringResource(
                            if (protectionOn) R.string.home_status_on else R.string.home_status_off,
                        ),
                        active = protectionOn,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(
                            R.string.home_protected_count,
                            formatCount(state.lockedApps.size),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(14.dp))
                    HirzFab(
                        text = stringResource(R.string.home_add_app),
                        onClick = onAddApps,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HirzSpacedRow(Modifier.padding(horizontal = 22.dp)) {
                HirzStatCard(
                    value = formatCount(unlocksToday),
                    label = stringResource(R.string.home_unlocks_today),
                    modifier = Modifier.weight(1f),
                )
                HirzStatCard(
                    value = formatCount(refused),
                    label = stringResource(R.string.home_stat_refused),
                    modifier = Modifier.weight(1f),
                )
                HirzStatCard(
                    value = formatCount(hidden),
                    label = stringResource(R.string.home_stat_hidden),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HirzChip(
                    text = stringResource(R.string.privacy_chip_notifications),
                    positive = state.hideNotificationContent,
                )
                HirzChip(
                    text = stringResource(R.string.privacy_chip_icon),
                    positive = state.hideIcon,
                )
                HirzChip(
                    text = stringResource(R.string.privacy_chip_auto),
                    positive = state.trustedWifi.isNotEmpty() || state.places.isNotEmpty(),
                )
            }

            if (state.lockedApps.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.home_quick_access),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    state.lockedApps.take(5).forEach { packageName ->
                        val icon = remember(packageName) {
                            appIcon(context, packageName)?.toBitmap(96, 96)?.asImageBitmap()
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(56.dp)
                                .clickable { onOpenApps() },
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                            } else {
                                Box(
                                    Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceHigh),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = appLabel(context, packageName).take(8),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_recent),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.home_see_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                    modifier = Modifier.clickable { onOpenActivity() },
                )
            }
            if (state.activity.isEmpty()) {
                HirzEmptyState(
                    title = stringResource(R.string.home_recent_empty_title),
                    body = stringResource(R.string.home_recent_empty_body),
                )
            } else {
                Spacer(Modifier.height(8.dp))
                HirzCard {
                    state.activity.take(3).forEachIndexed { index, entry ->
                        HirzRow(
                            title = entryTitle(entry),
                            subtitle = entry.packageName?.let { appLabel(context, it) },
                            divider = index != 0,
                            onClick = onOpenActivity,
                        )
                    }
                }
            }
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun entryTitle(entry: ActivityEntry): String = when (entry.kind) {
    ActivityEntry.Kind.UNLOCKED -> stringResource(R.string.activity_unlocked)
    ActivityEntry.Kind.REFUSED -> stringResource(R.string.activity_refused)
    ActivityEntry.Kind.AUTO_LOCK -> stringResource(R.string.activity_autolock)
    ActivityEntry.Kind.NOTIFICATION_HIDDEN -> stringResource(R.string.activity_hidden)
}
