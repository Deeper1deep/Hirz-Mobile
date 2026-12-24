package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzEmptyState
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSpacedRow
import com.deeper.hirz.ui.components.HirzStatCard
import com.deeper.hirz.ui.components.HirzStatusLine
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextDim
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    protectionOn: Boolean = true,
    onOpenActivity: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greetingRes =
        if (hour in 5..16) R.string.home_greeting_morning else R.string.home_greeting_evening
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

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(34.dp))
            Column(Modifier.padding(horizontal = 26.dp)) {
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HirzTextFaint,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(greetingRes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = HirzText,
                )
                Spacer(Modifier.height(14.dp))
                HirzStatusLine(
                    text = stringResource(
                        if (protectionOn) R.string.home_status_on else R.string.home_status_off,
                    ),
                    active = protectionOn,
                )
            }

            Spacer(Modifier.height(38.dp))
            HirzCard {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 26.dp)) {
                    Text(
                        text = formatCount(state.lockedApps.size),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 68.sp,
                            lineHeight = 72.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2).sp,
                        ),
                        color = HirzText,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.home_protected),
                        style = MaterialTheme.typography.titleMedium,
                        color = HirzTextDim,
                    )
                    Spacer(Modifier.height(22.dp))
                    Row {
                        Text(
                            text = formatCount(unlocksToday),
                            style = MaterialTheme.typography.titleMedium,
                            color = HirzText,
                        )
                        Text(
                            text = " " + stringResource(R.string.home_unlocks_today),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HirzTextMuted,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = formatCount(refused),
                            style = MaterialTheme.typography.titleMedium,
                            color = HirzText,
                        )
                        Text(
                            text = " " + stringResource(R.string.home_refused_today),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HirzTextMuted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HirzSpacedRow(Modifier.padding(horizontal = 26.dp)) {
                HirzStatCard(
                    value = formatCount(today.count { it.kind == ActivityEntry.Kind.NOTIFICATION_HIDDEN }),
                    label = stringResource(R.string.home_stat_hidden),
                    modifier = Modifier.weight(1f),
                )
                HirzStatCard(
                    value = formatCount(refused),
                    label = stringResource(R.string.home_stat_refused),
                    modifier = Modifier.weight(1f),
                )
            }

            HirzSectionLabel(stringResource(R.string.home_recent))
            if (state.activity.isEmpty()) {
                HirzEmptyState(
                    title = stringResource(R.string.home_recent_empty_title),
                    body = stringResource(R.string.home_recent_empty_body),
                )
            } else {
                HirzCard {
                    state.activity.take(3).forEachIndexed { index, entry ->
                        HirzRow(
                            title = entryTitle(entry),
                            subtitle = entry.packageName?.let { appLabel(context, it) },
                            leading = {
                                HirzTile(
                                    letter = entry.packageName?.let { appLabel(context, it).take(1) }
                                        ?: "\u2022",
                                )
                            },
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
