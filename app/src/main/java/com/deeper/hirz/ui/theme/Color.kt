package com.deeper.hirz.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * "Quiet protection": one palette pair, dark by default, light fully supported.
 * Every screen reads colours through HirzTheme.colors, never from a constant.
 */
data class HirzColors(
    val background: Color,
    val secondary: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val accent: Color,
    val accentSoft: Color,
    val text: Color,
    val textSecondary: Color,
    val outline: Color,
    val warning: Color,
    val danger: Color,
    val onAccent: Color,
    val isDark: Boolean,
) {
    val cardBrush: Brush
        get() = if (isDark) {
            Brush.verticalGradient(
                listOf(surface.copy(alpha = 1f), secondary.copy(alpha = 1f)),
            )
        } else {
            Brush.verticalGradient(listOf(surface, surface))
        }

    val buttonBrush: Brush
        get() = if (isDark) {
            Brush.verticalGradient(listOf(Color(0xFFF2F7F4), Color(0xFFDDE6E1)))
        } else {
            Brush.verticalGradient(listOf(accent, accent))
        }

    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(background, background, background))
}

val HirzDarkColors = HirzColors(
    background = Color(0xFF101715),
    secondary = Color(0xFF17211D),
    surface = Color(0xFF1D2924),
    surfaceHigh = Color(0xFF24322C),
    accent = Color(0xFF52D6A0),
    accentSoft = Color(0xFFA4E8C8),
    text = Color(0xFFF3F7F4),
    textSecondary = Color(0xFF9AA9A1),
    outline = Color(0xFF2C3A34),
    warning = Color(0xFFE8B85C),
    danger = Color(0xFFE36D70),
    onAccent = Color(0xFF0A1512),
    isDark = true,
)

val HirzLightColors = HirzColors(
    background = Color(0xFFF5F4EF),
    secondary = Color(0xFFEAEDE7),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF2F4F0),
    accent = Color(0xFF16865D),
    accentSoft = Color(0xFFBFE8D5),
    text = Color(0xFF192522),
    textSecondary = Color(0xFF5C6B64),
    outline = Color(0xFFDCE2DC),
    warning = Color(0xFF9A6B12),
    danger = Color(0xFFB23B3E),
    onAccent = Color(0xFFFFFFFF),
    isDark = false,
)

val LocalHirzColors = staticCompositionLocalOf { HirzDarkColors }

object HirzTheme {
    val colors: HirzColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHirzColors.current
}

// Dark-only aliases, kept for the lock overlay and the components that always
// render over a dark screen.
val HirzInk = HirzDarkColors.background
val HirzInkTop = Color(0xFF131B18)
val HirzInkDeep = Color(0xFF0C1210)
val HirzSurface = HirzDarkColors.surface
val HirzSurfaceHigh = HirzDarkColors.surfaceHigh
val HirzPrimary = HirzDarkColors.accent
val HirzPrimaryDeep = Color(0xFF0B3B2E)
val HirzText = HirzDarkColors.text
val HirzTextSoft = Color(0xFFCBD7D2)
val HirzTextDim = HirzDarkColors.textSecondary
val HirzTextMuted = Color(0xFF7C8B84)
val HirzTextFaint = Color(0xFF61706A)
val HirzHairline = Color(0x14FFFFFF)
val HirzWhiteLow = Color(0x14FFFFFF)
val HirzWarning = HirzDarkColors.warning
val HirzDanger = HirzDarkColors.danger

val HirzCardBrush = Brush.verticalGradient(
    listOf(HirzDarkColors.surface, HirzDarkColors.secondary),
)
val HirzButtonBrush = Brush.verticalGradient(listOf(Color(0xFFF2F7F4), Color(0xFFDDE6E1)))
val HirzSoftButtonBrush = Brush.verticalGradient(listOf(Color(0x17FFFFFF), Color(0x09FFFFFF)))
val HirzTileBrush = Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x07FFFFFF)))
val HirzBackgroundBrush = Brush.verticalGradient(listOf(HirzInkTop, HirzInk, HirzInkDeep))
val HirzTopGlowBrush = Brush.verticalGradient(
    listOf(Color(0x1A52D6A0), Color(0x0852D6A0), Color(0x0052D6A0)),
)
