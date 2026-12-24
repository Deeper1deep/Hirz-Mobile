package com.deeper.hirz.lock

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import com.deeper.hirz.data.HirzState
import java.util.Calendar

/**
 * Remembers which apps were unlocked and until when, so a locked app stays
 * open for the configured grace period instead of asking again on every resume.
 */
object LockGuard {
    private val unlockedUntil = mutableMapOf<String, Long>()

    fun markUnlocked(packageName: String, graceSeconds: Int) {
        unlockedUntil[packageName] = System.currentTimeMillis() + graceSeconds * 1000L
    }

    fun isUnlocked(packageName: String): Boolean {
        val until = unlockedUntil[packageName] ?: return false
        if (until <= System.currentTimeMillis()) {
            unlockedUntil.remove(packageName)
            return false
        }
        return true
    }

    fun lockNow(packageName: String) {
        unlockedUntil.remove(packageName)
    }

    fun lockAll() = unlockedUntil.clear()
}

/**
 * The places and conditions where the lock steps aside: a trusted network,
 * a trusted place, or an app's allowed hours.
 */
object Trust {

    fun shouldBypass(context: Context, state: HirzState, packageName: String): Boolean =
        onTrustedWifi(context, state) || atTrustedPlace(context, state) || insideWindow(state, packageName)

    fun currentSsid(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        @Suppress("DEPRECATION")
        val info = manager.connectionInfo ?: return null
        @Suppress("DEPRECATION")
        val ssid = info.ssid ?: return null
        if (ssid == "<unknown ssid>") return null
        return ssid.trim('"')
    }

    fun onTrustedWifi(context: Context, state: HirzState): Boolean {
        if (state.trustedWifi.isEmpty()) return false
        val ssid = currentSsid(context) ?: return false
        return ssid in state.trustedWifi
    }

    @SuppressLint("MissingPermission") // guarded by hasLocationPermission above
    fun atTrustedPlace(context: Context, state: HirzState): Boolean {
        if (state.places.isEmpty()) return false
        if (!hasLocationPermission(context)) return false
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        val last = runCatching {
            manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        }.getOrNull() ?: return false
        return state.places.any { place ->
            val results = FloatArray(1)
            android.location.Location.distanceBetween(
                last.latitude,
                last.longitude,
                place.latitude,
                place.longitude,
                results,
            )
            results[0] <= place.radiusMeters
        }
    }

    /** The last known fix, or null when there is no permission or no fix yet. */
    @SuppressLint("MissingPermission")
    fun currentLocation(context: Context): android.location.Location? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        return runCatching {
            manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        }.getOrNull()
    }

    fun insideWindow(state: HirzState, packageName: String): Boolean {
        val window = state.windows.firstOrNull { it.packageName == packageName } ?: return false
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return if (window.startMinute <= window.endMinute) {
            now in window.startMinute..window.endMinute
        } else {
            // A window that crosses midnight.
            now >= window.startMinute || now <= window.endMinute
        }
    }

    fun hasLocationPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
}
