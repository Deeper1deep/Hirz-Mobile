package com.deeper.hirz.ui.components

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import com.deeper.hirz.ui.AppPrefs
import kotlin.math.pow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.deeper.hirz.system.Wallpaper
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.LocalLockLook
import com.deeper.hirz.ui.theme.LockLook
import com.deeper.hirz.ui.theme.LockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A shadow that keeps white text readable even with the shade turned off. */
val PhotoTextShadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), blurRadius = 8f)

fun TextStyle.overPhoto(): TextStyle = copy(shadow = PhotoTextShadow)

/** A dark patch with a soft edge, behind a block of text and nowhere else. */
fun Modifier.softShade(strength: Float): Modifier = drawBehind {
    if (strength <= 0f || size.height <= 0f) return@drawBehind
    val layers = 8
    // Each layer adds a little, so that together they reach the strength asked for.
    val each = 1f - (1f - strength.coerceAtMost(0.95f)).pow(1f / layers)
    val spread = 16.dp.toPx()
    repeat(layers) { index ->
        val out = spread * (1f - index / (layers - 1f))
        drawRoundRect(
            Color.Black.copy(alpha = each),
            topLeft = Offset(-out, -out),
            size = Size(size.width + 2 * out, size.height + 2 * out),
            cornerRadius = CornerRadius(20.dp.toPx() + out),
        )
    }
}

/**
 * The chosen look around the code screen: its colours and, if the owner picked one, the
 * photo behind them, as sharp as the owner left it.
 */
@Composable
fun LockSkin(
    theme: LockTheme,
    // False for the small pictures in settings, which must leave the window's bars alone.
    ownsWindow: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val changes by AppPrefs.adjustChanges.collectAsState()
    val adjust = remember(changes) { AppPrefs.lockAdjust(context) }
    val photo by produceState<android.graphics.Bitmap?>(null) {
        value = withContext(Dispatchers.IO) { Wallpaper.load(context) }
    }
    // Before Android 12 there is no live blur: the photo is drawn from a smaller copy.
    val shown = remember(photo, adjust.blur) {
        photo?.let { full ->
            if (canBlur || adjust.blur == 0) {
                full
            } else {
                val factor = 1f + adjust.blur * 0.15f
                android.graphics.Bitmap.createScaledBitmap(
                    full,
                    (full.width / factor).toInt().coerceAtLeast(1),
                    (full.height / factor).toInt().coerceAtLeast(1),
                    true,
                )
            }
        }
    }
    val own = theme.colors
    if (own != null && ownsWindow) {
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !own.isDark
                isAppearanceLightNavigationBars = !own.isDark
            }
        }
    }
    HirzTheme(darkTheme = own?.isDark ?: HirzTheme.colors.isDark, palette = own ?: HirzTheme.colors) {
        val look = LockLook(
            theme,
            overPhoto = shown != null,
            barAlpha = adjust.bar / 100f,
            keyAlpha = adjust.keys / 100f,
            shade = adjust.shade / 100f,
        )
        CompositionLocalProvider(LocalLockLook provides look) {
            Box(Modifier.fillMaxSize().background(HirzTheme.colors.background)) {
                shown?.let {
                    Image(
                        it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().testTag("wallpaper")
                            .then(if (canBlur && adjust.blur > 0) Modifier.blur((adjust.blur * 0.25f).dp) else Modifier),
                    )
                }
                content()
            }
        }
    }
}
