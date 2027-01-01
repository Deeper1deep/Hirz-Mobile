package com.deeper.hirz.ui

import com.deeper.hirz.ui.theme.LockTheme
import android.content.res.Resources
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class LanguageMode { ARABIC, ENGLISH, SYSTEM }

/** The owner's own settings for the lock screen, each from 0 to 100. */
data class LockAdjust(
    /** How blurred the photo is. 0 shows it as it is. */
    val blur: Int = 0,
    /** How dark the soft shade behind text is, over a photo. */
    val shade: Int = 40,
    /** How solid the code bar's background is. */
    val bar: Int = 100,
    /** How solid the number keys are. */
    val keys: Int = 100,
)

/**
 * How Hirz looks and where onboarding stands. Kept apart from HirzStore so that
 * presentation choices never touch the lock's own data.
 */
object AppPrefs {
    private const val FILE = "hirz.ui"
    private const val THEME = "theme"
    private const val LANGUAGE = "language"
    private const val ONBOARDING = "onboardingStep"
    private const val LOCK_THEME = "lockTheme"
    private const val LAST_APP = "lastApp"

    /** Stored step once onboarding is complete. */
    const val DONE = -1

    private val themeFlow = MutableStateFlow<ThemeMode?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /**
     * The last real app that came to the front, kept across a restart of the service. A window
     * Android will not name can only be credited to the app it sits over, and losing that on a
     * restart would leave a locked app's window bare.
     */
    fun lastApp(context: Context): String? = prefs(context).getString(LAST_APP, null)

    fun setLastApp(context: Context, packageName: String) {
        if (prefs(context).getString(LAST_APP, null) == packageName) return
        prefs(context).edit().putString(LAST_APP, packageName).apply()
    }

    fun theme(context: Context): StateFlow<ThemeMode?> {
        if (themeFlow.value == null) {
            themeFlow.value = ThemeMode.entries.getOrElse(prefs(context).getInt(THEME, 0)) { ThemeMode.SYSTEM }
        }
        return themeFlow
    }

    fun setTheme(context: Context, mode: ThemeMode) {
        prefs(context).edit().putInt(THEME, mode.ordinal).apply()
        themeFlow.value = mode
    }

    fun language(context: Context): LanguageMode =
        LanguageMode.entries.getOrElse(prefs(context).getInt(LANGUAGE, 0)) { LanguageMode.ARABIC }

    fun setLanguage(context: Context, mode: LanguageMode) {
        prefs(context).edit().putInt(LANGUAGE, mode.ordinal).commit()
    }

    fun lockTheme(context: Context): LockTheme =
        LockTheme.entries.getOrElse(prefs(context).getInt(LOCK_THEME, 0)) { LockTheme.HIRZ }

    fun setLockTheme(context: Context, theme: LockTheme) {
        prefs(context).edit().putInt(LOCK_THEME, theme.ordinal).apply()
    }

    private val adjustFlow = MutableStateFlow(0)

    /** Ticks whenever [setLockAdjust] is called, so what is on screen follows the sliders. */
    val adjustChanges: StateFlow<Int> get() = adjustFlow

    fun lockAdjust(context: Context): LockAdjust = prefs(context).let {
        val normal = LockAdjust()
        LockAdjust(
            blur = it.getInt("lockBlur", normal.blur).coerceIn(0, 100),
            shade = it.getInt("lockShade", normal.shade).coerceIn(0, 100),
            bar = it.getInt("lockBar", normal.bar).coerceIn(0, 100),
            keys = it.getInt("lockKeys", normal.keys).coerceIn(0, 100),
        )
    }

    fun setLockAdjust(context: Context, adjust: LockAdjust) {
        prefs(context).edit()
            .putInt("lockBlur", adjust.blur)
            .putInt("lockShade", adjust.shade)
            .putInt("lockBar", adjust.bar)
            .putInt("lockKeys", adjust.keys)
            .apply()
        adjustFlow.value++
    }

    /** null when onboarding has never been started on this install. */
    fun onboardingStep(context: Context): Int? =
        prefs(context).let { if (it.contains(ONBOARDING)) it.getInt(ONBOARDING, 0) else null }

    fun setOnboardingStep(context: Context, step: Int) {
        prefs(context).edit().putInt(ONBOARDING, step).apply()
    }

    /**
     * A context whose strings and layout direction follow the chosen language.
     * Arabic is the default; digits stay Western in both languages.
     */
    fun localized(base: Context): Context {
        val locale = when (language(base)) {
            LanguageMode.ARABIC -> Locale.forLanguageTag("ar-EG-u-nu-latn")
            LanguageMode.ENGLISH -> Locale.forLanguageTag("en")
            LanguageMode.SYSTEM -> {
                // Undo whichever language the app set as the process default earlier.
                Locale.setDefault(Resources.getSystem().configuration.locales[0])
                return base
            }
        }
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
