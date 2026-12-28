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
 * Two notifications, both Hirz's own:
 * a quiet ongoing one that is also the way back in when the icon is hidden,
 * and a content-free notice that replaces a locked app's notification.
 */
@SuppressLint("MissingPermission") // guarded by canNotify()
object HirzNotifier {

    private const val CHANNEL_STATUS = "hirz_status"
    private const val CHANNEL_HIDDEN = "hirz_hidden"
    private const val STATUS_ID = 1001
    private const val HIDDEN_BASE = 2000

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
        val hidden = NotificationChannel(
            CHANNEL_HIDDEN,
            context.getString(R.string.notif_channel_hidden),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_hidden_body)
        }
        manager.createNotificationChannel(status)
        manager.createNotificationChannel(hidden)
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

    /**
     * Posts a notice that carries no content: the app's name and nothing else.
     * False when it cannot be shown, so the caller keeps the original.
     */
    @SuppressLint("MissingPermission")
    fun showHiddenNotice(base: Context, appLabel: String, packageName: String): Boolean = runCatching {
        val context = AppPrefs.localized(base)
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = manager.getNotificationChannel(CHANNEL_HIDDEN)
        if (!canNotify(context) || channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return false
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_HIDDEN)
            .setSmallIcon(R.drawable.ic_stat_hirz)
            .setContentTitle(appLabel)
            .setContentText(context.getString(R.string.notif_hidden_text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp(context))
            .build()
        NotificationManagerCompat.from(context)
            .notify(HIDDEN_BASE + (packageName.hashCode() and 0xFFF), notification)
        true
    }.getOrDefault(false)
}
