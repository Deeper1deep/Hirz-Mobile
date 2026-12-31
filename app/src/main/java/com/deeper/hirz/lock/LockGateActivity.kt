package com.deeper.hirz.lock

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager

/**
 * The lock for a protected system window that does not fill the screen: the installer's or
 * the permission controller's dialog. It is the lock screen, as a dialog laid over that
 * window. Being an activity, it can ask for the fingerprint, which a sheet drawn by the
 * accessibility service cannot. As a dialog it takes every touch, inside and out, so the
 * page behind it cannot be used.
 */
class LockGateActivity : LockActivity() {

    override val fitContent: Boolean get() = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!isFinishing) place(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        place(intent)
    }

    private fun place(from: Intent) {
        val box = from.getIntArrayExtra(EXTRA_BOX)?.takeIf { it.size == 4 } ?: return
        setFinishOnTouchOutside(false)
        val params = window.attributes
        params.gravity = Gravity.TOP or Gravity.LEFT
        params.x = box[0]
        params.y = box[1]
        params.width = box[2] - box[0]
        params.height = box[3] - box[1]
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) params.fitInsetsTypes = 0
        window.attributes = params
    }

    /** A dialog that cannot be built must not leave the page usable: the full screen takes over. */
    override fun failOpen(error: Throwable) {
        val full = fullScreen(this, intent.getStringExtra(EXTRA_PACKAGE).orEmpty())
        if (runCatching { startActivity(full) }.isFailure) return super.failOpen(error)
        finish()
    }

    companion object {
        const val EXTRA_BOX = "com.deeper.hirz.extra.BOX"

        fun dialog(context: Context, packageName: String, box: WindowBox): Intent =
            intent(context, LockGateActivity::class.java, packageName)
                .putExtra(EXTRA_BOX, intArrayOf(box.left, box.top, box.right, box.bottom))

        fun fullScreen(context: Context, packageName: String): Intent =
            intent(context, LockActivity::class.java, packageName)

        private fun intent(context: Context, target: Class<*>, packageName: String) =
            Intent(context, target)
                .putExtra(EXTRA_PACKAGE, packageName)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
    }
}
