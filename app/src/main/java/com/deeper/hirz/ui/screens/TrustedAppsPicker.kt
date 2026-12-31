package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.loadInstalledApps
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.theme.HirzTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Which locked apps a trusted network or place opens. Apps that are not protected are
 * listed but cannot be chosen.
 */
@Composable
fun TrustedAppsPicker(
    state: HirzState,
    selected: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val apps by produceState(emptyList<InstalledApp>()) {
        value = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }
    var chosen by remember { mutableStateOf(selected.filter(state::isLocked).toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.trust_apps_title)) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.trust_apps_selected, chosen.size), style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { chosen = chosen + apps.map { it.packageName }.filter(state::isLocked) }) {
                        Text(stringResource(R.string.trust_apps_select_all_locked))
                    }
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    // Protected apps first, so there is nothing to scroll for.
                    items(apps.sortedByDescending { state.isLocked(it.packageName) }, key = { it.packageName }) { app ->
                        val protected = state.isLocked(app.packageName)
                        val on = app.packageName in chosen
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .testTag("trust-${app.packageName}")
                                .toggleable(on, enabled = protected, role = Role.Checkbox) {
                                    chosen = if (it) chosen + app.packageName else chosen - app.packageName
                                }
                                .padding(vertical = 8.dp),
                            Arrangement.spacedBy(12.dp),
                            Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, 36.dp)
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                if (!protected) {
                                    Text(
                                        stringResource(R.string.trust_apps_not_protected),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HirzTheme.colors.textSecondary,
                                    )
                                }
                            }
                            Checkbox(checked = on, onCheckedChange = null, enabled = protected)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(chosen) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
