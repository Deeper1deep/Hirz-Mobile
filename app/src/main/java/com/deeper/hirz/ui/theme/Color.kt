package com.deeper.hirz.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colour tokens. Screens read them through HirzTheme.colors only.
 * [accent] fills; [accentText] is the same hue tuned to stay readable as text.
 */
data class HirzColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val secondary: Color,
    val text: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val divider: Color,
    val isDark: Boolean,
)

val HirzDarkColors = HirzColors(
    background = Color(0xFF0B1220),
    surface = Color(0xFF141F30),
    surfaceHigh = Color(0xFF19263A),
    accent = Color(0xFF36C6B0),
    accentText = Color(0xFF36C6B0),
    onAccent = Color(0xFF04201C),
    secondary = Color(0xFF6C8CFF),
    text = Color(0xFFF4F7FC),
    textSecondary = Color(0xFF94A3B8),
    success = Color(0xFF35C995),
    warning = Color(0xFFF2B65D),
    danger = Color(0xFFF06B75),
    divider = Color(0xFF263449),
    isDark = true,
)

val HirzLightColors = HirzColors(
    background = Color(0xFFF5F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFFFFFFF),
    accent = Color(0xFF008F83),
    accentText = Color(0xFF00756B),
    onAccent = Color(0xFFFFFFFF),
    secondary = Color(0xFF4269D9),
    text = Color(0xFF172337),
    textSecondary = Color(0xFF68778D),
    success = Color(0xFF127A55),
    warning = Color(0xFF8F5F0A),
    danger = Color(0xFFC03440),
    divider = Color(0xFFDFE5EF),
    isDark = false,
)

val LocalHirzColors = staticCompositionLocalOf { HirzDarkColors }

object HirzTheme {
    val colors: HirzColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHirzColors.current
}
