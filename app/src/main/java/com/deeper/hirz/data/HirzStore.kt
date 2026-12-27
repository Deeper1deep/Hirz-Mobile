package com.deeper.hirz.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class TrustedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 150f,
)

/**
 * An allowed period for one app. [days] is a bit mask, Monday first, so a rule
 * can be weekdays only, a single day, or every day.
 */
data class TimeWindow(
    val packageName: String,
    val startMinute: Int,
    val endMinute: Int,
    val days: Int = ALL_DAYS,
) {
    fun covers(minuteOfDay: Int, dayIndex: Int = 0): Boolean {
        fun on(day: Int) = days and (1 shl day) != 0
        if (startMinute <= endMinute) return on(dayIndex) && minuteOfDay in startMinute..endMinute
        // A window that crosses midnight belongs to the day it starts on, so the
        // early-morning part is checked against the day before.
        return (on(dayIndex) && minuteOfDay >= startMinute) ||
            (on((dayIndex + 6) % 7) && minuteOfDay <= endMinute)
    }

    fun dayLabels(): String = (0 until 7)
        .filter { days and (1 shl it) != 0 }
        .joinToString("")

    /** The day names of the mask, in the given order and language. */
    fun dayLabels(locale: Locale = Locale.getDefault(), order: List<Int> = (0 until 7).toList()): String = order
        .filter { days and (1 shl it) != 0 }
        .joinToString(if (locale.language == "ar") "\u060C " else ", ") {
            DayOfWeek.of(it + 1).getDisplayName(TextStyle.SHORT, locale)
        }

    companion object {
        const val ALL_DAYS = 0b1111111
    }
}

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
    val recoveryHash: String? = null,
    val autoLockSeconds: Int = 60,
    val hideNotificationContent: Boolean = true,
    val hideIcon: Boolean = false,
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
 * No database, no network, no account. The code is stored as PBKDF2 with a
 * per-install salt, and failed attempts are rate limited.
 */
