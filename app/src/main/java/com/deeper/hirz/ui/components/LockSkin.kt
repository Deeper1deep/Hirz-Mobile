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

/** How much of the theme's own background stays over a photo, so that text on it can be read. */
/** The softest the photo can be made, in dp, at 100. */
private const val MAX_BLUR = 25f

/**
 * The chosen look around the code screen: its colours and, if the owner picked one, the
 * photo behind them, blurred and dimmed.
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
    val photo by produceState<android.graphics.Bitmap?>(null) {
        value = withContext(Dispatchers.IO) { Wallpaper.load(context, soft = !canBlur) }
    }
    val blur = AppPrefs.lockBlur(context)
    val dim = AppPrefs.lockDim(context)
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
        CompositionLocalProvider(
            LocalLockLook provides LockLook(
                theme,
                overPhoto = photo != null,
                barAlpha = AppPrefs.lockBar(context) / 100f,
                keyAlpha = AppPrefs.lockKeys(context) / 100f,
            ),
        ) {
            val background = HirzTheme.colors.background
            Box(Modifier.fillMaxSize().background(background)) {
                photo?.let {
                    Image(
                        it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().testTag("wallpaper")
                            // The owner's own setting: 0 leaves the photo exactly as it is.
                            .then(
                                if (canBlur && blur > 0) Modifier.blur((blur / 100f * MAX_BLUR).dp) else Modifier,
                            ),
                    )
                    if (dim > 0) {
                        Box(Modifier.fillMaxSize().background(background.copy(alpha = dim / 100f)))
                    }
                }
                content()
            }
        }
    }
}
