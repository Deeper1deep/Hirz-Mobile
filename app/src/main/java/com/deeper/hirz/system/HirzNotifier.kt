package com.deeper.hirz.system

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.deeper.hirz.MainActivity
import com.deeper.hirz.R
import com.deeper.hirz.ui.AppPrefs

/**
 * The quiet ongoing notification, which is also the way back in when the icon is hidden.
 */
@SuppressLint("MissingPermission") // guarded by canNotify()
object HirzNotifier {

    private const val CHANNEL_STATUS = "hirz_status"
    private const val STATUS_ID = 1001

    fun ensureChannels(base: Context) {
        val context = AppPrefs.localized(base)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val status = NotificationChannel(
            CHANNEL_STATUS,
            context.getString(R.string.notif_channel_status),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            description = context.getString(R.string.notif_channel_status_body)
        }
        manager.createNotificationChannel(status)
        // Earlier versions posted stand-in notices on a channel of their own.
        manager.deleteNotificationChannel("hirz_hidden")
    }

    @SuppressLint("MissingPermission")
    private fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The ongoing "protection is on" line, and the way back in with no icon. */
    @SuppressLint("MissingPermission")
    fun showStatus(base: Context, lockedCount: Int) {
        val context = AppPrefs.localized(base)
        if (!canNotify(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_hirz)
            .setContentTitle(context.getString(R.string.notif_status_title))
            .setContentText(context.getString(R.string.notif_status_text, lockedCount))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(STATUS_ID, notification) }
    }

    fun hideStatus(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(STATUS_ID) }
    }
}
