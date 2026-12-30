package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.deeper.hirz.ui.LockAdjust
import com.deeper.hirz.ui.components.softShade
import kotlin.math.roundToInt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.deeper.hirz.MainActivity
import com.deeper.hirz.R
import com.deeper.hirz.system.Wallpaper
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.findActivity
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzPage
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.LockSkin
import com.deeper.hirz.ui.components.PageGutter
import com.deeper.hirz.ui.components.SectionTitle
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.KeyStyle
import com.deeper.hirz.ui.theme.LocalLockLook
import com.deeper.hirz.ui.theme.LockTheme

/** Pick the lock screen's theme from small pictures of each, and the photo behind it. */
@Composable
fun LooksScreen(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(AppPrefs.lockTheme(context)) }
    val version by Wallpaper.version.collectAsState()
    val hasPhoto = remember(version) { Wallpaper.exists(context) }

    HirzPage(title = stringResource(R.string.lockstyle_title), modifier = modifier, onBack = onBack) {
        SectionTitle(stringResource(R.string.lockstyle_themes))
        LockTheme.entries.chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEach { theme ->
                    ThemeChoice(
                        theme,
                        selected = theme == chosen,
                        version = version,
                        modifier = Modifier.weight(1f),
                    ) {
                        AppPrefs.setLockTheme(context, theme)
                        chosen = theme
                    }
                }
            }
        }
        SectionTitle(stringResource(R.string.lockstyle_adjust))
        var adjust by remember { mutableStateOf(AppPrefs.lockAdjust(context)) }
        fun change(next: LockAdjust) {
            adjust = next
            AppPrefs.setLockAdjust(context, next)
        }
        // A picture right above the sliders, so their effect is seen while they move.
        Box(
            Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 6.dp)
                .height(250.dp).clip(RoundedCornerShape(20.dp)),
        ) {
            key(version) { LockSkin(chosen, ownsWindow = false) { Miniature() } }
        }
        HirzCard {
            if (hasPhoto) {
                Adjuster(R.string.adjust_blur, adjust.blur, "adjust-blur") { change(adjust.copy(blur = it)) }
                Adjuster(R.string.adjust_shade, adjust.shade, "adjust-shade") { change(adjust.copy(shade = it)) }
            }
            Adjuster(R.string.adjust_bar, adjust.bar, "adjust-bar") { change(adjust.copy(bar = it)) }
            Adjuster(R.string.adjust_keys, adjust.keys, "adjust-keys") { change(adjust.copy(keys = it)) }
        }
        SectionTitle(stringResource(R.string.lockstyle_background))
        HirzCard {
            HirzRow(
                title = stringResource(R.string.lockstyle_pick),
                subtitle = stringResource(
                    if (Wallpaper.lastFailed) R.string.lockstyle_failed else R.string.lockstyle_pick_body,
                ),
                icon = R.drawable.ic_apps,
                tone = if (Wallpaper.lastFailed) Tone.WARNING else Tone.NEUTRAL,
                onClick = { (context.findActivity() as? MainActivity)?.pickWallpaper() },
            )
            if (hasPhoto) {
                HirzRow(
                    title = stringResource(R.string.lockstyle_plain),
                    icon = R.drawable.ic_hidden,
                    onClick = { Wallpaper.remove(context) },
                )
            }
        }
    }
}

@Composable
private fun Adjuster(title: Int, value: Int, tag: String, onChange: (Int) -> Unit) {
    val label = stringResource(title)
    Column(Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = HirzTheme.colors.text)
            Text("\u2066$value%\u2069", style = MaterialTheme.typography.titleSmall, color = HirzTheme.colors.textSecondary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.testTag(tag).semantics { contentDescription = label },
        )
    }
}

@Composable
private fun ThemeChoice(
    theme: LockTheme,
    selected: Boolean,
    version: Int,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val colors = HirzTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .testTag("theme-" + theme.name)
            .clip(shape)
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.accent else colors.divider, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onPick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(14.dp))) {
            // Loaded again when the photo changes.
            key(version) { LockSkin(theme, ownsWindow = false) { Miniature() } }
        }
        Text(
            stringResource(theme.title),
            style = MaterialTheme.typography.titleSmall,
            color = colors.text,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** The lock screen in small: an icon, a name, the code line and the pad in the theme's shape. */
@Composable
private fun Miniature() {
    val look = LocalLockLook.current
    val colors = HirzTheme.colors
    val keys = look.theme.keys
    val keyShape = if (keys == KeyStyle.SQUARE) RoundedCornerShape(5.dp) else CircleShape
    Column(
        Modifier.fillMaxWidth().padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(colors.accent))
        val title = Modifier.size(if (look.theme.largeTitle) 70.dp else 52.dp, if (look.theme.largeTitle) 9.dp else 7.dp)
        Box(
            when {
                look.overPhoto -> Modifier.softShade(look.shade)
                look.theme.panel -> Modifier.clip(RoundedCornerShape(6.dp)).background(colors.surface)
                else -> Modifier
            }.padding(6.dp),
        ) {
            Box(title.clip(CircleShape).background(if (look.overPhoto) Color.White else colors.text))
        }
        Box(
            Modifier
                .size(100.dp, 18.dp)
                .clip(RoundedCornerShape(look.theme.lineCorner / 2))
                .background(colors.surface.copy(alpha = look.barAlpha))
                .border(1.dp, colors.divider.copy(alpha = look.barAlpha), RoundedCornerShape(look.theme.lineCorner / 2)),
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            listOf("123", "456", "789").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(look.theme.keyGap / 3)) {
                    row.forEach { digit ->
                        val face = when (keys) {
                            KeyStyle.FLAT -> Modifier
                            KeyStyle.RING -> Modifier.border(1.dp, colors.accent.copy(alpha = look.keyAlpha), keyShape)
                            else -> Modifier.background(colors.surface.copy(alpha = look.keyAlpha))
                                .border(1.dp, colors.divider.copy(alpha = look.keyAlpha), keyShape)
                        }
                        Box(
                            Modifier
                                .width(if (keys == KeyStyle.SQUARE) 30.dp else 26.dp)
                                .height(26.dp)
                                .clip(keyShape)
                                .then(face),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                digit.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (look.keysAreClear) Color.White else colors.text,
                            )
                        }
                    }
                }
            }
        }
    }
}
