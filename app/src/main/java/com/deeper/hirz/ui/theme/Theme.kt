package com.deeper.hirz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun scheme(c: HirzColors) =
    (if (c.isDark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accent.copy(alpha = 0.18f),
        onPrimaryContainer = c.text,
        secondary = c.secondary,
        onSecondary = c.onAccent,
        secondaryContainer = c.accent.copy(alpha = 0.18f),
        onSecondaryContainer = c.text,
        tertiary = c.secondary,
        tertiaryContainer = c.secondary.copy(alpha = 0.18f),
        onTertiaryContainer = c.text,
        background = c.background,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surfaceHigh,
        onSurfaceVariant = c.textSecondary,
        surfaceContainerLowest = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.surfaceHigh,
        surfaceContainerHighest = if (c.isDark) c.surfaceHigh else c.background,
        outline = c.textSecondary,
        outlineVariant = c.divider,
        error = c.danger,
    )

// Line heights are generous so Arabic dots and marks are never clipped, and no
// style tracks letters apart, which would break Arabic joining.
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = HirzFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
)

private val HirzType = Typography(
    displayLarge = style(40, 56, FontWeight.SemiBold),
    displayMedium = style(36, 50, FontWeight.SemiBold),
    displaySmall = style(32, 46, FontWeight.SemiBold),
    headlineLarge = style(28, 42, FontWeight.SemiBold),
    headlineMedium = style(24, 36, FontWeight.SemiBold),
    headlineSmall = style(22, 34, FontWeight.SemiBold),
    titleLarge = style(20, 31, FontWeight.SemiBold),
    titleMedium = style(16, 26, FontWeight.Medium),
    titleSmall = style(14, 22, FontWeight.Medium),
    bodyLarge = style(16, 26),
    bodyMedium = style(14, 23),
    bodySmall = style(12, 20),
    labelLarge = style(14, 21, FontWeight.Medium),
    labelMedium = style(12, 18, FontWeight.Medium),
    labelSmall = style(11, 17, FontWeight.Medium),
)

// The bold direction: titles far above body text in both size and weight.
private val BoldType = HirzType.copy(
    headlineLarge = style(34, 50, FontWeight.SemiBold),
    headlineMedium = style(28, 42, FontWeight.SemiBold),
    titleLarge = style(22, 34, FontWeight.SemiBold),
    titleMedium = style(16, 26, FontWeight.SemiBold),
    bodyMedium = style(14, 23, FontWeight.Light),
    bodySmall = style(12, 20, FontWeight.Light),
)

private val HirzShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun HirzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // A lock screen theme brings its own.
    palette: HirzColors? = null,
    content: @Composable () -> Unit,
) {
    val bold = LocalDesignStyle.current == DesignStyle.BOLD
    val colors = palette ?: when {
        bold -> if (darkTheme) BrassDarkColors else BrassLightColors
        darkTheme -> HirzDarkColors
        else -> HirzLightColors
    }
    CompositionLocalProvider(LocalHirzColors provides colors) {
        MaterialTheme(
            colorScheme = scheme(colors),
            typography = if (bold) BoldType else HirzType,
            shapes = HirzShapes,
            content = content,
        )
    }
}
