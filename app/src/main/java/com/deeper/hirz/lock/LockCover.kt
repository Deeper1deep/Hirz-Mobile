package com.deeper.hirz.lock

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.deeper.hirz.R
import com.deeper.hirz.system.CrashGuard

/**
 * A plain sheet put over a locked app the moment it comes to the front, and taken away once
 * the lock screen has been drawn. Starting an activity takes long enough to read what is
 * behind it; adding this window does not, and it works even if Android holds the start back.
 *
 * It is an accessibility overlay, so it needs no permission. The navigation bar is left
 * free, and it never stays: if no lock screen arrives it sends the phone home.
 */
class LockCover(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val windows get() = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null
    var target = ""
        private set

    val isUp: Boolean get() = view != null

    private val giveUp = Runnable { if (LockPresence.isShowing(target)) remove() else goHome() }

    @SuppressLint("ClickableViewAccessibility")
    fun show(packageName: String, box: WindowBox? = null) {
        if (view != null) {
            // The same app again keeps the time already running, or a stream of events
            // could hold the cover up for ever.
            if (target != packageName) {
                target = packageName
                startTimer()
            }
            return
        }
        target = packageName
        CrashGuard.run(service, "lock cover") {
            val sheet = View(service)
            sheet.setBackgroundColor(service.getColor(R.color.hirz_ink))
            sheet.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            // A touch on a cover that is still here means something went wrong: leave.
            sheet.setOnClickListener { goHome() }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.OPAQUE,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                params.fitInsetsTypes = WindowInsets.Type.navigationBars()
            }
            // Behind a lock dialog the sheet is only as big as the dialog will be.
            if (box != null) {
                params.width = box.width
                params.height = box.height
                params.gravity = Gravity.TOP or Gravity.LEFT
                params.x = box.left
                params.y = box.top
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) params.fitInsetsTypes = 0
            }
            windows.addView(sheet, params)
            view = sheet
            startTimer()
        }
    }

    private fun startTimer() {
        handler.removeCallbacks(giveUp)
        handler.postDelayed(giveUp, TIMEOUT_MS)
    }

    fun remove() {
        handler.removeCallbacks(giveUp)
        val sheet = view ?: return
        view = null
        CrashGuard.run(service, "lock cover removal") { windows.removeView(sheet) }
    }

    /** Once per cover: it is taken off first, so nothing can come back through here. */
    private fun goHome() {
        if (view == null) return
        remove()
        CrashGuard.run(service, "lock cover home") {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }

    private companion object {
        const val TIMEOUT_MS = 3_000L
    }
}
