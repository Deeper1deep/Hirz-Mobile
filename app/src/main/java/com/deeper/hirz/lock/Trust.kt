package com.deeper.hirz.lock

import java.util.concurrent.ConcurrentHashMap
import androidx.annotation.VisibleForTesting
import android.os.SystemClock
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
    private val unlockedUntil = ConcurrentHashMap<String, Long>()

    /** Time since boot, which changing the date or time cannot move. */
    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    fun markUnlocked(packageName: String, graceSeconds: Int) {
        unlockedUntil[packageName] = clock() + graceSeconds * 1000L
    }

    fun isUnlocked(packageName: String): Boolean {
        val until = unlockedUntil[packageName] ?: return false
        if (until <= clock()) {
            unlockedUntil.remove(packageName)
            return false
        }
        return true
    }

    /**
     * Apps unlocked on a cover over their own window, for as long as that window stays on
     * screen. Without it, moving a pop-up after the grace period would ask again mid-use.
     */
    val openWindows: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun lockNow(packageName: String) {
        unlockedUntil.remove(packageName)
        openWindows.remove(packageName)
    }

    fun lockAll() {
        unlockedUntil.clear()
        openWindows.clear()
    }
}

/**
 * The places and conditions where the lock steps aside: a trusted network,
 * a trusted place, or an app's allowed hours.
 */
object Trust {

    private const val MAX_FIX_AGE_MS = 2 * 60 * 1000L
    private const val MAX_FIX_ACCURACY_M = 200f

    fun shouldBypass(context: Context, state: HirzState, packageName: String): Boolean =
        onTrustedWifi(context, state) || atTrustedPlace(context, state) || insideWindow(state, packageName)

    fun currentSsid(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        // Some phones refuse this even with the permission: the name is then simply unknown.
        @Suppress("DEPRECATION")
        val info = runCatching { manager.connectionInfo }.getOrNull() ?: return null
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
        val last = currentLocation(context) ?: return false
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

    /**
     * A fix is only trusted while it is fresh: a stale last-known location would
     * otherwise keep unlocking the app after the user has left the place.
     */
    @SuppressLint("MissingPermission")
    fun currentLocation(context: Context): android.location.Location? {
        if (!hasPreciseLocation(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val best = runCatching {
            listOfNotNull(
                manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER),
                manager.getLastKnownLocation(LocationManager.GPS_PROVIDER),
            ).maxByOrNull { it.time }
        }.getOrNull() ?: return null
        val usable = fixIsUsable(
            mock = isMock(best),
            ageMs = System.currentTimeMillis() - best.time,
            accuracyM = best.accuracy,
            precise = true,
        )
        return if (usable) best else null
    }

    /**
     * The rule a fix has to pass before a trusted place may open the app. Split out from the
     * reading of it so the rule itself can be tested: a faked fix, a rough one, or an old one
     * must never be enough.
     */
    @VisibleForTesting
    internal fun fixIsUsable(mock: Boolean, ageMs: Long, accuracyM: Float, precise: Boolean): Boolean {
        if (mock) return false
        if (!precise) return false
        if (ageMs < 0 || ageMs > MAX_FIX_AGE_MS) return false
        return accuracyM <= MAX_FIX_ACCURACY_M
    }

    /** A fix that an app made up, rather than the phone's own hardware, opens nothing. */
    private fun isMock(location: android.location.Location): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

    fun insideWindow(state: HirzState, packageName: String): Boolean {
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        // Calendar counts Sunday as 1; the mask counts Monday as 0.
        val day = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        return state.windows
            .filter { it.packageName == packageName }
            .any { it.covers(now, day) }
    }

    fun hasLocationPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Trusting a place needs the exact position, not the neighbourhood: a coarse fix can be
     * kilometres wide, which would open the app from outside the place it trusts.
     */
    fun hasPreciseLocation(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
}
