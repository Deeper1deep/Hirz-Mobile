package com.deeper.hirz.system

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.annotation.VisibleForTesting
import com.deeper.hirz.R

/**
 * The fingerprint check, straight from the platform: the system's own prompt on
 * Android 9 and later, and a small dialog over the sensor on 8.0 and 8.1.
 */
object Fingerprint {

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission", "NewApi")
    fun available(activity: Activity): Boolean = runCatching {
        when {
            Build.VERSION.SDK_INT >= 30 ->
                activity.getSystemService(BiometricManager::class.java)
                    ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
            Build.VERSION.SDK_INT == 29 ->
                activity.getSystemService(BiometricManager::class.java)
                    ?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            else -> {
                val manager = activity.getSystemService(FingerprintManager::class.java)
                manager != null && manager.isHardwareDetected && manager.hasEnrolledFingerprints()
            }
        }
    }.getOrDefault(false)

    /** What puts the check on screen. A test swaps it to see whether one was asked for. */
    @VisibleForTesting
    internal var show: (Activity, CancellationSignal, () -> Unit) -> Unit = ::platformPrompt

    /** Shows the check. Cancelling [cancel] takes it off the screen. */
    fun prompt(activity: Activity, cancel: CancellationSignal, onSuccess: () -> Unit) {
        CrashGuard.run(activity, "fingerprint") { show(activity, cancel, onSuccess) }
    }

    @VisibleForTesting
    internal fun platformPrompt(activity: Activity, cancel: CancellationSignal, onSuccess: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 28) systemPrompt(activity, cancel, onSuccess) else sensorDialog(activity, cancel, onSuccess)
    }

    @SuppressLint("MissingPermission", "NewApi")
    private fun systemPrompt(activity: Activity, cancel: CancellationSignal, onSuccess: () -> Unit) {
        val executor = activity.mainExecutor
        val builder = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.lock_biometric_title))
            .setNegativeButton(activity.getString(R.string.lock_use_pin), executor) { _, _ -> }
        if (Build.VERSION.SDK_INT >= 30) builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        builder.build().authenticate(
            cancel,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun sensorDialog(activity: Activity, cancel: CancellationSignal, onSuccess: () -> Unit) {
        val manager = activity.getSystemService(FingerprintManager::class.java) ?: return
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.lock_biometric_title)
            .setMessage(R.string.lock_biometric_touch)
            .setNegativeButton(R.string.lock_use_pin, null)
            .create()
        dialog.setOnDismissListener { cancel.cancel() }
        cancel.setOnCancelListener { dialog.dismiss() }
        dialog.show()
        manager.authenticate(
            null,
            cancel,
            0,
            object : FingerprintManager.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: FingerprintManager.AuthenticationResult) {
                    dialog.setOnDismissListener(null)
                    dialog.dismiss()
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    dialog.dismiss()
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }
}
