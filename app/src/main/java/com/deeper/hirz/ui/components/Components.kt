package com.deeper.hirz.ui.components

import com.deeper.hirz.ui.theme.DesignStyle
import com.deeper.hirz.ui.theme.LocalDesignStyle
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deeper.hirz.R
import com.deeper.hirz.data.appIcon
import com.deeper.hirz.ui.theme.Corner
import com.deeper.hirz.ui.theme.HirzTheme
import com.deeper.hirz.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val PageGutter = 20.dp

enum class Tone { ACCENT, SUCCESS, WARNING, DANGER, NEUTRAL }

@Composable
fun toneColor(tone: Tone): Color = when (tone) {
    Tone.ACCENT -> HirzTheme.colors.accentText
    Tone.SUCCESS -> HirzTheme.colors.success
    Tone.WARNING -> HirzTheme.colors.warning
    Tone.DANGER -> HirzTheme.colors.danger
    Tone.NEUTRAL -> HirzTheme.colors.textSecondary
}

/** Re-runs [block] on every return to the screen: system settings change behind our back. */
@Composable
fun OnResume(block: () -> Unit) {
    val current by rememberUpdatedState(block)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) current()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

/** A value read from the system, read again each time the user comes back. */
@Composable
fun <T> rememberOnResume(read: () -> T): T {
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }
    return remember(tick) { read() }
}

/**
 * The frame of every scrolling screen: title, optional back button, and content
 * held to a readable width on large screens.
 */
@Composable
fun HirzPage(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    scroll: Boolean = true,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(HirzTheme.colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp, top = 4.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.back),
                        tint = HirzTheme.colors.text,
                    )
                }
            }
            if (title != null) {
                Column(
                    Modifier.padding(
                        start = PageGutter,
                        end = PageGutter,
                        top = if (onBack == null) Space.xl else Space.xs,
                        bottom = Space.lg,
                    ),
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = HirzTheme.colors.text,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (LocalDesignStyle.current == DesignStyle.BOLD) {
                        Box(Modifier.padding(top = Space.xs).size(width = 48.dp, height = 3.dp).clip(CircleShape).background(HirzTheme.colors.accent))
                    }
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HirzTheme.colors.textSecondary,
                        )
                    }
                }
            }
            val body = Modifier.weight(1f).fillMaxWidth()
            Column(if (scroll) body.verticalScroll(rememberScrollState()) else body) {
                content()
                if (scroll) Spacer(Modifier.height(32.dp))
            }
            if (bottom != null) {
                Box(Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 12.dp)) { bottom() }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = PageGutter + 4.dp, end = PageGutter - 4.dp, top = Space.xl, bottom = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bold = LocalDesignStyle.current == DesignStyle.BOLD
        if (bold) {
            Box(Modifier.padding(end = Space.sm).size(width = 4.dp, height = 18.dp).clip(CircleShape).background(HirzTheme.colors.accent))
        }
        Text(
            text,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
            color = if (bold) HirzTheme.colors.text else HirzTheme.colors.textSecondary,
            modifier = Modifier.weight(1f).heightIn(min = 24.dp).semantics { heading() },
        )
        if (action != null) {
            TextButton(onClick = onAction) { Text(action, color = HirzTheme.colors.accentText) }
        }
    }
}

/**
 * The one card treatment. In the dark a lighter surface is enough to stand off the page;
 * in the light a hairline does it. [edge] is for the card that reports a state.
 */
@Composable
fun HirzSurface(
    modifier: Modifier = Modifier,
    raised: Boolean = false,
    edge: Color? = null,
    content: @Composable () -> Unit,
) {
    val colors = HirzTheme.colors
    if (LocalDesignStyle.current == DesignStyle.BOLD) {
        // Lit from above and lifted off the page.
        val top = if (raised) colors.surfaceHigh else lerp(colors.surface, colors.surfaceHigh, 0.55f)
        Box(
            modifier
                .shadow(if (raised) 16.dp else 8.dp, Corner.card)
                .clip(Corner.card)
                .background(Brush.verticalGradient(listOf(top, colors.surface)))
                .border(1.dp, edge?.let { SolidColor(it) } ?: litRim(colors.isDark), Corner.card),
            propagateMinConstraints = true,
        ) { content() }
        return
    }
    val line = edge ?: if (colors.isDark) null else colors.divider
    Surface(
        modifier = modifier,
        shape = Corner.card,
        color = if (raised) colors.surfaceHigh else colors.surface,
        border = line?.let { BorderStroke(1.dp, it) },
        content = content,
    )
}

@Composable
fun HirzCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    HirzSurface(modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = Space.xs)) {
        Column(Modifier.padding(vertical = Space.xs), content = content)
    }
}

