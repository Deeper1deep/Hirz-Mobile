package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.ui.components.HirzButton
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.theme.HirzTheme

/** Shown instead of the app while the saved settings cannot be read. Everything stays locked. */
@Composable
fun DamagedScreen(store: HirzStore, modifier: Modifier = Modifier) {
    val hasCode = store.current.pinHash != null
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HirzIcon(R.drawable.ic_warning, Tone.DANGER, 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.damaged_title),
            style = MaterialTheme.typography.titleLarge,
            color = HirzTheme.colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(if (hasCode) R.string.damaged_body else R.string.damaged_no_code),
            style = MaterialTheme.typography.bodyMedium,
            color = HirzTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (hasCode) {
            Spacer(Modifier.height(20.dp))
            HirzButton(stringResource(R.string.damaged_start_again), { store.startAgain() })
        }
    }
}
