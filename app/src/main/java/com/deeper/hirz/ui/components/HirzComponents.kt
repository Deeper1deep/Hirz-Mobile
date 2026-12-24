package com.deeper.hirz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.ui.theme.HirzBackgroundBrush
import com.deeper.hirz.ui.theme.HirzButtonBrush
import com.deeper.hirz.ui.theme.HirzCardBrush
import com.deeper.hirz.ui.theme.HirzHairline
import com.deeper.hirz.ui.theme.HirzInk
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzSoftButtonBrush
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextDim
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzTileBrush
import com.deeper.hirz.ui.theme.HirzTopGlowBrush
import com.deeper.hirz.ui.theme.HirzWhiteLow

/**
 * The base of every Hirz screen: near-black vertical wash with one faint green
 * cast at the top. No borders anywhere.
 */
@Composable
fun HirzScreen(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.fillMaxSize().background(HirzBackgroundBrush)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(HirzTopGlowBrush),
        )
        content()
    }
}

@Composable
fun HirzScreenHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(start = 26.dp, end = 26.dp, top = 34.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = HirzText)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = HirzTextMuted)
        }
    }
}

@Composable
fun HirzSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = HirzTextFaint,
        modifier = modifier.padding(start = 26.dp, end = 26.dp, top = 26.dp, bottom = 10.dp),
    )
}

/** Elevated grouped card: gradient fill plus a soft shadow, hairline rows inside. */
@Composable
fun HirzCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(HirzCardBrush)
            .padding(vertical = 6.dp),
        content = content,
    )
}

@Composable
fun HirzHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(HirzHairline))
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
    Column(Modifier.fillMaxWidth()) {
        if (divider) HirzHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = HirzText)
                if (subtitle != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HirzTextMuted,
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
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = HirzTextMuted)
}

@Composable
fun HirzChevron() {
    Text(text = "\u2039", style = MaterialTheme.typography.titleLarge, color = HirzTextFaint)
}

/** Monogram tile used instead of a real app icon until the app picker lands. */
@Composable
fun HirzTile(letter: String, size: Int = 44) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 3).dp))
            .background(HirzTileBrush),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = HirzText,
        )
    }
}

/**
 * Switch drawn by hand so it stays quiet: green track only when on, dark thumb,
 * and the thumb sits at the reading-direction end (left in Arabic).
 */
@Composable
fun HirzSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 27.dp)
            .clip(CircleShape)
            .background(if (checked) HirzPrimary.copy(alpha = 0.8f) else HirzWhiteLow)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = 3.dp)
                .size(21.dp)
                .clip(CircleShape)
                .background(if (checked) Color(0xFF08120E) else Color(0xFF8C9994)),
        )
    }
}

@Composable
fun HirzStatusDot(active: Boolean) {
    Box(
        Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(if (active) HirzPrimary else HirzTextFaint),
    )
}

@Composable
fun HirzStatusLine(text: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HirzStatusDot(active)
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = HirzTextDim)
    }
}

/** Light, near-white call to action. The accent stays reserved for state. */
@Composable
fun HirzPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(HirzButtonBrush)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0A0E0D),
        )
    }
}

@Composable
fun HirzSoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(HirzSoftButtonBrush)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = HirzText)
    }
}

@Composable
fun HirzStatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(HirzCardBrush)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = HirzText)
        Spacer(Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = HirzTextMuted)
    }
}

@Composable
fun HirzEmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = HirzTextDim,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTextMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun HirzFooterNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = HirzTextFaint,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun HirzBottomFade(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, HirzInk))),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { content() }
    }
}

@Composable
fun HirzSpacedRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), content = content)
}
