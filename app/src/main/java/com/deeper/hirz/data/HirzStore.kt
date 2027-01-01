package com.deeper.hirz.data

import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import androidx.annotation.VisibleForTesting
import android.provider.Settings
import android.os.SystemClock
import android.content.SharedPreferences
import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.ui.AppPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import com.deeper.hirz.lock.TrustedAccessPoint
import com.deeper.hirz.lock.TrustedWifi
import com.deeper.hirz.lock.WifiIdentity
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class TrustedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 150f,
    /** The locked apps this place opens. None until he picks them. */
    val packageNames: Set<String> = emptySet(),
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

/** What the code pad should do with what was typed. */
/** [DECOY] and [DURESS] look exactly like [REJECTED] on screen. */
enum class PinResult { ACCEPTED, REJECTED, DECOY, GUEST, DURESS }

data class HirzState(
    val lockedApps: Set<String> = emptySet(),
    val pinHash: String? = null,
    val recoveryHash: String? = null,
    val autoLockSeconds: Int = 60,
    val hideNotificationContent: Boolean = true,
    val hideIcon: Boolean = false,
    val deadMode: Boolean = true,
    val uninstallGuard: Boolean = false,
    val trustedWifi: List<TrustedWifi> = emptyList(),
    val places: List<TrustedPlace> = emptyList(),
    val windows: List<TimeWindow> = emptyList(),
    /** Locked apps whose notifications are left as they are. */
    val notificationExceptions: Set<String> = emptySet(),
    val decoyEnabled: Boolean = false,
    val decoyCount: Int = DEFAULT_DECOY_COUNT,
    val decoyIdleSeconds: Int = DEFAULT_DECOY_IDLE_SECONDS,
    val guestPinHash: String? = null,
    val guestApps: Set<String> = emptySet(),
    val guestIdleSeconds: Int = DEFAULT_GUEST_IDLE_SECONDS,
    val duressHash: String? = null,
    /** The duress code was turned off because the lock code changed; shown in settings only. */
    val duressDropped: Boolean = false,
    val duressActive: Boolean = false,
    val duressQuiet: Boolean = false,
    val blackScreen: Boolean = false,
    val blackScreenAfter: Int = DEFAULT_BLACK_AFTER,
    val intruderPhoto: Boolean = false,
    val faceDownLock: Boolean = false,
    val activity: List<ActivityEntry> = emptyList(),
    /** Neither saved copy can be read. Everything stays locked until the owner starts again. */
    val damaged: Boolean = false,
) {
    /**
     * The pages that can switch Hirz off or remove it. They ask for the code whatever the
     * owner has chosen to lock, because a lock that the settings can undo is not a lock.
     */
    fun isLocked(packageName: String): Boolean =
        damaged || packageName in lockedApps || packageName in PROTECTED

    companion object {
        val DECOY_COUNTS = listOf(1, 2, 3)
        val DECOY_IDLE_SECONDS = listOf(30, 60, 300)
        const val DEFAULT_DECOY_COUNT = 2
        const val DEFAULT_DECOY_IDLE_SECONDS = 60
        val GUEST_IDLE_SECONDS = listOf(60, 300, 900)
        const val DEFAULT_GUEST_IDLE_SECONDS = 300
        val BLACK_AFTER = listOf(2, 3, 5)
        const val DEFAULT_BLACK_AFTER = 3
        /**
         * System pages that can disable Hirz: the settings, the package installer and the
         * permission controller. Locking them is what stops a stranger switching the lock off.
         */
        val PROTECTED = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
        )

        /** A code is at least this long. The upper bound only stops runaway input. */
        const val MIN_CODE = 4
        const val MAX_CODE = 64
    }
}

/**
 * Everything Hirz knows lives here: one JSON document in private preferences.
 * No database, no network, no account. The code is stored as PBKDF2 with a
 * per-install salt, and failed attempts are rate limited.
 */
class HirzStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val writeLock = Any()

    /** Activity entries are written here, one at a time and in the order they happened. */
    private val logQueue = Executors.newSingleThreadExecutor { task ->
        Thread(task, "hirz-activity").apply { isDaemon = true }
    }

    @VisibleForTesting
    internal var clock: () -> Long = SystemClock::elapsedRealtime

    /** A number that changes on every restart of the phone, or -1 if it cannot be read. */
    @VisibleForTesting
    internal var bootCount: () -> Int = {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }

    @VisibleForTesting
    internal var commit: (SharedPreferences.Editor) -> Boolean = { it.commit() }

    private val prefs =
        context.applicationContext.getSharedPreferences("hirz.state", Context.MODE_PRIVATE)
    /**
     * Kept apart from the state: that Hirz was set up, the last good copy, and the code
     * hashes, so a damaged state file is neither mistaken for a new install nor shuts
     * the owner out.
     */
    private val safe =
        context.applicationContext.getSharedPreferences("hirz.guard", Context.MODE_PRIVATE)

    /** Counts saved states, so the newer of two copies can be told apart. */
    private var generation = 0L
    private var lockout: Lockout? = null

    private val _state = MutableStateFlow(load())
    val state: StateFlow<HirzState> = _state.asStateFlow()

    val current: HirzState get() = _state.value

    private class Copy(val raw: String, val generation: Long, val state: HirzState)

    /** The state in [raw], or null for anything cut short, from a newer version, or not ours. */
    private fun parse(raw: String?): Copy? {
        if (raw == null) return null
        return runCatching {
            val json = JSONObject(raw)
            val schema = json.optInt("schema", 1)
            require(schema <= SCHEMA)
            if (schema >= 3) require(json.has("locked") && json.has("pinHash") && json.has("gen"))
            if (json.has("locked")) json.getJSONArray("locked")
            val pin = json.optString("pinHash")
            require(pin.isEmpty() || (pin.startsWith("pbkdf2$") && pin.split('$').size == 4))
            val state = HirzState(
                lockedApps = json.optJSONArray("locked")?.toStringSet() ?: emptySet(),
                pinHash = json.optString("pinHash").takeIf { it.isNotEmpty() },
                recoveryHash = json.optString("recoveryHash").takeIf { it.isNotEmpty() },
                autoLockSeconds = json.optInt("autoLockSeconds", 60),
                hideNotificationContent = json.optBoolean("hideNotificationContent", true),
                hideIcon = json.optBoolean("hideIcon", false),
                deadMode = json.optBoolean("deadMode", true),
                uninstallGuard = json.optBoolean("uninstallGuard", false),
                trustedWifi = readWifi(json.optJSONArray("trustedWifi")),
                places = json.optJSONArray("places")?.let { array ->
                    (0 until array.length()).map { i ->
                        val item = array.getJSONObject(i)
                        TrustedPlace(
                            label = item.optString("label"),
                            latitude = item.optDouble("lat"),
                            longitude = item.optDouble("lng"),
                            radiusMeters = item.optDouble("radius", 150.0).toFloat(),
                            packageNames = item.optJSONArray("apps")?.toStringSet() ?: emptySet(),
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
                notificationExceptions = json.optJSONArray("notifyShown")?.toStringSet() ?: emptySet(),
                decoyEnabled = json.optBoolean("decoyEnabled", false),
                decoyCount = json.optInt("decoyCount", HirzState.DEFAULT_DECOY_COUNT)
                    .takeIf { it in HirzState.DECOY_COUNTS } ?: HirzState.DEFAULT_DECOY_COUNT,
                decoyIdleSeconds = json.optInt("decoyIdleSeconds", HirzState.DEFAULT_DECOY_IDLE_SECONDS)
                    .takeIf { it in HirzState.DECOY_IDLE_SECONDS } ?: HirzState.DEFAULT_DECOY_IDLE_SECONDS,
                guestPinHash = json.optString("guestHash").takeIf { it.isNotEmpty() },
                guestApps = json.optJSONArray("guestApps")?.toStringSet() ?: emptySet(),
                guestIdleSeconds = json.optInt("guestIdle", HirzState.DEFAULT_GUEST_IDLE_SECONDS),
                duressHash = json.optString("duressHash").takeIf { it.isNotEmpty() },
                duressDropped = json.optBoolean("duressDropped", false),
                duressActive = json.optBoolean("duressActive", false),
                duressQuiet = json.optBoolean("duressQuiet", false),
                blackScreen = json.optBoolean("blackScreen", false),
                blackScreenAfter = json.optInt("blackAfter", HirzState.DEFAULT_BLACK_AFTER),
                intruderPhoto = json.optBoolean("intruderPhoto", false),
                faceDownLock = json.optBoolean("faceDownLock", false),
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
            Copy(raw, json.optLong("gen", 0L), state)
        }.getOrNull()
    }

    /** The newer of the two good copies; if neither is good on a set-up install, everything locked. */
    private fun load(): HirzState {
        val saved = runCatching { prefs.getString(KEY, null) }.getOrNull()
        val primary = parse(saved)
        val backup = parse(runCatching { safe.getString(SAFE_BACKUP, null) }.getOrNull())
        val initialised = safe.getBoolean(SAFE_INITIALISED, false) ||
            AppPrefs.onboardingStep(appContext) == AppPrefs.DONE
        // A copy with no code cannot be the state of an install that has one.
        val best = listOfNotNull(primary, backup)
            .filter { !initialised || it.state.pinHash != null }
            .maxByOrNull { it.generation }
        if (best == null) {
            if (!initialised && !(prefs.contains(KEY) && primary == null)) return HirzState()
            return HirzState(
                damaged = true,
                deadMode = false,
                pinHash = safe.getString(SAFE_PIN, null)?.takeIf { it.isNotEmpty() },
                recoveryHash = safe.getString(SAFE_RECOVERY, null)?.takeIf { it.isNotEmpty() },
            )
        }
        generation = best.generation
        if (saved != best.raw) runCatching { prefs.edit().putString(KEY, best.raw).commit() }
        if (best.state.pinHash != null && (backup?.raw != best.raw || !safe.getBoolean(SAFE_INITIALISED, false))) {
            keepCopy(best.raw, best.state)
        }
        return best.state
    }

    /** The second copy. Failing to write it does not undo the first. */
    private fun keepCopy(raw: String, state: HirzState) {
        if (state.pinHash == null) return
        runCatching {
            commit(
                safe.edit()
                    .putBoolean(SAFE_INITIALISED, true)
                    .putString(SAFE_BACKUP, raw)
                    .putString(SAFE_PIN, state.pinHash)
                    .putString(SAFE_RECOVERY, state.recoveryHash ?: ""),
            )
        }
    }


    /** Reads and replaces the state as one step, so two writers cannot undo each other. */
    private fun update(transform: (HirzState) -> HirzState): Boolean =
        synchronized(writeLock) { write(transform(current)) }

    private fun write(next: HirzState, startingAgain: Boolean = false): Boolean {
        // Saving over a damaged state would replace "everything locked" with an empty list.
        if (current.damaged && !startingAgain) return false
        val json = JSONObject().apply {
            put("locked", JSONArray(next.lockedApps.toList()))
            put("pinHash", next.pinHash ?: "")
            put("recoveryHash", next.recoveryHash ?: "")
            put("autoLockSeconds", next.autoLockSeconds)
            put("hideNotificationContent", next.hideNotificationContent)
            put("hideIcon", next.hideIcon)
            put("deadMode", next.deadMode)
            put("uninstallGuard", next.uninstallGuard)
            put("schema", SCHEMA)
            put("gen", generation + 1)
            put("trustedWifi", writeWifi(next.trustedWifi))
            put("places", JSONArray().apply {
                next.places.forEach { place ->
                    put(JSONObject().apply {
                        put("label", place.label)
                        put("lat", place.latitude)
                        put("lng", place.longitude)
                        put("radius", place.radiusMeters.toDouble())
                        put("apps", JSONArray(place.packageNames.toList()))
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
            put("notifyShown", JSONArray(next.notificationExceptions.toList()))
            put("decoyEnabled", next.decoyEnabled)
            put("decoyCount", next.decoyCount)
            put("decoyIdleSeconds", next.decoyIdleSeconds)
            put("guestHash", next.guestPinHash ?: "")
            put("guestApps", JSONArray(next.guestApps.toList()))
            put("guestIdle", next.guestIdleSeconds)
            put("duressHash", next.duressHash ?: "")
            put("duressDropped", next.duressDropped)
            put("duressActive", next.duressActive)
            put("duressQuiet", next.duressQuiet)
            put("blackScreen", next.blackScreen)
            put("blackAfter", next.blackScreenAfter)
            put("intruderPhoto", next.intruderPhoto)
            put("faceDownLock", next.faceDownLock)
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
        val previous = prefs.getString(KEY, null)
        val saved = runCatching { commit(prefs.edit().putString(KEY, json.toString())) }.getOrDefault(false)
        if (saved) {
            generation++
            _state.value = next
            keepCopy(json.toString(), next)
        } else {
            // A failed commit can still have changed the in-memory preferences: put the old value back.
            runCatching { prefs.edit().putString(KEY, previous).commit() }
        }
        return saved
    }

    /** From a damaged state: a clean one with the owner's code. Apps have to be chosen again. */
    fun startAgain(): Boolean = synchronized(writeLock) {
        val state = current
        if (!state.damaged || state.pinHash == null) return false
        write(HirzState(pinHash = state.pinHash, recoveryHash = state.recoveryHash), startingAgain = true)
    }

    fun setLocked(packageName: String, locked: Boolean): Boolean = update {
        it.copy(
            lockedApps = if (locked) it.lockedApps + packageName else it.lockedApps - packageName,
            // Locking an app again starts with its content hidden.
            notificationExceptions = if (locked) it.notificationExceptions else it.notificationExceptions - packageName,
            guestApps = if (locked) it.guestApps else it.guestApps - packageName,
        )
    }

    fun setNotificationException(packageName: String, showContent: Boolean): Boolean = update {
        it.copy(
            notificationExceptions = if (showContent) {
                it.notificationExceptions + packageName
            } else {
                it.notificationExceptions - packageName
            },
        )
    }

    /**
     * False if it is too short, could not be saved, or is the guest code. A new code turns
     * the duress code off: only its hash is kept, so the two cannot be compared again.
     */
    fun setPin(pin: String): Boolean {
        if (pin.length < HirzState.MIN_CODE || matcher(pin)(current.guestPinHash)) return false
        // The guest code shares the real code's salt, so it is kept while that exists.
        val hash = if (current.guestPinHash != null) encodeCode(pin) else encode(pin)
        val saved = update {
            it.copy(
                pinHash = hash,
                duressHash = null,
                duressDropped = it.duressDropped || it.duressHash != null,
            )
        }
        if (saved) clearFailures()
        return saved
    }

    /** Whether [pin] is the code. Wrong codes are counted and locked out. */
    fun verifyPin(pin: String): Boolean = checkPin(pin) == PinResult.ACCEPTED

    /**
     * [verifyPin] with more answers. It never sets a code: with none stored nothing is accepted. [refuseCorrect] is asked only about a right
     * code, and only outside a lockout; a refusal changes nothing that is stored.
     */
    fun checkPin(
        pin: String,
        lockScreen: Boolean = false,
        refuseCorrect: () -> Boolean = { false },
    ): PinResult {
        if (lockoutRemainingMs() > 0) return PinResult.REJECTED
        val stored = current.pinHash ?: return PinResult.REJECTED
        val match = matcher(pin)
        if (!match(stored)) {
            // Neither of these clears the failure count, or a guest could use it to keep guessing.
            if (lockScreen && match(current.guestPinHash)) return PinResult.GUEST
            if (lockScreen && match(current.duressHash)) return PinResult.DURESS
            registerFailure()
            return PinResult.REJECTED
        }
        if (refuseCorrect()) return PinResult.DECOY
        clearFailures()
        return PinResult.ACCEPTED
    }

    /**
     * Creates a new recovery code, replacing any earlier one. Only its salted
     * hash is kept, so the returned text is the one chance to write it down.
     * Null when it could not be saved, because an unsaved code would not work.
     */
    fun createRecoveryCode(): String? {
        val random = SecureRandom()
        val code = String(CharArray(RECOVERY_LENGTH) { RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)] })
        val hash = encode(code)
        return if (update { it.copy(recoveryHash = hash) }) code.chunked(4).joinToString("-") else null
    }

    /** Whether two ways of typing a recovery code mean the same code. */
    fun sameRecoveryCode(typed: String, shown: String): Boolean =
        normaliseRecovery(typed) == normaliseRecovery(shown)

    /** Shares the code pad's rate limit, so it is not a way around the lockout. */
    fun verifyRecoveryCode(input: String): Boolean {
        if (lockoutRemainingMs() > 0) return false
        val stored = current.recoveryHash ?: return false
        val ok = matches(normaliseRecovery(input), stored)
        if (ok) clearFailures() else registerFailure()
        return ok
    }

    /** Sets the new code and spends the recovery code: each one works once. */
    fun resetPinAfterRecovery(pin: String): Boolean {
        if (pin.length < HirzState.MIN_CODE) return false
        // Saying "choose another" here would show on the lock screen that other codes exist,
        // so a clash removes them instead.
        val clash = matcher(pin)(current.guestPinHash)
        val hash = if (!clash && current.guestPinHash != null) encodeCode(pin) else encode(pin)
        if (current.damaged) {
            val kept = synchronized(writeLock) {
                runCatching { commit(safe.edit().putString(SAFE_PIN, hash).putString(SAFE_RECOVERY, "")) }
                    .getOrDefault(false)
                    .also { if (it) _state.value = current.copy(pinHash = hash, recoveryHash = null) }
            }
            if (kept) clearFailures()
            return kept
        }
        val saved = update {
            it.copy(
                pinHash = hash,
                recoveryHash = null,
                guestPinHash = if (clash) null else it.guestPinHash,
                duressHash = null,
                duressDropped = it.duressDropped || it.duressHash != null,
            )
        }
        if (saved) clearFailures()
        return saved
    }

    /**
     * The ways of getting [code] by one slip that are few enough to test against a stored
     * hash: two keys swapped, one missed, one typed twice, the wrong case, a wrong or extra digit.
     */
    private fun slips(code: String): Set<String> = buildSet {
        add(code)
        for (i in 0..code.length) {
            ('0'..'9').forEach { add(code.substring(0, i) + it + code.substring(i)) }
        }
        for (i in code.indices) {
            add(code.removeRange(i, i + 1))
            add(code.substring(0, i + 1) + code.substring(i))
            val typed = code[i]
            if (typed.isDigit()) {
                ('0'..'9').forEach { add(code.substring(0, i) + it + code.substring(i + 1)) }
            } else {
                val other = if (typed.isUpperCase()) typed.lowercaseChar() else typed.uppercaseChar()
                add(code.substring(0, i) + other + code.substring(i + 1))
            }
        }
        for (i in 0 until code.length - 1) {
            val chars = code.toCharArray()
            chars[i] = code[i + 1]
            chars[i + 1] = code[i]
            add(String(chars))
        }
    }

    /** Each candidate costs a full derivation, so they are shared between the phone's cores. */
    private fun anySlipMatches(code: String, stored: String): Boolean =
        slips(code).parallelStream().anyMatch { matcher(it)(stored) }

    /** Whether [other] is [code] with at most one key wrong, missed, extra or swapped. */
    private fun oneSlipApart(code: String, other: String): Boolean {
        if (code == other) return true
        val shorter = if (code.length <= other.length) code else other
        val longer = if (code.length <= other.length) other else code
        if (longer.length - shorter.length > 1) return false
        var i = 0
        while (i < shorter.length && shorter[i] == longer[i]) i++
        if (shorter.length != longer.length) return shorter.substring(i) == longer.substring(i + 1)
        if (shorter.substring(i + 1) == longer.substring(i + 1)) return true
        return i + 1 < shorter.length && shorter[i] == longer[i + 1] && shorter[i + 1] == longer[i] &&
            shorter.substring(i + 2) == longer.substring(i + 2)
    }

    /** A guest code of its own: not the real one, and not one slip from the duress code. */
    fun setGuestPin(pin: String): Boolean {
        val real = current.pinHash ?: return false
        if (pin.length < HirzState.MIN_CODE || matcher(pin)(real)) return false
        val duress = current.duressHash
        if (duress != null && anySlipMatches(pin, duress)) return false
        val hash = encodeCode(pin)
        return update { it.copy(guestPinHash = hash) }
    }

    fun removeGuestPin(): Boolean = update { it.copy(guestPinHash = null) }

    /**
     * The duress code, unrelated to the real one. [realPin] is the real code, asked for
     * again here: refused if the duress code begins it or is one slip from it, or from the guest code.
     */
    fun setDuressCode(code: String, realPin: String): Boolean {
        val real = current.pinHash ?: return false
        if (code.length < HirzState.MIN_CODE || !matcher(realPin)(real)) return false
        if (realPin.startsWith(code) || oneSlipApart(realPin.lowercase(), code.lowercase())) return false
        val guest = current.guestPinHash
        if (guest != null && anySlipMatches(code, guest)) return false
        val hash = encodeCode(code)
        return update { it.copy(duressHash = hash, duressDropped = false) }
    }

    fun removeDuressCode(): Boolean =
        update { it.copy(duressHash = null, duressDropped = false, duressActive = false) }

    fun setGuestApp(packageName: String, allowed: Boolean): Boolean = update {
        it.copy(guestApps = if (allowed) it.guestApps + packageName else it.guestApps - packageName)
    }

    fun setGuestIdleSeconds(seconds: Int): Boolean = update { it.copy(guestIdleSeconds = seconds) }

    fun setDuressActive(value: Boolean): Boolean = update { it.copy(duressActive = value) }

    fun setDuressQuiet(value: Boolean): Boolean = update { it.copy(duressQuiet = value) }

    fun setBlackScreen(value: Boolean): Boolean = update { it.copy(blackScreen = value) }

    fun setBlackScreenAfter(attempts: Int): Boolean = update { it.copy(blackScreenAfter = attempts) }

    fun setIntruderPhoto(value: Boolean): Boolean = update { it.copy(intruderPhoto = value) }

    fun setFaceDownLock(value: Boolean): Boolean = update { it.copy(faceDownLock = value) }

    private fun normaliseRecovery(input: String): String =
        input.mapNotNull { char ->
            val digit = Character.digit(char, 10)
            when {
                digit >= 0 -> '0' + digit
                char.isLetter() -> char.uppercaseChar()
                else -> null
            }
        }.joinToString("")

    /** The codes typed on the pad share one salt, so a single derivation can be compared with all. */
    private fun encodeCode(secret: String): String {
        val salt = current.pinHash?.split('$')?.getOrNull(2)
            ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
        return if (salt == null) encode(secret) else encode(secret, salt)
    }

    private fun matcher(secret: String): (String?) -> Boolean {
        val derived = HashMap<String, String>()
        return { stored ->
            val parts = stored?.split('$')
            parts != null && parts.size == 4 && parts[0] == "pbkdf2" && runCatching {
                val mine = derived.getOrPut(parts[1] + "$" + parts[2]) {
                    derive(secret, Base64.decode(parts[2], Base64.NO_WRAP), parts[1].toInt())
                }
                MessageDigest.isEqual(mine.toByteArray(), parts[3].toByteArray())
            }.getOrDefault(false)
        }
    }

    private fun encode(
        secret: String,
        salt: ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) },
    ): String {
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

    /**
     * Counted in time since boot, so changing the date cannot end it early. After a
     * restart that clock starts over, and the whole lockout is served again.
     */
    fun lockoutRemainingMs(): Long = synchronized(writeLock) {
        val held = lockout ?: readLockout().also { lockout = it }
        if (held.duration <= 0L) return 0L
        val now = clock()
        // With no readable boot count, a clock that went backwards still shows a restart.
        if (bootCount() != held.boot || now < held.start) {
            startLockout(prefs.edit(), held.duration).commit()
            return held.duration
        }
        val remaining = (held.deadline - now).coerceIn(0L, held.duration)
        if (remaining == 0L) {
            lockout = Lockout()
            prefs.edit().putLong(KEY_LOCKOUT_DURATION, 0L).commit()
        }
        remaining
    }

    /** Held in memory: the code screens ask for this while they draw. */
    private data class Lockout(val duration: Long = 0L, val start: Long = 0L, val deadline: Long = 0L, val boot: Int = -1)

    private fun readLockout(): Lockout {
        migrateWallClockLockout()
        lockout?.let { return it }
        return Lockout(
            prefs.getLong(KEY_LOCKOUT_DURATION, 0L),
            prefs.getLong(KEY_LOCKOUT_START, 0L),
            prefs.getLong(KEY_LOCKOUT_DEADLINE, 0L),
            prefs.getInt(KEY_LOCKOUT_BOOT, -1),
        )
    }

    fun failedAttempts(): Int = prefs.getInt(KEY_FAILURES, 0)

    private fun startLockout(editor: SharedPreferences.Editor, duration: Long): SharedPreferences.Editor {
        val now = clock()
        lockout = Lockout(duration, now, now + duration, bootCount())
        return editor
            .putLong(KEY_LOCKOUT_DURATION, duration)
            .putLong(KEY_LOCKOUT_START, now)
            .putLong(KEY_LOCKOUT_DEADLINE, now + duration)
            .putInt(KEY_LOCKOUT_BOOT, bootCount())
    }

    /** Carries over a lockout saved by the earlier version, which used the date and time. */
    private fun migrateWallClockLockout() {
        if (!prefs.contains(KEY_LEGACY_UNTIL)) return
        val left = (prefs.getLong(KEY_LEGACY_UNTIL, 0L) - System.currentTimeMillis()).coerceIn(0L, MAX_LOCKOUT_MS)
        val editor = prefs.edit().remove(KEY_LEGACY_UNTIL)
        if (left > 0) startLockout(editor, left)
        editor.commit()
    }

    private fun registerFailure(): Long = synchronized(writeLock) {
        val attempts = failedAttempts() + 1
        var lockout = 0L
        if (attempts >= FREE_ATTEMPTS) {
            val step = (attempts - FREE_ATTEMPTS).coerceAtMost(5)
            lockout = (BASE_LOCKOUT_MS shl step).coerceAtMost(MAX_LOCKOUT_MS)
        }
        startLockout(prefs.edit().putInt(KEY_FAILURES, attempts), lockout).commit()
        lockout
    }

    fun clearFailures() {
        synchronized(writeLock) {
            lockout = Lockout()
            prefs.edit()
                .putInt(KEY_FAILURES, 0)
                .putLong(KEY_LOCKOUT_DURATION, 0L)
                .remove(KEY_LEGACY_UNTIL)
                .commit()
        }
    }

    fun setAutoLockSeconds(seconds: Int) = update { it.copy(autoLockSeconds = seconds) }

    fun setHideNotificationContent(value: Boolean) = update { it.copy(hideNotificationContent = value) }

    fun setHideIcon(value: Boolean) = update { it.copy(hideIcon = value) }

    fun setDeadMode(value: Boolean) = update { it.copy(deadMode = value) }

    fun setUninstallGuard(value: Boolean) = update { it.copy(uninstallGuard = value) }

    fun setDecoyEnabled(value: Boolean): Boolean {
        val saved = update { it.copy(decoyEnabled = value) }
        // Turning it on leaves a switched-off fingerprint off.
        if (saved) if (value) Decoy.restartCount() else Decoy.clear()
        return saved
    }

    fun setDecoyCount(count: Int): Boolean {
        require(count in HirzState.DECOY_COUNTS)
        val saved = update { it.copy(decoyCount = count) }
        if (saved) Decoy.restartCount()
        return saved
    }

    fun setDecoyIdleSeconds(seconds: Int): Boolean {
        require(seconds in HirzState.DECOY_IDLE_SECONDS)
        return update { it.copy(decoyIdleSeconds = seconds) }
    }

    /**
     * Saves the access point the phone is on, under its network's name. Other access points
     * of that name and the apps chosen for it are kept.
     */
    fun verifyAccessPoint(current: WifiIdentity) = update { state ->
        val old = state.trustedWifi.find { it.ssid == current.ssid }
        val points = old?.accessPoints.orEmpty()
            .filterNot { it.bssid == current.accessPoint.bssid } + current.accessPoint
        val next = TrustedWifi(current.ssid, points, old?.packageNames.orEmpty())
        state.copy(
            trustedWifi = if (old == null) state.trustedWifi + next else state.trustedWifi.map { if (it === old) next else it },
        )
    }

    fun setWifiApps(ssid: String, packageNames: Set<String>) = update { state ->
        state.copy(trustedWifi = state.trustedWifi.map { if (it.ssid == ssid) it.copy(packageNames = packageNames) else it })
    }

    fun removeWifi(ssid: String) = update { state ->
        state.copy(trustedWifi = state.trustedWifi.filterNot { it.ssid == ssid })
    }

    fun addPlace(place: TrustedPlace) = update { it.copy(places = it.places + place) }

    fun updatePlaceAt(index: Int, place: TrustedPlace) = update {
        it.copy(places = it.places.mapIndexed { i, old -> if (i == index) place else old })
    }

    /** By position, because two places may share a name. */
    fun removePlaceAt(index: Int) = update {
        it.copy(places = it.places.filterIndexed { i, _ -> i != index })
    }

    /** A window replaces any identical one, so repeated taps cannot pile up. */
    fun addWindow(window: TimeWindow) = update { it.copy(windows = it.windows - window + window) }

    fun removeWindow(window: TimeWindow) = update { state ->
        state.copy(windows = state.windows.filterNot { it == window })
    }

    fun clearWindows() = update { it.copy(windows = emptyList()) }

    /** Records an entry and returns once it is written, after any entries already queued. */
    fun log(kind: ActivityEntry.Kind, packageName: String?) {
        logAsync(kind, packageName)
        flush()
    }

    /** Records an entry without making the caller wait for the disk. */
    fun logAsync(kind: ActivityEntry.Kind, packageName: String?) {
        val entry = ActivityEntry(System.currentTimeMillis(), kind, packageName)
        logQueue.execute {
            runCatching { update { it.copy(activity = (listOf(entry) + it.activity).take(MAX_ACTIVITY)) } }
        }
    }

    /** Waits for queued entries to reach storage. */
    fun flush() {
        runCatching { logQueue.submit {}.get(2, TimeUnit.SECONDS) }
    }

    fun clearActivity(): Boolean {
        flush()
        return update { it.copy(activity = emptyList()) }
    }

    /** Wipes everything Hirz knows. */
    fun reset() {
        flush()
        synchronized(writeLock) {
            prefs.edit().clear().commit()
            safe.edit().clear().commit()
            generation = 0L
            lockout = null
            _state.value = HirzState()
        }
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        return key.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY = "state"
        private const val SAFE_INITIALISED = "initialised"
        private const val SAFE_BACKUP = "backup"
        private const val SAFE_PIN = "pin"
        private const val SAFE_RECOVERY = "recovery"
        private const val KEY_FAILURES = "failures"
        private const val KEY_LEGACY_UNTIL = "lockoutUntil"
        private const val KEY_LOCKOUT_DURATION = "lockoutDuration"
        private const val KEY_LOCKOUT_START = "lockoutStart"
        private const val KEY_LOCKOUT_DEADLINE = "lockoutDeadline"
        private const val KEY_LOCKOUT_BOOT = "lockoutBoot"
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

/**
 * The version of the saved state. 2: networks carry access points, and each trust names its
 * apps. 3: each save is numbered, and a copy is kept.
 */
private const val SCHEMA = 3

private fun JSONArray.toStringSet(): Set<String> = (0 until length()).map { getString(it) }.toSet()

/**
 * Up to version 1 a network was saved as a bare name. Such a name is kept for him to see,
 * with no access point and no apps, so it opens nothing until he verifies it again.
 */
private fun readWifi(array: JSONArray?): List<TrustedWifi> {
    if (array == null) return emptyList()
    return (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i)
            ?: return@mapNotNull array.optString(i).takeIf { it.isNotEmpty() }?.let { TrustedWifi(it, emptyList(), emptySet()) }
        val points = item.optJSONArray("aps")
        TrustedWifi(
            ssid = item.optString("ssid").takeIf { it.isNotEmpty() } ?: return@mapNotNull null,
            accessPoints = (0 until (points?.length() ?: 0)).mapNotNull { j ->
                val point = points!!.optJSONObject(j) ?: return@mapNotNull null
                val bssid = point.optString("bssid").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                TrustedAccessPoint(bssid, point.optInt("security", -1))
            },
            packageNames = item.optJSONArray("apps")?.toStringSet() ?: emptySet(),
        )
    }
}

private fun writeWifi(networks: List<TrustedWifi>): JSONArray = JSONArray().apply {
    networks.forEach { network ->
        put(
            JSONObject()
                .put("ssid", network.ssid)
                .put("apps", JSONArray(network.packageNames.toList()))
                .put(
                    "aps",
                    JSONArray().apply {
                        network.accessPoints.forEach { put(JSONObject().put("bssid", it.bssid).put("security", it.securityType)) }
                    },
                ),
        )
    }
}
