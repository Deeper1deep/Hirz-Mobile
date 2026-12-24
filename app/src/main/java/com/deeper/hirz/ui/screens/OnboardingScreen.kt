package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.PinDots
import com.deeper.hirz.ui.components.PinPad
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzText
import com.deeper.hirz.ui.theme.HirzTextDim
import com.deeper.hirz.ui.theme.HirzTextFaint

private const val PIN_LENGTH = 4

/**
 * First run: what Hirz does, then the code that opens it. The code is stored
 * hashed, on the device only.
 */
@Composable
fun OnboardingScreen(modifier: Modifier = Modifier, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    var step by remember { mutableStateOf(0) }
    var first by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(74.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = HirzTextDim,
            )
            Spacer(Modifier.height(20.dp))

            when (step) {
                0 -> {
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = HirzText,
                    )
                    Spacer(Modifier.height(38.dp))
                    Point(stringResource(R.string.onboarding_point_one))
                    Spacer(Modifier.height(24.dp))
                    Point(stringResource(R.string.onboarding_point_two))
                    Spacer(Modifier.height(24.dp))
                    Point(stringResource(R.string.onboarding_point_three))
                    Spacer(Modifier.weight(1f))
                    HirzPrimaryButton(
                        text = stringResource(R.string.onboarding_start),
                        onClick = { step = 1 },
                    )
                    Spacer(Modifier.height(18.dp))
                    HirzFooterNote(stringResource(R.string.onboarding_footer))
                    Spacer(Modifier.height(44.dp))
                }

                else -> {
                    Text(
                        text = if (step == 1) {
                            stringResource(R.string.pin_setup_title)
                        } else {
                            stringResource(R.string.pin_confirm_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = HirzText,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (mismatch) {
                            stringResource(R.string.pin_mismatch)
                        } else if (step == 1) {
                            stringResource(R.string.pin_setup_body)
                        } else {
                            stringResource(R.string.pin_confirm_body)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (mismatch) HirzPrimary else HirzTextFaint,
                    )
                    Spacer(Modifier.height(34.dp))
                    PinDots(length = PIN_LENGTH, filled = entered.length)
                    Spacer(Modifier.weight(1f))
                    PinPad(
                        onDigit = { digit ->
                            if (entered.length < PIN_LENGTH) {
                                entered += digit
                                if (entered.length == PIN_LENGTH) {
                                    if (step == 1) {
                                        first = entered
                                        entered = ""
                                        mismatch = false
                                        step = 2
                                    } else if (entered == first) {
                                        store.setPin(entered)
                                        entered = ""
                                        onDone()
                                    } else {
                                        entered = ""
                                        mismatch = true
                                    }
                                }
                            }
                        },
                        onDelete = {
                            if (entered.isNotEmpty()) entered = entered.dropLast(1)
                            mismatch = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(44.dp))
                }
            }
        }
    }
}

@Composable
private fun Point(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(HirzPrimary),
        )
        Spacer(Modifier.width(14.dp))
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = HirzTextDim)
    }
}
