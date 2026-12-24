package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzWhiteLow
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/**
 * The activity log, read straight from the store. Nothing here ever leaves the
 * device: it is a local record and the user can clear it.
 */
@Composable
fun ActivityScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val entries = state.activity

    HirzScreen(modifier) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.activity_title),
                subtitle = stringResource(R.string.activity_subtitle),
            )
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_recent_empty_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HirzTextMuted,
                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 30.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(entries, key = { it.at.toString() + (it.packageName ?: "") }) { entry ->
                        ActivityRow(entry)
                    }
                    item {
                        Spacer(Modifier.height(24.dp))
                        HirzFooterNote(stringResource(R.string.activity_footer))
                        Spacer(Modifier.height(120.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(entry: ActivityEntry) {
    val context = LocalContext.current
    val time = remember(entry.at) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.at))
    }
    val day = remember(entry.at) {
        val calendar = Calendar.getInstance().apply { timeInMillis = entry.at }
        "${calendar.get(Calendar.DAY_OF_MONTH)}/${calendar.get(Calendar.MONTH) + 1}"
    }
    val label = entry.packageName?.let { appLabel(context, it) }
    val kindText = when (entry.kind) {
        ActivityEntry.Kind.UNLOCKED -> stringResource(R.string.activity_unlocked)
        ActivityEntry.Kind.REFUSED -> stringResource(R.string.activity_refused)
        ActivityEntry.Kind.AUTO_LOCK -> stringResource(R.string.activity_autolock)
        ActivityEntry.Kind.NOTIFICATION_HIDDEN -> stringResource(R.string.activity_hidden)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    if (entry.kind == ActivityEntry.Kind.UNLOCKED) HirzPrimary else HirzWhiteLow,
                ),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = kindText, style = MaterialTheme.typography.titleMedium, color = HirzText)
            Spacer(Modifier.height(3.dp))
            Text(
                text = listOfNotNull(label, day).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = HirzTextMuted,
            )
        }
        Text(text = time, style = MaterialTheme.typography.bodySmall, color = HirzTextFaint)
    }
}
