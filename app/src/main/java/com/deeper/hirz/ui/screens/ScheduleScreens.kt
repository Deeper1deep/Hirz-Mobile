package com.deeper.hirz.ui.screens

import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.data.appLabel
import com.deeper.hirz.ui.components.AppIcon
import com.deeper.hirz.ui.components.EmptyState
import com.deeper.hirz.ui.components.HirzBanner
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzOutlineButton
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.StatusBadge
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.formatMinute

/** All schedules, grouped by the app they open. */
@Composable
fun SchedulesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()

    // Redraws the badges as each minute begins, only while the screen is in front.
    var minute by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                minute = System.currentTimeMillis() / 60_000
                delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            }
        }
    }

    HirzPage(
        title = stringResource(R.string.schedules_title),
        subtitle = stringResource(R.string.schedules_subtitle),
        modifier = modifier,
        onBack = onBack,
        bottom = if (state.lockedApps.isEmpty()) {
            null
        } else {
            { HirzButton(stringResource(R.string.schedule_add), { onNavigate("schedule/*/-1") }) }
        },
    ) {
        if (state.windows.isEmpty()) {
            EmptyState(
                R.drawable.ic_clock,
                stringResource(R.string.schedules_empty_title),
                stringResource(if (state.lockedApps.isEmpty()) R.string.schedules_need_app else R.string.schedules_empty_body),
                action = if (state.lockedApps.isEmpty()) stringResource(R.string.action_add_apps) else null,
                onAction = { onNavigate("add-apps") },
            )
        }
        state.windows.groupBy { it.packageName }.forEach { (packageName, windows) ->
            val label = remember(packageName) { appLabel(context, packageName) }
            HirzCard {
                HirzRow(title = label, leading = { AppIcon(packageName, 36.dp) })
                windows.forEach { window ->
                    val overnight = window.endMinute < window.startMinute
                    val range = stringResource(
                        R.string.time_range,
                        formatMinute(context, window.startMinute),
                        formatMinute(context, window.endMinute),
                    )
                    val days = daysSummary(window)
                    val nextDay = stringResource(R.string.schedule_overnight)
                    val active = remember(window, minute) { window.activeNow() }
                    HirzRow(
                        title = range,
                        subtitle = if (overnight) "$days · $nextDay" else days,
                        stackTrailing = true,
                        trailing = {
                            StatusBadge(
                                stringResource(if (active) R.string.schedule_active else R.string.schedule_inactive),
                                if (active) Tone.SUCCESS else Tone.NEUTRAL,
                            )
                        },
                        onClick = { onNavigate("schedule/$packageName/${state.windows.indexOf(window)}") },
                    )
                }
            }
        }
        HirzBanner(stringResource(R.string.schedules_rule), title = stringResource(R.string.when_it_applies))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: Int, title: String, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial / 60,
        initialMinute = initial % 60,
        is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimeInput(state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * One schedule. [packageName] "*" means "pick the apps"; [index] is the window's
 * position in the store, or -1 for a new one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditScreen(
    packageName: String,
    index: Int,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = rememberStore()
    val state = store.observe()
    val original = remember { store.current.windows.getOrNull(index) }
    var start by rememberSaveable { mutableIntStateOf(original?.startMinute ?: (22 * 60)) }
    var end by rememberSaveable { mutableIntStateOf(original?.endMinute ?: (23 * 60)) }
    var days by rememberSaveable { mutableIntStateOf(original?.days ?: TimeWindow.ALL_DAYS) }
    var apps by rememberSaveable {
        mutableStateOf(if (packageName == "*") emptyList<String>() else listOf(packageName))
    }
    var picking by remember { mutableStateOf<Boolean?>(null) }
    val valid = days != 0 && start != end && apps.isNotEmpty()

    HirzPage(
        title = stringResource(if (original == null) R.string.schedule_add else R.string.schedule_edit),
        modifier = modifier,
        onBack = onDone,
        bottom = {
            HirzButton(
                stringResource(R.string.save),
                enabled = valid,
                onClick = {
                    original?.let { store.removeWindow(it) }
                    apps.forEach { store.addWindow(TimeWindow(it, start, end, days)) }
                    onDone()
                },
            )
        },
    ) {
        if (packageName == "*") {
            SectionTitle(stringResource(R.string.schedule_apps))
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = PageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.lockedApps.forEach { name ->
                    val label = remember(name) { appLabel(context, name) }
                    FilterChip(
                        selected = name in apps,
                        onClick = { apps = if (name in apps) apps - name else apps + name },
                        label = { Text(label) },
                        leadingIcon = { AppIcon(name, 20.dp) },
                    )
                }
            }
        }
        SectionTitle(stringResource(R.string.schedule_days))
        val names = dayNames.map { stringResource(it) }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = PageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            weekOrder().forEach { day ->
                FilterChip(
                    selected = days and (1 shl day) != 0,
                    onClick = { days = days xor (1 shl day) },
                    label = { Text(names[day]) },
                )
            }
        }
        SectionTitle(stringResource(R.string.schedule_hours))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.schedule_from),
                subtitle = formatMinute(context, start),
                icon = R.drawable.ic_clock,
                onClick = { picking = true },
            )
            HirzRow(
                title = stringResource(R.string.schedule_to),
                subtitle = formatMinute(context, end),
                icon = R.drawable.ic_clock,
                onClick = { picking = false },
            )
        }
        when {
            start == end -> HirzBanner(stringResource(R.string.schedule_same_time), tone = Tone.DANGER)
            days == 0 -> HirzBanner(stringResource(R.string.schedule_no_days), tone = Tone.DANGER)
            end < start -> HirzBanner(stringResource(R.string.schedule_overnight_explain))
        }
        HirzBanner(stringResource(R.string.schedules_rule), tone = Tone.WARNING)
        if (original != null) {
            HirzOutlineButton(
                stringResource(R.string.schedule_delete),
                { store.removeWindow(original); onDone() },
                Modifier.padding(horizontal = PageGutter, vertical = 8.dp),
            )
        }
    }

    picking?.let { isStart ->
        TimeDialog(
            if (isStart) start else end,
            stringResource(if (isStart) R.string.schedule_from else R.string.schedule_to),
            onPick = {
                if (isStart) start = it else end = it
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}
