package com.deeper.hirz.ui.components

import com.deeper.hirz.ui.theme.LocalLockLook
import com.deeper.hirz.ui.theme.KeyStyle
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.deeper.hirz.data.HirzState
import com.deeper.hirz.R
import com.deeper.hirz.ui.theme.HirzTheme

/** What can be part of a code: digits in any script, stored as 0-9, and English letters. */
fun cleanCode(input: String): String = input
    .mapNotNull { char ->
        val digit = Character.digit(char, 10)
        when {
            digit >= 0 -> '0' + digit
            char in 'a'..'z' || char in 'A'..'Z' -> char
            else -> null
        }
    }
    .take(HirzState.MAX_CODE)
    .joinToString("")

/**
 * The code, shaped like a chat app's compose line: one rounded bar, the code as dots and a
 * send key at its end. Digits come from the pad; tapping the bar opens the keyboard for letters.
 * Nothing in it reacts to what was typed beyond the dots themselves.
 */
@Composable
fun CodeLine(
    code: String,
    onCode: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onFocus: (Boolean) -> Unit = {},
) {
    val colors = HirzTheme.colors
    var field by remember { mutableStateOf(TextFieldValue(code, TextRange(code.length))) }
    // A change from outside (the pad, or clearing) puts the caret back at the end.
    val shown = if (field.text == code) field else TextFieldValue(code, TextRange(code.length))
    val look = LocalLockLook.current
    val corner = RoundedCornerShape(look.theme.lineCorner)
    val label = stringResource(R.string.code_field)
    val done = stringResource(R.string.code_done)
    Row(
        modifier
            .fillMaxWidth()
            .clip(corner)
            .background(colors.surface.copy(alpha = look.barAlpha))
            .border(1.dp, colors.divider.copy(alpha = look.barAlpha), corner)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // As wide as the send key and its gap, so the code sits in the middle of the bar.
        Spacer(Modifier.width(52.dp))
        BasicTextField(
            value = shown,
            onValueChange = { next ->
                val clean = cleanCode(next.text)
                field = if (clean == next.text) next else TextFieldValue(clean, TextRange(clean.length))
                if (clean != code) onCode(clean)
            },
            modifier = Modifier.weight(1f).onFocusChanged { onFocus(it.isFocused) }.testTag("code-field").semantics { contentDescription = label },
            readOnly = !enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                color = if (look.barIsClear) Color.White else colors.text,
                shadow = if (look.barIsClear) PhotoTextShadow else null,
                textDirection = TextDirection.Ltr,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(colors.accent),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                autoCorrectEnabled = false,
                capitalization = KeyboardCapitalization.None,
            ),
            // The keyboard stays up after a wrong code, ready for the next try.
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(44.dp)
                .testTag("code-done")
                .clip(CircleShape)
                .background(colors.accent)
                .clickable(enabled = enabled, role = Role.Button, onClick = onDone)
                .semantics { contentDescription = done },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_check), null, tint = colors.background, modifier = Modifier.size(24.dp))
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
    val gap = LocalLockLook.current.theme.keyGap
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            listOf("123", "456", "789").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { digit ->
                        Key(keySize, enabled, onClick = { onDigit(digit.toString()) }, tag = "key-$digit") {
                            KeyLabel(digit.toString(), enabled)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                if (onBiometric != null) {
                    val label = stringResource(R.string.lock_biometric)
                    Key(keySize, true, onClick = onBiometric, filled = false, description = label, tag = "key-biometric") {
                        val tint = if (LocalLockLook.current.overPhoto) Color.White else HirzTheme.colors.accentText
                        Icon(painterResource(R.drawable.ic_fingerprint), null, tint = tint, modifier = Modifier.size(32.dp))
                    }
                } else {
                    Spacer(Modifier.size(keyWidth(keySize), keySize))
                }
                Key(keySize, enabled, onClick = { onDigit("0") }, tag = "key-0") { KeyLabel("0", enabled) }
                val delete = stringResource(R.string.delete_digit)
                Key(keySize, enabled, onClick = onDelete, filled = false, description = delete, tag = "key-delete") {
                    val tint = if (LocalLockLook.current.overPhoto) Color.White else HirzTheme.colors.textSecondary
                    Icon(painterResource(R.drawable.ic_backspace), null, tint = tint, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

/** Square keys are a little wider than they are tall. */
@Composable
private fun keyWidth(size: Dp): Dp =
    if (LocalLockLook.current.theme.keys == KeyStyle.SQUARE) size + 14.dp else size

@Composable
private fun KeyLabel(text: String, enabled: Boolean) {
    val clear = LocalLockLook.current.keysAreClear
    val style = MaterialTheme.typography.headlineMedium
    Text(
        text,
        style = if (clear) style.overPhoto() else style,
        color = when {
            clear -> Color.White.copy(alpha = if (enabled) 1f else 0.6f)
            enabled -> HirzTheme.colors.text
            else -> HirzTheme.colors.textSecondary
        },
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
    val look = LocalLockLook.current
    val style = look.theme.keys
    val shape = if (style == KeyStyle.SQUARE) RoundedCornerShape(16.dp) else CircleShape
    val face = when {
        !filled || style == KeyStyle.FLAT -> Modifier
        style == KeyStyle.RING -> Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.7f * look.keyAlpha), shape)
        style == KeyStyle.SQUARE -> Modifier.background(colors.surface.copy(alpha = look.keyAlpha))
            .border(1.dp, colors.divider.copy(alpha = look.keyAlpha), shape)
        else -> Modifier.background(colors.surfaceHigh.copy(alpha = look.keyAlpha))
            .then(if (colors.isDark) Modifier else Modifier.border(1.dp, colors.divider.copy(alpha = look.keyAlpha), shape))
    }
    Box(
        Modifier
            .size(keyWidth(size), size)
            .testTag(tag)
            .clip(shape)
            .then(face)
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}
