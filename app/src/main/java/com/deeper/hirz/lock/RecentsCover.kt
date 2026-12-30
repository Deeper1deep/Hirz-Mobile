package com.deeper.hirz.lock

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.view.WindowManager
import com.deeper.hirz.R
import com.deeper.hirz.system.CrashGuard

/**
 * Paints over the Recents previews of locked apps. One sheet covers every card, so scrolling
 * and a card leaving do not flicker. It takes no touches: a tap reaches the card below, and
 * the lock screen answers it.
 */
class RecentsCover(private val service: AccessibilityService) {

    private val windows get() = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var sheet: Sheet? = null

    val isUp: Boolean get() = sheet != null

    fun show(boxes: List<RecentsCards.Box>) {
        if (boxes.isEmpty()) return hide()
        CrashGuard.run(service, "recents cover") {
            val existing = sheet
            if (existing != null) {
                if (existing.boxes != boxes) {
                    existing.boxes = boxes
                    existing.invalidate()
                }
                return@run
            }
            val view = Sheet(service)
            view.boxes = boxes
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.TRANSLUCENT,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                params.fitInsetsTypes = 0
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            windows.addView(view, params)
            sheet = view
        }
    }

    fun hide() {
        val view = sheet ?: return
        sheet = null
        CrashGuard.run(service, "recents cover removal") { windows.removeView(view) }
    }

    @SuppressLint("ViewConstructor")
    private class Sheet(context: Context) : View(context) {

        var boxes: List<RecentsCards.Box> = emptyList()

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.hirz_ink) }
        private val corner = 18f * context.resources.displayMetrics.density
        private val origin = IntArray(2)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // The cards are given in screen coordinates; the sheet may not start at the corner.
            getLocationOnScreen(origin)
            for (box in boxes) {
                canvas.drawRoundRect(
                    RectF(
                        (box.left - origin[0]).toFloat(),
                        (box.top - origin[1]).toFloat(),
                        (box.right - origin[0]).toFloat(),
                        (box.bottom - origin[1]).toFloat(),
                    ),
                    corner,
                    corner,
                    paint,
                )
            }
        }
    }
}
