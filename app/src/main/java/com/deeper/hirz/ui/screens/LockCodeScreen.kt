package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.PinDots
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextFaint

private const val PIN_LENGTH = 4

/**
 * Change the code: prove the old one, then set the new one twice.
 */
@Composable
fun LockCodeScreen(modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    var step by remember { mutableStateOf(0) }
    var first by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun advance(digits: String) {
        when (step) {
            0 -> {
                if (store.verifyOrSetPin(digits)) {
                    step = 1
                    entered = ""
                    error = null
                } else {
                    entered = ""
                    error = context.getString(R.string.lock_wrong_pin)
                }
            }
            1 -> {
                first = digits
                entered = ""
                step = 2
                error = null
            }
            else -> {
                if (digits == first) {
                    store.setPin(digits)
                    entered = ""
                    onDone()
                } else {
                    entered = ""
                    step = 1
                    error = context.getString(R.string.pin_mismatch)
                }
            }
        }
    }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(60.dp))
            Text(
                text = when (step) {
                    0 -> stringResource(R.string.lockcode_current)
                    1 -> stringResource(R.string.pin_setup_title)
                    else -> stringResource(R.string.pin_confirm_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = HirzText,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = error ?: stringResource(R.string.lockcode_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = if (error != null) HirzPrimary else HirzTextFaint,
            )
            Spacer(Modifier.height(34.dp))
            PinDots(length = PIN_LENGTH, filled = entered.length)
            Spacer(Modifier.weight(1f))
            PinPad(
                onDigit = { digit ->
                    if (entered.length < PIN_LENGTH) {
                        entered += digit
                        if (entered.length == PIN_LENGTH) advance(entered)
                    }
                },
                onDelete = {
                    if (entered.isNotEmpty()) entered = entered.dropLast(1)
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(30.dp))
            HirzFooterNote(stringResource(R.string.lockcode_footer))
            Spacer(Modifier.height(34.dp))
        }
    }
}