class HirzStore private constructor(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("hirz.state", Context.MODE_PRIVATE)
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
                recoveryHash = json.optString("recoveryHash").takeIf { it.isNotEmpty() },
                autoLockSeconds = json.optInt("autoLockSeconds", 60),
                hideNotificationContent = json.optBoolean("hideNotificationContent", true),
                hideIcon = json.optBoolean("hideIcon", false),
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
                            days = item.optInt("days", TimeWindow.ALL_DAYS),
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
            put("recoveryHash", next.recoveryHash ?: "")
            put("autoLockSeconds", next.autoLockSeconds)
            put("hideNotificationContent", next.hideNotificationContent)
            put("hideIcon", next.hideIcon)
            put("deadMode", next.deadMode)
            put("uninstallGuard", next.uninstallGuard)
            put("trustedWifi", JSONArray(next.trustedWifi.toList()))
            put("places", JSONArray().apply {
                next.places.forEach { place ->
                    put(JSONObject().apply {
                        put("label", place.label)
                        put("lat", place.latitude)
                        put("lng", place.longitude)
                        put("radius", place.radiusMeters.toDouble())
                    })
                }
            })
            put("windows", JSONArray().apply {
                next.windows.forEach { window ->
                    put(JSONObject().apply {
                        put("pkg", window.packageName)
                        put("start", window.startMinute)
                        put("end", window.endMinute)
                        put("days", window.days)
                    })
                }
            })
            put("activity", JSONArray().apply {
                next.activity.take(MAX_ACTIVITY).forEach { entry ->
                    put(JSONObject().apply {
                        put("at", entry.at)
                        put("kind", entry.kind.name)
                        put("pkg", entry.packageName ?: "")
                    })
                }
            })
        }
        prefs.edit().putString(KEY, json.toString()).commit()
        _state.value = next
    }

    fun setLocked(packageName: String, locked: Boolean) {
        val next = current.lockedApps.toMutableSet()
        if (locked) next.add(packageName) else next.remove(packageName)
        write(current.copy(lockedApps = next))
    }

    fun setPin(pin: String) {
        clearFailures()
        write(current.copy(pinHash = encode(pin)))
    }

    /**
     * Checks the code, or sets it on a fresh install. Wrong codes are counted
     * and locked out, so four digits cannot simply be guessed.
     */
    fun verifyOrSetPin(pin: String): Boolean {
        if (lockoutRemainingMs() > 0) return false
        val stored = current.pinHash
        if (stored == null) {
            setPin(pin)
            return true
        }
        val ok = matches(pin, stored)
        if (ok) clearFailures() else registerFailure()
        return ok
    }

    /**
     * Creates a new recovery code, replacing any earlier one. Only its salted
     * hash is kept, so the returned text is the one chance to write it down.
     */
    fun createRecoveryCode(): String {
        val random = SecureRandom()
        val code = String(CharArray(RECOVERY_LENGTH) { RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)] })
        write(current.copy(recoveryHash = encode(code)))
        return code.chunked(4).joinToString("-")
    }

    /** Shares the code pad's rate limit, so it is not a way around the lockout. */
    fun verifyRecoveryCode(input: String): Boolean {
        if (lockoutRemainingMs() > 0) return false
        val stored = current.recoveryHash ?: return false
        val ok = matches(normaliseRecovery(input), stored)
        if (ok) clearFailures() else registerFailure()
        return ok
    }

    /** Sets the new code and spends the recovery code: each one works once. */
    fun resetPinAfterRecovery(pin: String) {
        clearFailures()
        write(current.copy(pinHash = encode(pin), recoveryHash = null))
    }

    private fun normaliseRecovery(input: String): String =
        input.mapNotNull { char ->
            val digit = Character.digit(char, 10)
            when {
                digit >= 0 -> '0' + digit
                char.isLetter() -> char.uppercaseChar()
                else -> null
            }
        }.joinToString("")

    private fun encode(secret: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return "pbkdf2\$" + ITERATIONS + "\$" +
            Base64.encodeToString(salt, Base64.NO_WRAP) + "\$" +
            derive(secret, salt, ITERATIONS)
    }

    private fun matches(secret: String, stored: String): Boolean {
        val parts = stored.split('$')
        return parts.size == 4 && parts[0] == "pbkdf2" && runCatching {
            MessageDigest.isEqual(
                derive(secret, Base64.decode(parts[2], Base64.NO_WRAP), parts[1].toInt()).toByteArray(),
                parts[3].toByteArray(),
            )
        }.getOrDefault(false)
    }

    fun hasPin(): Boolean = current.pinHash != null

    fun lockoutRemainingMs(): Long =
        (prefs.getLong(KEY_LOCKOUT_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun failedAttempts(): Int = prefs.getInt(KEY_FAILURES, 0)

    private fun registerFailure(): Long {
        val attempts = failedAttempts() + 1
        var lockout = 0L
        if (attempts >= FREE_ATTEMPTS) {
            val step = (attempts - FREE_ATTEMPTS).coerceAtMost(5)
            lockout = (BASE_LOCKOUT_MS shl step).coerceAtMost(MAX_LOCKOUT_MS)
        }
        prefs.edit()
            .putInt(KEY_FAILURES, attempts)
            .putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + lockout)
            .commit()
        return lockout
    }

    fun clearFailures() {
        prefs.edit().putInt(KEY_FAILURES, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).commit()
    }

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

    fun updatePlaceAt(index: Int, place: TrustedPlace) {
        if (index !in current.places.indices) return
        write(current.copy(places = current.places.mapIndexed { i, old -> if (i == index) place else old }))
    }

    /** By position, because two places may share a name. */
    fun removePlaceAt(index: Int) {
        if (index !in current.places.indices) return
        write(current.copy(places = current.places.filterIndexed { i, _ -> i != index }))
    }

    /** Renaming keeps the network trusted under its corrected name. */
    fun renameWifi(old: String, new: String) =
        write(current.copy(trustedWifi = current.trustedWifi - old + new))

    /** A window replaces any identical one, so repeated taps cannot pile up. */
    fun addWindow(window: TimeWindow) {
        write(current.copy(windows = current.windows - window + window))
    }

    fun removeWindow(window: TimeWindow) =
        write(current.copy(windows = current.windows.filterNot { it == window }))

    fun clearWindows() = write(current.copy(windows = emptyList()))

    fun log(kind: ActivityEntry.Kind, packageName: String?) {
        val entry = ActivityEntry(System.currentTimeMillis(), kind, packageName)
        write(current.copy(activity = (listOf(entry) + current.activity).take(MAX_ACTIVITY)))
    }

    fun clearActivity() = write(current.copy(activity = emptyList()))

    /** Wipes everything Hirz knows. */
    fun reset() {
        prefs.edit().clear().commit()
        _state.value = HirzState()
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        return key.joinToString("") { "%02x".format(it) }
    }

    private fun JSONArray.toStringSet(): Set<String> =
        (0 until length()).map { getString(it) }.toSet()

    companion object {
        private const val KEY = "state"
        private const val KEY_FAILURES = "failures"
        private const val KEY_LOCKOUT_UNTIL = "lockoutUntil"
        private const val MAX_ACTIVITY = 200
        private const val SALT_BYTES = 16
        private const val RECOVERY_LENGTH = 12
        // No 0/O or 1/I/L, so a handwritten code reads back unambiguously.
        private const val RECOVERY_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
        private const val ITERATIONS = 120_000
        private const val FREE_ATTEMPTS = 5
        private const val BASE_LOCKOUT_MS = 30_000L
        private const val MAX_LOCKOUT_MS = 5 * 60_000L

        @Volatile
        private var instance: HirzStore? = null

        fun get(context: Context): HirzStore =
            instance ?: synchronized(this) {
                instance ?: HirzStore(context).also { instance = it }
            }

        /** A second, independent instance: used by tests to prove data survives. */
        fun newInstance(context: Context): HirzStore = HirzStore(context)
    }
}
