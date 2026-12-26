package com.deeper.hirz.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deeper.hirz.R
import com.deeper.hirz.data.ActivityEntry
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.data.InstalledApp
import com.deeper.hirz.data.TimeWindow
import com.deeper.hirz.data.loadInstalledApps
import com.deeper.hirz.ui.components.OnResume
import com.deeper.hirz.ui.components.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun rememberStore(): HirzStore {
    val context = LocalContext.current
    return remember { HirzStore.get(context) }
}

@Composable
fun HirzStore.observe(): HirzState {
    val state by state.collectAsStateWithLifecycle()
    return state
}

/** The installed apps, loaded off the main thread; null while loading. */
@Composable
fun rememberApps(preloaded: List<InstalledApp>?): List<InstalledApp>? {
    if (preloaded != null) return preloaded
    val context = LocalContext.current.applicationContext
    var tick by remember { mutableStateOf(0) }
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    OnResume { tick++ }
    androidx.compose.runtime.LaunchedEffect(tick) {
        apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
    }
    return apps
}

fun eventTitle(kind: ActivityEntry.Kind): Int = when (kind) {
    ActivityEntry.Kind.UNLOCKED -> R.string.activity_unlocked
    ActivityEntry.Kind.REFUSED -> R.string.activity_refused
    ActivityEntry.Kind.AUTO_LOCK -> R.string.activity_autolock
    ActivityEntry.Kind.NOTIFICATION_HIDDEN -> R.string.activity_hidden
}

fun eventIcon(kind: ActivityEntry.Kind): Int = when (kind) {
    ActivityEntry.Kind.UNLOCKED -> R.drawable.ic_check
    ActivityEntry.Kind.REFUSED -> R.drawable.ic_warning
    ActivityEntry.Kind.AUTO_LOCK -> R.drawable.ic_lock
    ActivityEntry.Kind.NOTIFICATION_HIDDEN -> R.drawable.ic_bell
}

fun eventTone(kind: ActivityEntry.Kind): Tone = when (kind) {
    ActivityEntry.Kind.UNLOCKED -> Tone.SUCCESS
    ActivityEntry.Kind.REFUSED -> Tone.DANGER
    else -> Tone.NEUTRAL
}

/** Monday is bit 0 in the mask. */
val dayNames = listOf(
    R.string.day_mon, R.string.day_tue, R.string.day_wed, R.string.day_thu,
    R.string.day_fri, R.string.day_sat, R.string.day_sun,
)

/** Mask indexes in the order the person's week runs. */
fun weekOrder(): List<Int> {
    val first = (Calendar.getInstance().firstDayOfWeek + 5) % 7
    return (0 until 7).map { (first + it) % 7 }
}

@Composable
fun daysSummary(window: TimeWindow): String = if (window.days == TimeWindow.ALL_DAYS) {
    stringResource(R.string.days_every)
} else {
    window.dayLabels(LocalConfiguration.current.locales[0], weekOrder())
}

fun TimeWindow.activeNow(): Boolean {
    val calendar = Calendar.getInstance()
    val minute = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    return covers(minute, (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7)
}
