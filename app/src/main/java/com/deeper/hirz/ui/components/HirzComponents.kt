package com.deeper.hirz.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.ui.theme.HirzTheme

/** The base of every Hirz screen. */
@Composable
fun HirzScreen(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = HirzTheme.colors
    Box(modifier = modifier.fillMaxSize().background(colors.backgroundBrush)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.07f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        content()
    }
}

@Composable
fun HirzScreenHeader(title: String, subtitle: String? = null) {
    val colors = HirzTheme.colors
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = colors.text)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
fun HirzSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = HirzTheme.colors.textSecondary,
        modifier = modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp),
    )
}

@Composable
fun HirzCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = HirzTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.cardBrush)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun HirzHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(HirzTheme.colors.outline.copy(alpha = 0.6f)))
}

@Composable
fun HirzRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    divider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = HirzTheme.colors
    Column(Modifier.fillMaxWidth()) {
        if (divider) HirzHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.text)
                if (subtitle != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

@Composable
fun HirzValue(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = HirzTheme.colors.textSecondary,
    )
}

@Composable
fun HirzChevron() {
    Text(
        text = "\u2039",
        style = MaterialTheme.typography.titleLarge,
        color = HirzTheme.colors.textSecondary,
    )
}

@Composable
fun HirzTile(letter: String, size: Int = 42, tinted: Boolean = false) {
    val colors = HirzTheme.colors
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 3).dp))
            .background(if (tinted) colors.accent.copy(alpha = 0.16f) else colors.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (tinted) colors.accent else colors.text,
        )
    }
}

@Composable
fun HirzSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Box(
        modifier = modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) colors.accent else colors.surfaceHigh)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) colors.onAccent else colors.textSecondary),
        )
    }
}

@Composable
fun HirzStatusDot(active: Boolean, size: Int = 8) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(if (active) HirzTheme.colors.accent else HirzTheme.colors.textSecondary),
    )
}

@Composable
fun HirzStatusLine(text: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HirzStatusDot(active)
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTheme.colors.textSecondary,
        )
    }
}

/** Primary action. Accent-filled in light mode, near-white in dark. */
@Composable
fun HirzPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = HirzTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.buttonBrush)
            .then(if (enabled) Modifier else Modifier.alpha(0.45f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (colors.isDark) Color(0xFF0A1512) else colors.onAccent,
        )
    }
}

@Composable
fun HirzSoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceHigh)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.text,
        )
    }
}

@Composable
fun HirzChip(text: String, positive: Boolean = true) {
    val colors = HirzTheme.colors
    val tint = if (positive) colors.accent else colors.textSecondary
    Box(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
fun HirzSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = HirzTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceHigh)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(colors.textSecondary),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun HirzStatCard(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(colors.cardBrush)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = colors.text)
        Spacer(Modifier.height(5.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}

@Composable
fun HirzEmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun HirzFooterNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = HirzTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun HirzSpacedRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Floating action: the contextual way to add apps. */
@Composable
fun HirzFab(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(colors.accent)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "+",
            style = MaterialTheme.typography.titleLarge,
            color = colors.onAccent,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onAccent,
        )
    }
}

/**
 * The protection mark: a shield with a keyhole, drawn rather than imported, so
 * it stays crisp and takes the accent colour of the current theme.
 */
@Composable
fun HirzShieldVisual(size: Int = 96, active: Boolean = true, modifier: Modifier = Modifier) {
    val colors = HirzTheme.colors
    val fill = if (active) colors.accent else colors.textSecondary
    Canvas(modifier = modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.04f)
            lineTo(w * 0.92f, h * 0.20f)
            lineTo(w * 0.92f, h * 0.52f)
            cubicTo(w * 0.92f, h * 0.78f, w * 0.70f, h * 0.92f, w * 0.5f, h * 0.98f)
            cubicTo(w * 0.30f, h * 0.92f, w * 0.08f, h * 0.78f, w * 0.08f, h * 0.52f)
            lineTo(w * 0.08f, h * 0.20f)
            close()
        }
        drawPath(shield, brush = Brush.verticalGradient(listOf(fill, fill.copy(alpha = 0.65f))))
        drawCircle(
            color = colors.onAccent.copy(alpha = 0.9f),
            radius = w * 0.09f,
            center = Offset(w * 0.5f, h * 0.44f),
        )
        drawRoundRect(
            color = colors.onAccent.copy(alpha = 0.9f),
            topLeft = Offset(w * 0.465f, h * 0.50f),
            size = Size(w * 0.07f, h * 0.20f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.035f),
        )
        if (!active) {
            drawPath(
                shield,
                color = colors.textSecondary,
                style = Stroke(width = w * 0.02f),
            )
        }
    }
}

@Composable
fun HirzRowDivider(visible: Boolean) {
    if (visible) HirzHairline()
}
