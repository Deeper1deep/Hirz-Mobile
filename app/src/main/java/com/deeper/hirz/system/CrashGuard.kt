package com.deeper.hirz.system

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.deeper.hirz.BuildConfig
import com.deeper.hirz.MainActivity
import com.deeper.hirz.R
import com.deeper.hirz.ui.AppPrefs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale

/**
 * Makes sure no failure goes unnoticed, and none can keep the owner out of the phone.
 *
 * Every report is a text file on the phone itself: nothing is sent anywhere. Three crashes
 * inside a minute pause the lock until Hirz is opened again.
 */
object CrashGuard {

    private const val PREFS = "hirz.crash"
    private const val KEY_TIMES = "times"
    private const val KEY_PAUSED = "paused"
    private const val CHANNEL = "hirz_problem"
    private const val REPORT_ID = 1100
    private const val PAUSED_ID = 1101
    private const val MAX_CRASHES = 3
    private const val WINDOW_MS = 60_000L
    private const val MAX_HANDLED_REPORTS = 5

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    /** Handled failures already reported by this process, so a repeating one cannot flood Downloads. */
    private val reported: MutableSet<String> = Collections.synchronizedSet(HashSet())

    /** Records anything nothing else caught, then lets Android end the process as usual. */
    fun install(context: Context) {
        val app = context.applicationContext ?: context
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // A crash must not leave the phone silenced.
            runCatching { DuressQuiet.restore(app) }
            runCatching { countCrash(app) }
            runCatching { report(app, "uncaught on " + thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Runs [block]; an unexpected failure is reported and swallowed. */
    inline fun run(context: Context, where: String, block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            handled(context, where, error)
        }
    }

    fun handled(context: Context, where: String, error: Throwable) {
        runCatching {
            val signature = where + "|" + error.javaClass.name + "|" + error.stackTrace.firstOrNull()
            if (reported.size < MAX_HANDLED_REPORTS && reported.add(signature)) report(context, where, error)
        }
    }

    /** Remembers one crash, and pauses the lock at the third inside a minute. */
    fun countCrash(context: Context) {
        val prefs = prefs(context)
        val now = clock()
        // Time since boot starts over on a restart, so anything "later than now" is old.
        val recent = prefs.getString(KEY_TIMES, "").orEmpty()
            .split(',')
            .mapNotNull { it.toLongOrNull() }
            .filter { it <= now && now - it < WINDOW_MS } + now
        val pause = recent.size >= MAX_CRASHES
        val editor = prefs.edit().putString(KEY_TIMES, recent.takeLast(MAX_CRASHES).joinToString(","))
        if (pause) editor.putBoolean(KEY_PAUSED, true)
        editor.commit()
        if (pause) runCatching { notifyPaused(context) }
    }

    fun isPaused(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_PAUSED, false) }.getOrDefault(false)

    /** The owner opened Hirz: protection starts again. */
    fun appOpened(context: Context) {
        runCatching {
            prefs(context).edit().clear().commit()
            NotificationManagerCompat.from(context).cancel(PAUSED_ID)
        }
    }

    @VisibleForTesting
    internal fun forgetReported() = reported.clear()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun report(context: Context, where: String, error: Throwable) {
        val now = Date()
        val name = "Hirz-crash-" + SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(now) + ".txt"
        val text = buildString {
            appendLine("Hirz " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
            appendLine("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine(Build.MANUFACTURER + " " + Build.MODEL)
            appendLine(now.toString())
            appendLine("Where: " + where)
            appendLine()
            append(error.stackTraceToString())
        }
        val uri = write(context, name, text) ?: return
        notifyReport(context, uri)
    }

    /** Downloads on Android 10 and later; before that, Hirz's own external folder. */
    private fun write(context: Context, name: String, text: String): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val downloaded = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
                resolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
                uri
            }.getOrNull()
            if (downloaded != null) return downloaded
        }
        return runCatching {
            val folder = File(context.getExternalFilesDir(null), "crash").apply { mkdirs() }
            val file = File(folder, name)
            file.writeText(text)
            FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        }.getOrNull()
    }

    @SuppressLint("MissingPermission") // checked in post()
    private fun notifyReport(context: Context, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        val chooser = Intent.createChooser(send, null)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        post(context, REPORT_ID, R.string.crash_title, R.string.crash_body, chooser)
    }

    private fun notifyPaused(context: Context) {
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        post(context, PAUSED_ID, R.string.paused_title, R.string.paused_body, open)
    }

    @SuppressLint("MissingPermission")
    private fun post(base: Context, id: Int, title: Int, body: Int, tap: Intent) {
        val context = runCatching { AppPrefs.localized(base) }.getOrDefault(base)
        val notifications = NotificationManagerCompat.from(context)
        if (!notifications.areNotificationsEnabled()) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.notif_channel_problem),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val pending = PendingIntent.getActivity(
            context,
            id,
            tap,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        notifications.notify(
            id,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_hirz)
                .setContentTitle(context.getString(title))
                .setContentText(context.getString(body))
                .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(body)))
                .setContentIntent(pending)
                .setAutoCancel(id == REPORT_ID)
                .setSilent(true)
                .build(),
        )
    }
}
