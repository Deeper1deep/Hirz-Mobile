package com.deeper.hirz.ui.screens

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.EmptyState
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SearchField
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.ToggleRow
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.formatMinute
import com.deeper.hirz.ui.theme.HirzTheme

private enum class AppFilter(val label: Int, val matches: (InstalledApp, Set<String>) -> Boolean) {
    ALL(R.string.filter_all, { _, _ -> true }),
    PROTECTED(R.string.filter_protected, { app, locked -> app.packageName in locked }),
    SOCIAL(R.string.filter_social, { app, _ -> app.category == ApplicationInfo.CATEGORY_SOCIAL }),
    GAMES(R.string.filter_games, { app, _ -> app.category == ApplicationInfo.CATEGORY_GAME }),
    MEDIA(
        R.string.filter_media,
        { app, _ ->
            app.category == ApplicationInfo.CATEGORY_IMAGE ||
                app.category == ApplicationInfo.CATEGORY_VIDEO ||
                app.category == ApplicationInfo.CATEGORY_AUDIO
        },
    ),
}

@Composable
private fun Loading() {
    val description = stringResource(R.string.loading)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = description })
    }
}

@Composable
fun AppsScreen(
    modifier: Modifier = Modifier,
    preloaded: List<InstalledApp>? = null,
    onOpenApp: (String) -> Unit = {},
    onAddApps: () -> Unit = {},
) {
    val store = rememberStore()
    val state = store.observe()
    val apps = rememberApps(preloaded)
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    val count = state.lockedApps.size

    HirzPage(
        title = stringResource(R.string.nav_apps),
        subtitle = pluralStringResource(R.plurals.apps_protected, count, count),
        modifier = modifier,
        scroll = false,
        bottom = { HirzOutlineButton(stringResource(R.string.select_multiple), onAddApps) },
    ) {
        SearchField(query, { query = it }, stringResource(R.string.apps_search))
        if (apps == null) {
            Loading()
            return@HirzPage
        }
        // A category chip only appears when some installed app belongs to it.
        val filters = remember(apps) {
            AppFilter.entries.filter { f -> f.ordinal < 2 || apps.any { f.matches(it, emptySet()) } }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = PageGutter, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach { item ->
                FilterChip(selected = filter == item, onClick = { filter = item }, label = { Text(stringResource(item.label)) })
            }
        }
        val visible = apps.filter {
            filter.matches(it, state.lockedApps) && it.label.contains(query.trim(), ignoreCase = true)
        }
        if (visible.isEmpty()) {
            if (query.isBlank() && filter == AppFilter.PROTECTED) {
                EmptyState(
                    R.drawable.ic_lock,
                    stringResource(R.string.apps_empty_title),
                    stringResource(R.string.apps_empty_body),
                    action = stringResource(R.string.action_add_apps),
                    onAction = onAddApps,
                )
            } else {
                EmptyState(R.drawable.ic_search, stringResource(R.string.apps_none_title), stringResource(R.string.apps_none_body))
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(visible, key = { it.packageName }) { app ->
                    val locked = app.packageName in state.lockedApps
                    val switchLabel = stringResource(R.string.lock_app_named, app.label)
                    HirzRow(
                        title = app.label,
                        subtitle = stringResource(if (locked) R.string.app_locked else R.string.app_unlocked),
                        leading = { AppIcon(app.packageName) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                        trailing = {
                            HirzSwitch(
                                locked,
                                { store.setLocked(app.packageName, it) },
                                Modifier.semantics { contentDescription = switchLabel },
                            )
                        },
                        onClick = { onOpenApp(app.packageName) },
                    )
                }
            }
        }
    }
}

/** Pick several apps and protect them in one action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddAppsScreen(
    modifier: Modifier = Modifier,
    preloaded: List<InstalledApp>? = null,
    onBack: (() -> Unit)? = null,
    onDone: () -> Unit = {},
) {
    val store = rememberStore()
    val state = store.observe()
    val apps = rememberApps(preloaded)
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }

    HirzPage(
        title = stringResource(R.string.add_title),
        subtitle = stringResource(R.string.add_subtitle),
        modifier = modifier,
        onBack = onBack,
        scroll = false,
        bottom = {
            HirzButton(
                if (selected.isEmpty()) {
                    stringResource(R.string.add_confirm_none)
                } else {
                    stringResource(R.string.add_confirm, formatCount(selected.size))
                },
                enabled = selected.isNotEmpty(),
                onClick = {
                    selected.forEach { store.setLocked(it, true) }
                    selected = emptyList()
                    onDone()
                },
            )
        },
    ) {
        SearchField(query, { query = it }, stringResource(R.string.apps_search))
        if (apps == null) {
            Loading()
            return@HirzPage
        }
        val visible = apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
        val selectable = visible.map { it.packageName }.filter { it !in state.lockedApps }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = PageGutter - 8.dp)) {
            TextButton(onClick = { selected = (selected + selectable).distinct() }, enabled = selectable.isNotEmpty()) {
                Text(stringResource(R.string.select_all))
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { selected = emptyList() }, enabled = selected.isNotEmpty()) {
                Text(stringResource(R.string.select_clear))
            }
        }
        if (visible.isEmpty()) {
            EmptyState(R.drawable.ic_search, stringResource(R.string.apps_none_title), stringResource(R.string.apps_none_body))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(visible, key = { it.packageName }) { app ->
                    val already = app.packageName in state.lockedApps
                    val checked = already || app.packageName in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, enabled = !already, role = Role.Checkbox) {
                                selected = if (it) selected + app.packageName else selected - app.packageName
                            }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = PageGutter, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app.packageName)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium, color = HirzTheme.colors.text)
                            if (already) {
                                Text(stringResource(R.string.add_already), style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
                            }
                        }
                        Checkbox(checked = checked, onCheckedChange = null, enabled = !already)
                    }
                }
            }
        }
    }
}

/** Everything Hirz does for one app. Global settings are shown as such, not as per-app ones. */
@Composable
fun AppDetailScreen(
    packageName: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    val label = remember(packageName) { appLabel(context, packageName) }
    val locked = packageName in state.lockedApps
    val windows = state.windows.filter { it.packageName == packageName }

    HirzPage(title = null, modifier = modifier, onBack = onBack) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(packageName, 80.dp)
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.headlineSmall, color = HirzTheme.colors.text)
            Text(packageName, style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
        }
        HirzCard {
            ToggleRow(
                stringResource(R.string.detail_lock),
                locked,
                { store.setLocked(packageName, it) },
                subtitle = stringResource(if (locked) R.string.detail_lock_on else R.string.detail_lock_off),
                icon = R.drawable.ic_lock,
            )
        }
        SectionTitle(stringResource(R.string.notifications_title))
        HirzCard {
            val hidden = locked && state.hideNotificationContent && packageName !in state.notificationExceptions
            HirzRow(
                title = stringResource(R.string.detail_notifications),
                subtitle = stringResource(R.string.detail_notifications_global),
                icon = R.drawable.ic_bell,
                trailing = {
                    StatusBadge(
                        stringResource(if (hidden) R.string.state_hidden else R.string.state_shown),
                        if (hidden) Tone.SUCCESS else Tone.NEUTRAL,
                    )
                },
                onClick = { onNavigate("notifications") },
            )
        }
        SectionTitle(stringResource(R.string.detail_schedule))
        HirzCard {
            if (windows.isEmpty()) {
                HirzRow(title = stringResource(R.string.detail_no_schedule), icon = R.drawable.ic_clock)
            }
            windows.forEach { window ->
                HirzRow(
                    title = stringResource(
                        R.string.time_range,
                        formatMinute(context, window.startMinute),
                        formatMinute(context, window.endMinute),
                    ),
                    subtitle = daysSummary(window),
                    icon = R.drawable.ic_clock,
                    onClick = { onNavigate("schedule/$packageName/${state.windows.indexOf(window)}") },
                )
            }
            HirzRow(
                title = stringResource(R.string.schedule_add),
                icon = R.drawable.ic_plus,
                tone = Tone.ACCENT,
                onClick = { onNavigate("schedule/$packageName/-1") },
            )
        }
        SectionTitle(stringResource(R.string.detail_conditions))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.wifi_title),
                subtitle = pluralStringResource(R.plurals.networks, state.trustedWifi.size, state.trustedWifi.size),
                icon = R.drawable.ic_wifi,
                onClick = { onNavigate("wifi") },
            )
            HirzRow(
                title = stringResource(R.string.places_title),
                subtitle = pluralStringResource(R.plurals.places, state.places.size, state.places.size),
                icon = R.drawable.ic_place,
                onClick = { onNavigate("places") },
            )
        }
    }
}
