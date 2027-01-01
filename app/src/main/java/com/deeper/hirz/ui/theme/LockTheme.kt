package com.deeper.hirz.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R

enum class KeyStyle { ROUND, SQUARE, FLAT, RING }

private val NightColors = HirzDarkColors.copy(
    background = Color(0xFF050507),
    surface = Color(0xFF16161B),
    surfaceHigh = Color(0xFF202027),
    accent = Color(0xFFE9E9F0),
    accentText = Color(0xFFE9E9F0),
    onAccent = Color(0xFF101014),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA5A5B0),
    divider = Color(0xFF2B2B33),
)

private val SandColors = HirzLightColors.copy(
    background = Color(0xFFF3EBDD),
    surface = Color(0xFFFFFAF0),
    surfaceHigh = Color(0xFFFFFAF0),
    accent = Color(0xFF9A5B22),
    accentText = Color(0xFF86491A),
    onAccent = Color(0xFFFFFFFF),
    text = Color(0xFF2E2317),
    textSecondary = Color(0xFF6E5D49),
    danger = Color(0xFFA8272F),
    divider = Color(0xFFD9CBB2),
)

private val EmeraldColors = HirzDarkColors.copy(
    background = Color(0xFF06231D),
    surface = Color(0xFF0D3229),
    surfaceHigh = Color(0xFF124036),
    accent = Color(0xFFD9B867),
    accentText = Color(0xFFE5C77C),
    onAccent = Color(0xFF231B05),
    text = Color(0xFFF2F7F2),
    textSecondary = Color(0xFFA7C4B8),
    danger = Color(0xFFFF8A90),
    divider = Color(0xFF1F5345),
)

/**
 * The finished looks of the lock screen. [HIRZ] is the app's own and follows its light or
 * dark setting; the others bring their own colours. The order is what is saved.
 */
enum class LockTheme(
    @StringRes val title: Int,
    val colors: HirzColors?,
    val keys: KeyStyle,
    val lineCorner: Dp,
    val keyGap: Dp,
    /** The app name and message sit on a panel. */
    val panel: Boolean = false,
    val largeTitle: Boolean = false,
) {
    HIRZ(R.string.theme_hirz, null, KeyStyle.ROUND, 28.dp, 24.dp),
    NIGHT(R.string.theme_night, NightColors, KeyStyle.FLAT, 6.dp, 32.dp, largeTitle = true),
    SAND(R.string.theme_sand, SandColors, KeyStyle.SQUARE, 14.dp, 14.dp, panel = true),
    EMERALD(R.string.theme_emerald, EmeraldColors, KeyStyle.RING, 28.dp, 22.dp),
}

/** What the code screen's parts need to know about the look around them. */
data class LockLook(
    val theme: LockTheme = LockTheme.HIRZ,
    val overPhoto: Boolean = false,
    val barAlpha: Float = 1f,
    val keyAlpha: Float = 1f,
    /** How dark the shade behind text is. Only used over a photo. */
    val shade: Float = 0f,
) {
    /** Too little of the bar's own face is left to carry dark text over a photo. */
    val barIsClear get() = overPhoto && barAlpha < 0.6f
    val keysAreClear get() = overPhoto && keyAlpha < 0.6f
}

val LocalLockLook = staticCompositionLocalOf { LockLook() }
