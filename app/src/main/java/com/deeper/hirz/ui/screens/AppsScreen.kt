package com.deeper.hirz.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.loadInstalledApps
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzHairline
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzWhiteLow

/**
 * The real picker: every launchable app on the device, searchable, with one
 * switch each. What is on here is exactly what the lock watches.
 */
@Composable
fun AppsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    var apps by remember { mutableStateOf(loadInstalledApps(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) apps = loadInstalledApps(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var query by remember { mutableStateOf("") }

    val visible = remember(query, apps) {
        if (query.isBlank()) {
            apps
        } else {
            apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
        }
    }
    val locked = visible.filter { it.packageName in state.lockedApps }
    val unlocked = visible.filterNot { it.packageName in state.lockedApps }

    HirzScreen(modifier) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.apps_title),
                subtitle = stringResource(
                    R.string.apps_count,
                    formatCount(state.lockedApps.size),
                    formatCount(apps.size),
                ),
            )

            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .padding(horizontal = 26.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(HirzWhiteLow)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(HirzTextMuted),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.apps_search),
                                style = MaterialTheme.typography.bodyLarge,
                                color = HirzTextFaint,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = HirzText),
                            cursorBrush = SolidColor(HirzText),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (locked.isNotEmpty()) {
                    item { SectionRow(stringResource(R.string.apps_group_protected)) }
                    items(locked, key = { it.packageName }) { app ->
                        AppRow(app = app, locked = true, onToggle = { store.setLocked(app.packageName, it) })
                    }
                }
                if (unlocked.isNotEmpty()) {
                    item { SectionRow(stringResource(R.string.apps_group_open)) }
                    items(unlocked, key = { it.packageName }) { app ->
                        AppRow(app = app, locked = false, onToggle = { store.setLocked(app.packageName, it) })
                    }
                }
                if (visible.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.apps_nothing_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = HirzTextMuted,
                            modifier = Modifier.padding(horizontal = 26.dp, vertical = 30.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(120.dp)) }
            }
        }
    }
}

@Composable
private fun SectionRow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = HirzTextFaint,
        modifier = Modifier.padding(start = 26.dp, end = 26.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun AppRow(app: InstalledApp, locked: Boolean, onToggle: (Boolean) -> Unit) {
    val icon = remember(app.packageName) {
        runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(HirzHairline))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp)),
                )
            } else {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(HirzWhiteLow),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(text = app.label, style = MaterialTheme.typography.titleMedium, color = HirzText)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (locked) {
                        stringResource(R.string.apps_locked_now)
                    } else {
                        stringResource(R.string.apps_open)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (locked) HirzText else HirzTextMuted,
                )
            }
            HirzSwitch(checked = locked, onCheckedChange = onToggle)
        }
    }
}
