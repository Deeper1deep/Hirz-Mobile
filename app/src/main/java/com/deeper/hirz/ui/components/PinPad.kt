package com.deeper.hirz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzWhiteLow

@Composable
fun PinDots(length: Int, filled: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        repeat(length) { index ->
            Box(
                Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (index < filled) HirzPrimary else HirzWhiteLow),
            )
        }
    }
}

/**
 * The number pad used by the lock screen and by code setup. Digits follow the
 * device locale, so Arabic shows Arabic-Indic numerals.
 */
@Composable
fun PinPad(
    onDigit: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onBiometric: (() -> Unit)? = null,
    biometricLabel: String = "",
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(1, 2, 3, 4, 5, 6, 7, 8, 9).chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                row.forEach { digit ->
                    PadKey(
                        label = formatCount(digit),
                        modifier = Modifier.weight(1f),
                        onClick = { onDigit(digit.toString()) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PadKey(
                label = biometricLabel,
                modifier = Modifier.weight(1f),
                muted = true,
                onClick = { onBiometric?.invoke() },
            )
            PadKey(
                label = formatCount(0),
                modifier = Modifier.weight(1f),
                onClick = { onDigit("0") },
            )
            PadKey(
                label = "\u232B",
                modifier = Modifier.weight(1f),
                muted = true,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun PadKey(
    label: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(CircleShape)
            .background(if (muted) Color.Transparent else HirzWhiteLow.copy(alpha = 0.08f))
            .clickable(enabled = label.isNotEmpty(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (muted) {
                MaterialTheme.typography.labelLarge
            } else {
                MaterialTheme.typography.titleLarge
            },
            fontWeight = if (muted) FontWeight.Medium else FontWeight.Normal,
            color = if (muted) HirzTextFaint else HirzText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PinHeader(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = HirzText)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = HirzTextFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
    }
}
