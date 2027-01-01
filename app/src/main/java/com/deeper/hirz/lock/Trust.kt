package com.deeper.hirz.lock

import java.util.concurrent.ConcurrentHashMap
import androidx.annotation.VisibleForTesting
import android.os.SystemClock
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.deeper.hirz.data.HirzState
import java.util.Calendar

/**
 * Remembers which apps were unlocked and until when, so a locked app stays
 * open for the configured grace period instead of asking again on every resume.
 */
object LockGuard {
    private val unlockedUntil = ConcurrentHashMap<String, Long>()

    /** How long an unlocked app may go unseen by the window scan before the entry is dropped. */
    private const val OPEN_WAIT_MS = 3_000L

    /** How long after unlocking a lock screen is refused even if no window record has arrived. */
    private const val JUST_UNLOCKED_MS = 2_000L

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
     * Apps that were unlocked and whose own window is still the one he is looking at. Without
     * it, a lock with no grace at all would come back the moment the lock screen closed, and a
     * pop-up moved after the grace period would ask again mid-use.
     *
     * The entry has to outlive the hand-over from the lock screen to the app: on a cold start
     * the app's window is not in the scan yet while the lock screen is finishing, so the scan
     * keeps an entry it has never seen on screen for [OPEN_WAIT_MS], and drops it as soon as it
     * has been seen and then leaves.
     */
    private val openSince = ConcurrentHashMap<String, Long>()
    private val openSeen = ConcurrentHashMap.newKeySet<String>()

    /** Unlocked a moment ago: the window scan may not have seen the app yet. */
    private val justUnlocked = ConcurrentHashMap<String, Long>()

    fun holdOpen(packageName: String) {
        openSince[packageName] = clock()
        openSeen.remove(packageName)
        justUnlocked[packageName] = clock() + JUST_UNLOCKED_MS
    }

    fun isHeldOpen(packageName: String): Boolean = openSince.containsKey(packageName)

    /** True while the app was unlocked so recently that a new lock screen would be his own. */
    fun isJustUnlocked(packageName: String): Boolean =
        (justUnlocked[packageName] ?: 0L) > clock()

    /** What the window scan says is on screen. Entries for apps that have left go here. */
    fun keepOpen(onScreen: Set<String>) {
        val now = clock()
        for (packageName in openSince.keys.toList()) {
            if (packageName in onScreen) {
                openSeen.add(packageName)
                continue
            }
            if (packageName in openSeen || now - (openSince[packageName] ?: now) > OPEN_WAIT_MS) {
                openSince.remove(packageName)
                openSeen.remove(packageName)
            }
        }
    }

    fun lockNow(packageName: String) {
        unlockedUntil.remove(packageName)
        openSince.remove(packageName)
        openSeen.remove(packageName)
        justUnlocked.remove(packageName)
    }

    fun lockAll() {
        unlockedUntil.clear()
        openSince.clear()
        openSeen.clear()
        justUnlocked.clear()
    }
}

/**
 * The places and conditions where the lock steps aside: a trusted network,
 * a trusted place, or an app's allowed hours.
 */
object Trust {

    private const val MAX_FIX_AGE_MS = 2 * 60 * 1000L
    private const val MAX_FIX_ACCURACY_M = 200f

    /** A trusted network, else a trusted place, else the app's allowed hours; each names its own apps. */
    fun shouldBypass(context: Context, state: HirzState, packageName: String): Boolean =
        state.isLocked(packageName) && (
            onTrustedWifi(context, state, packageName) ||
                atTrustedPlace(context, state, packageName) ||
                insideWindow(state, packageName)
            )

    /** The connected network's name, or null when Android will not say. */
    fun currentSsid(context: Context): String? = WifiIdentity.normalSsid(wifiInfo(context)?.ssid)

    @Suppress("DEPRECATION")
    private fun wifiInfo(context: Context): WifiInfo? {
        if (!hasLocationPermission(context)) return null
        val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        // Some phones refuse this even with the permission: the network is then simply unknown.
        return runCatching { manager.connectionInfo }.getOrNull()
    }

    /** What reads the connected network. A test stands in for it. */
    @VisibleForTesting
    internal var readWifi: (Context) -> WifiIdentity? = ::platformWifi

    /** Who the connected network is, or null unless name, access point and security can all be read. */
    fun currentWifi(context: Context): WifiIdentity? = readWifi(context)

    @SuppressLint("MissingPermission") // fine location is checked first
    @Suppress("DEPRECATION")
    private fun platformWifi(context: Context): WifiIdentity? {
        if (!hasPreciseLocation(context)) return null
        val info = wifiInfo(context) ?: return null
        val bssid = WifiIdentity.normalBssid(info.bssid) ?: return null
        val security = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            info.currentSecurityType
        } else {
            // Before Android 12 only the scan list says how this access point is protected.
            val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            runCatching { manager?.scanResults }.getOrNull()
                ?.firstOrNull { it.BSSID?.lowercase() == bssid }
                ?.let { securityFromCapabilities(it.capabilities) }
        }
        return WifiIdentity.of(info.ssid, bssid, security)
    }

    /** The platform's security type number for a scan result, or null for one not recognised. */
    @VisibleForTesting
    internal fun securityFromCapabilities(capabilities: String?): Int? {
        val text = capabilities?.uppercase() ?: return null
        return when {
            "WAPI-CERT" in text -> 8
            "WAPI-PSK" in text -> 7
            "EAP_SUITE_B_192" in text || "SUITE-B-192" in text -> 5
            "EAP" in text -> 3
            // A network offering both is read as the older one, the same way every time.
            "PSK" in text -> 2
            "SAE" in text -> 4
            "OWE" in text -> 6
            "WEP" in text -> 1
            "WPA" in text || "RSN" in text -> null
            "ESS" in text -> 0
            else -> null
        }
    }

    fun onTrustedWifi(context: Context, state: HirzState, packageName: String): Boolean {
        // Only read the network when some saved one could open this app.
        val candidates = state.trustedWifi.filter { packageName in it.packageNames && it.accessPoints.isNotEmpty() }
        return candidates.isNotEmpty() && candidates.opens(currentWifi(context), packageName)
    }

    @SuppressLint("MissingPermission") // guarded by hasPreciseLocation inside currentLocation
    fun atTrustedPlace(context: Context, state: HirzState, packageName: String): Boolean {
        val places = state.places.filter { packageName in it.packageNames }
        if (places.isEmpty()) return false
        val last = currentLocation(context) ?: return false
        return places.any { place ->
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
        ) && best.latitude in -90.0..90.0 && best.longitude in -180.0..180.0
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
    internal fun isMock(location: android.location.Location): Boolean =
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
