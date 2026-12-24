package com.deeper.hirz.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Hirz is dark only: the lock lives behind the user's apps, not in a light room.
private val HirzColors = darkColorScheme(
    primary = HirzPrimary,
    onPrimary = Color(0xFF08120E),
    primaryContainer = HirzPrimaryDeep,
    onPrimaryContainer = HirzText,
    secondary = HirzPrimary,
    onSecondary = Color(0xFF08120E),
    background = HirzInk,
    onBackground = HirzText,
    surface = HirzSurface,
    onSurface = HirzText,
    surfaceVariant = HirzSurfaceHigh,
    onSurfaceVariant = HirzTextMuted,
    outline = Color(0xFF25302D),
    error = HirzDanger,
    onError = Color.White,
)

// One type scale: 34 / 30 / 23 / 16 / 13 / 12.
private val HirzType = Typography(
    headlineLarge = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 44.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.6.sp),
    labelSmall = TextStyle(fontFamily = HirzFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
)

private val HirzShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HirzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HirzColors,
        typography = HirzType,
        shapes = HirzShapes,
        content = content,
    )
}
