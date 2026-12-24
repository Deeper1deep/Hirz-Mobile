package com.deeper.hirz.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class TrustedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 150f,
)

data class TimeWindow(
    val packageName: String,
    val startMinute: Int,
    val endMinute: Int,
)

data class ActivityEntry(
    val at: Long,
    val kind: Kind,
    val packageName: String?,
) {
    enum class Kind { UNLOCKED, REFUSED, AUTO_LOCK, NOTIFICATION_HIDDEN }
}

data class HirzState(
    val lockedApps: Set<String> = emptySet(),
    val pinHash: String? = null,
    val autoLockSeconds: Int = 60,
    val hideNotificationContent: Boolean = true,
    val hideIcon: Boolean = true,
    val deadMode: Boolean = true,
    val uninstallGuard: Boolean = false,
    val trustedWifi: Set<String> = emptySet(),
    val places: List<TrustedPlace> = emptyList(),
    val windows: List<TimeWindow> = emptyList(),
    val activity: List<ActivityEntry> = emptyList(),
) {
    fun isLocked(packageName: String): Boolean = packageName in lockedApps
}

/**
 * Everything Hirz knows lives here: one JSON document in private preferences.
 * No database, no network, no account.
 */
class HirzStore private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("hirz.state", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<HirzState> = _state.asStateFlow()

    val current: HirzState get() = _state.value

    private fun read(): HirzState {
        val raw = prefs.getString(KEY, null) ?: return HirzState()
        return runCatching {
            val json = JSONObject(raw)
            HirzState(
                lockedApps = json.optJSONArray("locked")?.toStringSet() ?: emptySet(),
                pinHash = json.optString("pinHash").takeIf { it.isNotEmpty() },
                autoLockSeconds = json.optInt("autoLockSeconds", 60),
                hideNotificationContent = json.optBoolean("hideNotificationContent", true),
                hideIcon = json.optBoolean("hideIcon", true),
                deadMode = json.optBoolean("deadMode", true),
                uninstallGuard = json.optBoolean("uninstallGuard", false),
                trustedWifi = json.optJSONArray("trustedWifi")?.toStringSet() ?: emptySet(),
                places = json.optJSONArray("places")?.let { array ->
                    (0 until array.length()).map { i ->
                        val item = array.getJSONObject(i)
                        TrustedPlace(
                            label = item.optString("label"),
                            latitude = item.optDouble("lat"),
                            longitude = item.optDouble("lng"),
                            radiusMeters = item.optDouble("radius", 150.0).toFloat(),
                        )
                    }
                } ?: emptyList(),
                windows = json.optJSONArray("windows")?.let { array ->
                    (0 until array.length()).map { i ->
                        val item = array.getJSONObject(i)
                        TimeWindow(
                            packageName = item.optString("pkg"),
                            startMinute = item.optInt("start"),
                            endMinute = item.optInt("end"),
                        )
                    }
                } ?: emptyList(),
                activity = json.optJSONArray("activity")?.let { array ->
                    (0 until array.length()).map { i ->
                        val item = array.getJSONObject(i)
                        ActivityEntry(
                            at = item.optLong("at"),
                            kind = runCatching {
                                ActivityEntry.Kind.valueOf(item.optString("kind"))
                            }.getOrDefault(ActivityEntry.Kind.UNLOCKED),
                            packageName = item.optString("pkg").takeIf { it.isNotEmpty() },
                        )
                    }
                } ?: emptyList(),
            )
        }.getOrDefault(HirzState())
    }

    private fun write(next: HirzState) {
        val json = JSONObject().apply {
            put("locked", JSONArray(next.lockedApps.toList()))
            put("pinHash", next.pinHash ?: "")
            put("autoLockSeconds", next.autoLockSeconds)
            put("hideNotificationContent", next.hideNotificationContent)
            put("hideIcon", next.hideIcon)
            put("deadMode", next.deadMode)
            put("uninstallGuard", next.uninstallGuard)
            put("trustedWifi", JSONArray(next.trustedWifi.toList()))
            put(
                "places",
                JSONArray().apply {
                    next.places.forEach { place ->
                        put(
                            JSONObject().apply {
                                put("label", place.label)
                                put("lat", place.latitude)
                                put("lng", place.longitude)
                                put("radius", place.radiusMeters.toDouble())
                            },
                        )
                    }
                },
            )
            put(
                "windows",
                JSONArray().apply {
                    next.windows.forEach { window ->
                        put(
                            JSONObject().apply {
                                put("pkg", window.packageName)
                                put("start", window.startMinute)
                                put("end", window.endMinute)
                            },
                        )
                    }
                },
            )
            put(
                "activity",
                JSONArray().apply {
                    next.activity.take(MAX_ACTIVITY).forEach { entry ->
                        put(
                            JSONObject().apply {
                                put("at", entry.at)
                                put("kind", entry.kind.name)
                                put("pkg", entry.packageName ?: "")
                            },
                        )
                    }
                },
            )
        }
        prefs.edit().putString(KEY, json.toString()).apply()
        _state.value = next
    }

    fun setLocked(packageName: String, locked: Boolean) {
        val next = current.lockedApps.toMutableSet()
        if (locked) next.add(packageName) else next.remove(packageName)
        write(current.copy(lockedApps = next))
    }

    fun setPin(pin: String) = write(current.copy(pinHash = hash(pin)))

    /** First code typed on a fresh install becomes the code. */
    fun verifyOrSetPin(pin: String): Boolean {
        val stored = current.pinHash
        if (stored == null) {
            setPin(pin)
            return true
        }
        return stored == hash(pin)
    }

    fun hasPin(): Boolean = current.pinHash != null

    fun setAutoLockSeconds(seconds: Int) = write(current.copy(autoLockSeconds = seconds))

    fun setHideNotificationContent(value: Boolean) =
        write(current.copy(hideNotificationContent = value))

    fun setHideIcon(value: Boolean) = write(current.copy(hideIcon = value))

    fun setDeadMode(value: Boolean) = write(current.copy(deadMode = value))

    fun setUninstallGuard(value: Boolean) = write(current.copy(uninstallGuard = value))

    fun trustWifi(ssid: String, trusted: Boolean) {
        val next = current.trustedWifi.toMutableSet()
        if (trusted) next.add(ssid) else next.remove(ssid)
        write(current.copy(trustedWifi = next))
    }

    fun addPlace(place: TrustedPlace) = write(current.copy(places = current.places + place))

    fun removePlace(label: String) =
        write(current.copy(places = current.places.filterNot { it.label == label }))

    fun addWindow(window: TimeWindow) = write(current.copy(windows = current.windows + window))

    fun removeWindow(packageName: String) =
        write(current.copy(windows = current.windows.filterNot { it.packageName == packageName }))

    fun log(kind: ActivityEntry.Kind, packageName: String?) {
        val entry = ActivityEntry(System.currentTimeMillis(), kind, packageName)
        write(current.copy(activity = (listOf(entry) + current.activity).take(MAX_ACTIVITY)))
    }

    fun clearActivity() = write(current.copy(activity = emptyList()))

    /** Wipes everything Hirz knows. Used by the tests and by "start over". */
    fun reset() {
        prefs.edit().clear().apply()
        _state.value = HirzState()
    }

    private fun hash(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun JSONArray.toStringSet(): Set<String> =
        (0 until length()).map { getString(it) }.toSet()

    companion object {
        private const val KEY = "state"
        private const val MAX_ACTIVITY = 200

        @Volatile
        private var instance: HirzStore? = null

        fun get(context: Context): HirzStore =
            instance ?: synchronized(this) {
                instance ?: HirzStore(context).also { instance = it }
            }
    }
}
