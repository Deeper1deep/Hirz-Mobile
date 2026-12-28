package com.deeper.hirz.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.ui.theme.HirzTheme

const val PIN_LENGTH = 4

/** Fills left to right in both languages, like the number it stands for. */
@Composable
fun PinDots(filled: Int, error: Boolean, modifier: Modifier = Modifier, length: Int = PIN_LENGTH) {
    val colors = HirzTheme.colors
    val description = stringResource(R.string.pin_entered, filled, length)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier.semantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            repeat(length) { index ->
                val on = index < filled
                val scale by animateFloatAsState(if (on) 1f else 0.8f, label = "dot")
                val color by animateColorAsState(
                    when {
                        error -> colors.danger
                        on -> colors.accent
                        else -> Color.Transparent
                    },
                    label = "dotColor",
                )
                Box(
                    Modifier
                        .size(16.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.5.dp, if (error) colors.danger else if (on) colors.accent else colors.textSecondary, CircleShape),
                )
            }
        }
    }
}

/**
 * The number pad. It keeps the phone keypad order (1 2 3 from the left) even in
 * Arabic, as Android's own lock screen does.
 */
@Composable
fun PinPad(
    onDigit: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    keySize: Dp = 72.dp,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            listOf("123", "456", "789").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { digit ->
                        Key(keySize, enabled, onClick = { onDigit(digit.toString()) }, tag = "key-$digit") {
                            KeyLabel(digit.toString(), enabled)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (onBiometric != null) {
                    val label = stringResource(R.string.lock_biometric)
                    Key(keySize, true, onClick = onBiometric, filled = false, description = label, tag = "key-biometric") {
                        Icon(painterResource(R.drawable.ic_fingerprint), null, tint = HirzTheme.colors.accentText, modifier = Modifier.size(32.dp))
                    }
                } else {
                    Spacer(Modifier.size(keySize))
                }
                Key(keySize, enabled, onClick = { onDigit("0") }, tag = "key-0") { KeyLabel("0", enabled) }
                val delete = stringResource(R.string.delete_digit)
                Key(keySize, enabled, onClick = onDelete, filled = false, description = delete, tag = "key-delete") {
                    Icon(painterResource(R.drawable.ic_backspace), null, tint = HirzTheme.colors.textSecondary, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
private fun KeyLabel(text: String, enabled: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        color = if (enabled) HirzTheme.colors.text else HirzTheme.colors.textSecondary,
    )
}

@Composable
private fun Key(
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    filled: Boolean = true,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = HirzTheme.colors
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(size)
            .testTag(tag)
            .clip(CircleShape)
            .then(if (filled) Modifier.background(colors.surface).border(1.dp, colors.divider, CircleShape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}