@Composable
fun HirzIcon(@DrawableRes icon: Int, tone: Tone = Tone.NEUTRAL, size: Dp = 40.dp) {
    val color = toneColor(tone)
    val face = if (LocalDesignStyle.current == DesignStyle.BOLD) {
        // A small coin of the same metal as the seal, ringed in its tone.
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.16f))
            .border(1.5.dp, color.copy(alpha = 0.55f), CircleShape)
    } else {
        Modifier.size(size).clip(Corner.tile).background(color.copy(alpha = 0.14f))
    }
    Box(face, contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun RowBody(
    title: String,
    subtitle: String?,
    modifier: Modifier,
    leading: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
    stackTrailing: Boolean = false,
) {
    // With large text a badge or buttons beside the words squeeze them letter by letter.
    val below = stackTrailing && LocalDensity.current.fontScale >= 1.3f
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Space.lg))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = HirzTheme.colors.text)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
            }
            if (below && trailing != null) {
                Spacer(Modifier.height(6.dp))
                trailing()
            }
        }
        if (trailing != null && !below) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun HirzRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes icon: Int? = null,
    tone: Tone = Tone.NEUTRAL,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    stackTrailing: Boolean = false,
) {
    RowBody(
        title,
        subtitle,
        if (onClick != null) modifier.clickable(role = Role.Button, onClick = onClick) else modifier,
        leading ?: icon?.let { { HirzIcon(it, tone) } },
        trailing ?: if (onClick != null) {
            {
                Icon(
                    painterResource(R.drawable.ic_chevron),
                    contentDescription = null,
                    tint = HirzTheme.colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        stackTrailing,
    )
}

@Composable
fun HirzSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.accent,
            uncheckedThumbColor = colors.textSecondary,
            uncheckedTrackColor = colors.background,
            uncheckedBorderColor = colors.textSecondary,
        ),
    )
}

/** The whole row is the switch, so the target is large and TalkBack reads it as one. */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    @DrawableRes icon: Int? = null,
) {
    RowBody(
        title,
        subtitle,
        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        icon?.let { { HirzIcon(it, if (checked) Tone.ACCENT else Tone.NEUTRAL) } },
        trailing = { HirzSwitch(checked, null) },
    )
}

@Composable
fun RadioRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = HirzTheme.colors.text, modifier = Modifier.weight(1f))
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
fun StatusBadge(text: String, tone: Tone) {
    val color = toneColor(tone)
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** An explanation or a warning that needs more room than a row. */
@Composable
fun HirzBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.NEUTRAL,
    title: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val color = toneColor(tone)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = PageGutter, vertical = 6.dp)
            .clip(Corner.card)
            .background(color.copy(alpha = 0.10f))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painterResource(if (tone == Tone.WARNING || tone == Tone.DANGER) R.drawable.ic_warning else R.drawable.ic_info),
                contentDescription = null,
                tint = color,
                modifier = Modifier.padding(top = 2.dp).size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                if (title != null) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = HirzTheme.colors.text)
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = HirzTheme.colors.textSecondary)
            }
        }
        if (action != null) {
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) {
                Text(action, color = HirzTheme.colors.accentText)
            }
        }
    }
}

@Composable
fun HirzButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = Corner.pill,
        colors = ButtonDefaults.buttonColors(
            // Light mode needs the deeper teal for white text to stay readable.
            containerColor = if (HirzTheme.colors.isDark) HirzTheme.colors.accent else HirzTheme.colors.accentText,
            contentColor = HirzTheme.colors.onAccent,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun HirzOutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        shape = Corner.pill,
        border = BorderStroke(1.dp, HirzTheme.colors.divider),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(text, color = HirzTheme.colors.text, textAlign = TextAlign.Center)
    }
}

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The icon in two soft rings, so an empty screen still has a centre.
        val accent = HirzTheme.colors.accentText
        Box(
            Modifier.size(112.dp).clip(CircleShape).background(accent.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(76.dp).clip(CircleShape).background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(Space.lg))
        Text(title, style = MaterialTheme.typography.titleMedium, color = HirzTheme.colors.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = HirzTheme.colors.textSecondary, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            HirzButton(action, onAction)
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val colors = HirzTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageGutter)
            .heightIn(min = 52.dp)
            .clip(Corner.pill)
            .background(colors.surface)
            .border(1.dp, colors.divider, Corner.pill)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear), tint = colors.textSecondary)
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = if (danger) HirzTheme.colors.danger else HirzTheme.colors.accentText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = HirzTheme.colors.text) }
        },
    )
}

private val iconCache = LruCache<String, ImageBitmap>(120)

/** The real launcher icon, decoded off the main thread and cached. */
@Composable
fun AppIcon(packageName: String, size: Dp = 44.dp) {
    val context = LocalContext.current.applicationContext
    // Keyed by package, so a reused row never keeps the previous app's icon.
    var bitmap by remember(packageName) { mutableStateOf(iconCache.get(packageName)) }
    LaunchedEffect(packageName) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching { appIcon(context, packageName)?.toBitmap(144, 144)?.asImageBitmap() }.getOrNull()
            }?.also { iconCache.put(packageName, it) }
        }
    }
    val shape = RoundedCornerShape(size * 0.28f)
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(
            Modifier.size(size).clip(shape).background(HirzTheme.colors.divider),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_apps), null, tint = HirzTheme.colors.textSecondary, modifier = Modifier.size(size / 2))
        }
    }
}
