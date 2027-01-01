package com.deeper.hirz.lock

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.deeper.hirz.data.HirzState
import java.util.concurrent.Executors

/**
 * Whether a trusted network, place or hour opens an app, for the accessibility service.
 * The network and the location are read on a thread of their own and kept a few seconds.
 * All calls come from the main thread, and so does [onAnswer].
 */
internal class TrustCache(private val context: Context, private val onAnswer: (String) -> Unit) {

    private class Answer(val open: Boolean, val at: Long)

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "hirz-trust").apply { isDaemon = true }
    }
    private val answers = HashMap<String, Answer>()
    private val asking = HashSet<String>()

    /** True or false, or null while it is not known yet; [onAnswer] follows. */
    fun answer(state: HirzState, packageName: String): Boolean? {
        if (!state.isLocked(packageName)) return false
        if (Trust.insideWindow(state, packageName)) return true
        val named = state.trustedWifi.any { packageName in it.packageNames && it.accessPoints.isNotEmpty() } ||
            state.places.any { packageName in it.packageNames }
        if (!named) return false
        val held = answers[packageName]
        val age = held?.let { SystemClock.elapsedRealtime() - it.at }
        if (held != null && age!! < FRESH_MS) return held.open
        ask(state, packageName)
        // A recent yes stands while it is asked again, or an app in use would be covered
        // every few seconds. A changed answer is acted on as soon as it arrives.
        return if (held != null && held.open && age!! < STANDS_MS) true else null
    }

    private fun ask(state: HirzState, packageName: String) {
        if (!asking.add(packageName)) return
        worker.execute {
            val open = runCatching {
                Trust.onTrustedWifi(context, state, packageName) || Trust.atTrustedPlace(context, state, packageName)
            }.getOrDefault(false)
            main.post {
                asking.remove(packageName)
                answers[packageName] = Answer(open, SystemClock.elapsedRealtime())
                onAnswer(packageName)
            }
        }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        worker.shutdown()
    }

    private companion object {
        const val FRESH_MS = 5_000L
        const val STANDS_MS = 30_000L
    }
}
