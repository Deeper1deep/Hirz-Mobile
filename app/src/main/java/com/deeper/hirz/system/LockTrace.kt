package com.deeper.hirz.system

import android.content.Context
import android.os.Build
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * What happened the last times a locked app came to the front: which app, what brought it
 * forward, whether the cover went up and how long that took, and if nothing happened, why.
 *
 * It goes to the same diagnostic file the camera writes to, so one file from the phone
 * explains both. Only package names, class names and timings are recorded; nothing is read
 * from the screen.
 */
object LockTrace {

    private const val LIMIT = 16_000
    private val NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun log(context: Context, step: String, detail: String) {
        runCatching {
            val file = IntruderCamera.logFile(context)
            file.parentFile?.mkdirs()
            val before = if (file.exists()) file.readText() else
                Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n"
            val line = NAME.format(LocalDateTime.now()) + "  " + step + ": " + detail + "\n"
            file.writeText((before + line).takeLast(LIMIT))
        }
    }
}
