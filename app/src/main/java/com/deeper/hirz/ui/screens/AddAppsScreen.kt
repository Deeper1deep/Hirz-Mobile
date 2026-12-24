package com.deeper.hirz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.loadInstalledApps
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSearchField
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzTheme

/**
 * Add applications: search, multi-select, a live counter and one action that
 * protects everything selected.
 */
@Composable
fun AddAppsScreen(
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val apps = remember { loadInstalledApps(context) }

    val visible = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query.trim(), true) }
    }

    HirzScreen(modifier) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.add_apps_title),
                subtitle = stringResource(R.string.add_apps_subtitle),
            )
            Spacer(Modifier.height(16.dp))
            HirzSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.apps_search),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            if (selected.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.add_apps_selected,
                            formatCount(selected.size),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.add_apps_clear),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.clickable { selected = emptySet() },
                    )
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(visible, key = { it.packageName }) { app ->
                    AddAppRow(
                        app = app,
                        alreadyLocked = app.packageName in state.lockedApps,
                        selected = app.packageName in selected,
                        onToggle = {
                            selected = if (app.packageName in selected) {
                                selected - app.packageName
                            } else {
                                selected + app.packageName
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
            HirzPrimaryButton(
                text = stringResource(R.string.add_apps_confirm),
                enabled = selected.isNotEmpty(),
                onClick = {
                    selected.forEach { store.setLocked(it, true) }
                    selected = emptySet()
                    onDone()
                },
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
private fun AddAppRow(
    app: InstalledApp,
    alreadyLocked: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val colors = HirzTheme.colors
    val icon = remember(app.packageName) {
        runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !alreadyLocked) { onToggle() }
            .padding(horizontal = 22.dp, vertical = 10.dp),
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
                    .background(colors.surfaceHigh),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = app.label, style = MaterialTheme.typography.titleMedium, color = colors.text)
            if (alreadyLocked) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.add_apps_already),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    when {
                        alreadyLocked -> colors.accent.copy(alpha = 0.4f)
                        selected -> colors.accent
                        else -> colors.surfaceHigh
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected || alreadyLocked) {
                Text(
                    text = "\u2713",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onAccent,
                )
            }
        }
    }
}
