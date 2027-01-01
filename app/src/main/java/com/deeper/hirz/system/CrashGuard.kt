package com.deeper.hirz.system

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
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
 * Makes sure no failure goes unnoticed. No failure turns the lock off.
 *
 * Every report is a text file in Hirz's own storage: nothing leaves the phone unless the
 * owner shares it. A failure stays on Hirz's home screen until he dismisses it, and three
 * crashes inside a minute also put up a notification.
 */
object CrashGuard {

    private const val PREFS = "hirz.crash"
    private const val KEY_TIMES = "times"
    private const val KEY_TROUBLE = "trouble"
    private const val CHANNEL = "hirz_problem"
    private const val REPORT_ID = 1100
    private const val TROUBLE_ID = 1101
    private const val MAX_CRASHES = 3
    private const val WINDOW_MS = 60_000L
    private const val MAX_HANDLED_REPORTS = 5
    private const val MAX_KEPT_REPORTS = 5
    private const val FOLDER = "crash"

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    /** Handled failures already reported by this process, so a repeating one cannot fill the storage. */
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
        runCatching { prefs(context).edit().putBoolean(KEY_TROUBLE, true).commit() }
        runCatching {
            val signature = where + "|" + error.javaClass.name + "|" + error.stackTrace.firstOrNull()
            if (reported.size < MAX_HANDLED_REPORTS && reported.add(signature)) report(context, where, error)
        }
    }

    /**
     * Remembers one crash. At the third inside a minute the owner is told; the lock stays on.
     */
    fun countCrash(context: Context) {
        val prefs = prefs(context)
        val now = clock()
        // Time since boot starts over on a restart, so anything "later than now" is old.
        val recent = prefs.getString(KEY_TIMES, "").orEmpty()
            .split(',')
            .mapNotNull { it.toLongOrNull() }
            .filter { it <= now && now - it < WINDOW_MS } + now
        prefs.edit()
            .putString(KEY_TIMES, recent.takeLast(MAX_CRASHES).joinToString(","))
            .putBoolean(KEY_TROUBLE, true)
            .commit()
        if (recent.size >= MAX_CRASHES) runCatching { notifyProblem(context) }
    }

    /** True from a failure until the owner dismisses it on the home screen. */
    fun hasTrouble(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_TROUBLE, false) }.getOrDefault(false)

    fun dismiss(context: Context) {
        runCatching {
            prefs(context).edit().putBoolean(KEY_TROUBLE, false).commit()
            NotificationManagerCompat.from(context).cancel(TROUBLE_ID)
        }
    }

    /** The saved reports, newest last. */
    private fun folder(context: Context) = File(context.filesDir, FOLDER)

    /** The share sheet for the newest report, or null with none saved. */
    fun shareLatest(context: Context): Intent? = runCatching {
        val file = folder(context).listFiles().orEmpty().maxByOrNull { it.name } ?: return null
        share(context, FileProvider.getUriForFile(context, context.packageName + ".updates", file))
    }.getOrNull()

    private fun share(context: Context, uri: Uri): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, null)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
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

    private fun write(context: Context, name: String, text: String): Uri? = runCatching {
        val folder = folder(context).apply { mkdirs() }
        folder.listFiles().orEmpty().sortedBy { it.name }.dropLast(MAX_KEPT_REPORTS - 1).forEach { it.delete() }
        val file = File(folder, name)
        file.writeText(text)
        FileProvider.getUriForFile(context, context.packageName + ".updates", file)
    }.getOrNull()

    @SuppressLint("MissingPermission") // checked in post()
    private fun notifyReport(context: Context, uri: Uri) =
        post(context, REPORT_ID, R.string.crash_title, R.string.crash_body, share(context, uri))

    /** The one notification that says something is wrong with Hirz itself. */
    fun notifyProblem(
        context: Context,
        id: Int = TROUBLE_ID,
        title: Int = R.string.trouble_title,
        body: Int = R.string.trouble_body,
    ) {
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        post(context, id, title, body, open)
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
