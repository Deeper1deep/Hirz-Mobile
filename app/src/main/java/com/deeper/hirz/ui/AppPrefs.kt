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
    private const val LOCK_BLUR = "lockBlur"
    private const val LOCK_DIM = "lockDim"
    private const val LOCK_BAR = "lockBar"
    private const val LOCK_KEYS = "lockKeys"

    /** Stored step once onboarding is complete. */
    const val DONE = -1

    private val themeFlow = MutableStateFlow<ThemeMode?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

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

    /** 0 to 100: how soft the photo behind the lock screen is. 0 is the photo as it is. */
    fun lockBlur(context: Context): Int = prefs(context).getInt(LOCK_BLUR, 0).coerceIn(0, 100)

    fun setLockBlur(context: Context, value: Int) {
        prefs(context).edit().putInt(LOCK_BLUR, value.coerceIn(0, 100)).apply()
    }

    /** 0 to 100: how dark the layer over the photo is. */
    fun lockDim(context: Context): Int = prefs(context).getInt(LOCK_DIM, 66).coerceIn(0, 100)

    fun setLockDim(context: Context, value: Int) {
        prefs(context).edit().putInt(LOCK_DIM, value.coerceIn(0, 100)).apply()
    }

    /** 0 to 100: how solid the bar the code is typed in is. */
    fun lockBar(context: Context): Int = prefs(context).getInt(LOCK_BAR, 100).coerceIn(0, 100)

    fun setLockBar(context: Context, value: Int) {
        prefs(context).edit().putInt(LOCK_BAR, value.coerceIn(0, 100)).apply()
    }

    /** 0 to 100: how solid the number keys are, so the photo can show through them. */
    fun lockKeys(context: Context): Int = prefs(context).getInt(LOCK_KEYS, 100).coerceIn(0, 100)

    fun setLockKeys(context: Context, value: Int) {
        prefs(context).edit().putInt(LOCK_KEYS, value.coerceIn(0, 100)).apply()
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
