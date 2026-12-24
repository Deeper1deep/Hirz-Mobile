package com.deeper.hirz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HirzDarkColors = darkColorScheme(
    // green accent, deep ink surfaces
    primary = HirzPrimary,
    onPrimary = Color.White,
    primaryContainer = HirzPrimaryDark,
    onPrimaryContainer = HirzText,
    secondary = HirzAccent,
    onSecondary = HirzInk,
    background = HirzInk,
    onBackground = HirzText,
    surface = HirzSurface,
    onSurface = HirzText,
    surfaceVariant = HirzSurfaceHigh,
    onSurfaceVariant = HirzTextMuted,
    outline = HirzOutline,
    error = HirzDanger,
)

private val HirzLightColors = lightColorScheme(
    primary = HirzPrimary,
    onPrimary = Color.White,
    secondary = HirzAccent,
    onSecondary = Color.White,
    background = Color(0xFFF5F8FC),
    onBackground = Color(0xFF0F1620),
    surface = Color.White,
    onSurface = Color(0xFF0F1620),
    surfaceVariant = Color(0xFFE6EDF6),
    onSurfaceVariant = Color(0xFF4A5A6B),
    outline = Color(0xFFCBD5E1),
    error = HirzDanger,
)

private val HirzTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
)

private val HirzShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HirzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) HirzDarkColors else HirzLightColors,
        typography = HirzTypography,
        shapes = HirzShapes,
        content = content,
    )
}
