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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.deeper.hirz.ui.components.HirzEmptyState
import com.deeper.hirz.ui.components.HirzFab
import com.deeper.hirz.ui.components.HirzSearchField
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * Protected applications: search, the real icons, and one switch per app.
 */
@Composable
fun ProtectedAppsScreen(
    modifier: Modifier = Modifier,
    onAddApps: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(loadInstalledApps(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) apps = loadInstalledApps(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val protectedApps = remember(apps, state.lockedApps, query) {
        apps.filter { it.packageName in state.lockedApps }
            .filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
    }

    HirzScreen(modifier) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.apps_title),
                subtitle = stringResource(
                    R.string.apps_count,
                    formatCount(state.lockedApps.size),
                    formatCount(apps.size),
                ),
            )
            Spacer(Modifier.height(16.dp))
            HirzSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.apps_search),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(12.dp))
            if (protectedApps.isEmpty()) {
                HirzEmptyState(
                    title = stringResource(R.string.apps_empty_title),
                    body = stringResource(R.string.apps_empty_body),
                )
                Spacer(Modifier.weight(1f))
                HirzFab(
                    text = stringResource(R.string.home_add_app),
                    onClick = onAddApps,
                    modifier = Modifier.padding(start = 22.dp, bottom = 110.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(protectedApps, key = { it.packageName }) { app ->
                        ProtectedAppRow(
                            app = app,
                            locked = true,
                            onToggle = { store.setLocked(app.packageName, it) },
                        )
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ProtectedAppRow(app: InstalledApp, locked: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = HirzTheme.colors
    val icon = remember(app.packageName) {
        runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
        } else {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceHigh),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = app.label, style = MaterialTheme.typography.titleMedium, color = colors.text)
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (locked) {
                    stringResource(R.string.apps_locked_now)
                } else {
                    stringResource(R.string.apps_open)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        HirzSwitch(checked = locked, onCheckedChange = onToggle)
    }
}
