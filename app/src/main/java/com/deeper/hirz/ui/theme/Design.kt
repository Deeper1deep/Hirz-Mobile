package com.deeper.hirz.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Two directions for the same design system, kept side by side until the owner picks one.
 * [QUIET] is calm and flat. [BOLD] is ink and brass: a seal as the signature, depth on
 * surfaces and keys, and a stronger type hierarchy. The app ships [QUIET] until then.
 */
enum class DesignStyle { QUIET, BOLD }

val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.QUIET }

/** The brass the seal is struck in, light to dark. */
object Brass {
    val light = Color(0xFFF6E2AE)
    val mid = Color(0xFFD4A857)
    val dark = Color(0xFF8C6524)
}

val BrassDarkColors = HirzDarkColors.copy(
    background = Color(0xFF090D16),
    surface = Color(0xFF141B29),
    surfaceHigh = Color(0xFF222C40),
    accent = Color(0xFFD4A857),
    accentText = Color(0xFFE6C47E),
    onAccent = Color(0xFF231803),
    secondary = Color(0xFF4FC3B0),
    text = Color(0xFFFBF7EE),
    textSecondary = Color(0xFFA9B1C2),
    warning = Color(0xFFF08A4B),
    divider = Color(0xFF2A3449),
)

val BrassLightColors = HirzLightColors.copy(
    background = Color(0xFFF1ECE1),
    surface = Color(0xFFFCF9F2),
    surfaceHigh = Color(0xFFFFFFFF),
    accent = Color(0xFF8A6119),
    accentText = Color(0xFF755012),
    onAccent = Color(0xFFFFFFFF),
    text = Color(0xFF141A28),
    textSecondary = Color(0xFF5A5F6E),
    warning = Color(0xFFA64B12),
    divider = Color(0xFFDDD3BE),
)
