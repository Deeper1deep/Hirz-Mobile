package com.deeper.hirz.system

import android.content.Context

/**
 * What happened the last times a locked app came to the front: which app, what brought it
 * forward, whether the cover went up and how long that took, and if nothing happened, why.
 *
 * It goes to the same diagnostic file the camera writes to, so one file from the phone
 * explains both. Only package names, class names and timings are recorded; nothing is read
 * from the screen.
 */
object LockTrace {

    /** One writer for the file, so the camera's thread and the service cannot undo each other. */
    fun log(context: Context, step: String, detail: String) = IntruderCamera.log(context, step, detail)
}
