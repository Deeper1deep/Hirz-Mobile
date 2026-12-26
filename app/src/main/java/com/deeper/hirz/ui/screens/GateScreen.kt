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
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.PinDots
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.theme.HirzTheme

private const val PIN_LENGTH = 4

/** Asks for the code before anything in Hirz can be seen or changed. */
@Composable
fun GateScreen(onUnlocked: () -> Unit) {
    val colors = HirzTheme.colors
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var lockedFor by remember { mutableStateOf(store.lockoutRemainingMs()) }

    HirzScreen {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(74.dp))
            Text(
                text = stringResource(R.string.gate_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.text,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    lockedFor > 0 -> stringResource(
                        R.string.lock_locked_out,
                        ((lockedFor + 999) / 1000).toString(),
                    )
                    wrong -> stringResource(R.string.lock_wrong_pin)
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.accent,
            )
            Spacer(Modifier.height(34.dp))
            PinDots(length = PIN_LENGTH, filled = entered.length)
            Spacer(Modifier.weight(1f))
            PinPad(
                onDigit = { digit ->
                    lockedFor = store.lockoutRemainingMs()
                    if (lockedFor == 0L && entered.length < PIN_LENGTH) {
                        entered += digit
                        if (entered.length == PIN_LENGTH) {
                            if (store.verifyOrSetPin(entered)) {
                                onUnlocked()
                            } else {
                                wrong = true
                                lockedFor = store.lockoutRemainingMs()
                            }
                            entered = ""
                        }
                    }
                },
                onDelete = {
                    if (entered.isNotEmpty()) entered = entered.dropLast(1)
                    wrong = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(44.dp))
        }
    }
}
