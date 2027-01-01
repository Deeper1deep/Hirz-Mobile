package com.deeper.hirz.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.deeper.hirz.HealthReceiver
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.service.HirzAccessibilityService

/**
 * Whether protection is really running. Looked at when Hirz or its services start and stop,
 * and about hourly by an alarm that does not wake a sleeping phone.
 */
object Health {

    enum class Problem { SERVICE_OFF, SERVICE_DISCONNECTED, LISTENER_OFF }

    private const val PREFS = "hirz.health"
    private const val KEY_TOLD = "told"
    private const val NOTIFICATION_ID = 1102

    /** Time given to Android to connect a service it has just been asked for. */
    private const val SETTLE_MS = 5_000L

    fun problems(context: Context): List<Problem> {
        val state = HirzStore.get(context).current
        // Nothing chosen to protect: nothing is missing.
        if (!state.damaged && (state.pinHash == null || state.lockedApps.isEmpty())) return emptyList()
        return buildList {
            if (!SystemAccess.isAccessibilityEnabled(context)) {
                add(Problem.SERVICE_OFF)
            } else if (!HirzAccessibilityService.connected) {
                add(Problem.SERVICE_DISCONNECTED)
            }
            val listener = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
            if (state.hideNotificationContent && !listener) add(Problem.LISTENER_OFF)
        }
    }

    /** One notification per outage, taken away when all is well again. */
    fun check(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (problems(context).isEmpty()) {
            prefs.edit().putBoolean(KEY_TOLD, false).apply()
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            return
        }
        if (prefs.getBoolean(KEY_TOLD, false)) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        CrashGuard.notifyProblem(context, NOTIFICATION_ID, R.string.health_title, R.string.health_body)
        prefs.edit().putBoolean(KEY_TOLD, true).apply()
    }

    fun checkSoon(context: Context, done: () -> Unit = {}) {
        Handler(Looper.getMainLooper()).postDelayed(
            {
                CrashGuard.run(context, "health check") { check(context) }
                done()
            },
            SETTLE_MS,
        )
    }

    fun schedule(context: Context) {
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, HealthReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)?.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            AlarmManager.INTERVAL_HOUR,
            pending,
        )
    }
}
