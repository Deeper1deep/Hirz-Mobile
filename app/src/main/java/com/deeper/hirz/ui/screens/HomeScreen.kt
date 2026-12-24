package com.deeper.hirz.ui.screens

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzPrimaryButton
import com.deeper.hirz.ui.components.HirzSectionHeader
import com.deeper.hirz.ui.components.HirzSettingRow
import com.deeper.hirz.ui.components.HirzStatusPill

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        HirzStatusPill(text = stringResource(R.string.home_status_off), ok = false)

        HirzSectionHeader(stringResource(R.string.home_summary_title))
        HirzCard {
            HirzSettingRow(
                title = stringResource(R.string.home_locked_count),
                subtitle = stringResource(R.string.home_locked_count_value),
            )
        }

        HirzSectionHeader(stringResource(R.string.home_steps_title))
        HirzCard {
            HirzSettingRow(
                title = stringResource(R.string.home_perm_accessibility),
                subtitle = stringResource(R.string.perm_off),
            )
            HirzSettingRow(
                title = stringResource(R.string.home_perm_notifications),
                subtitle = stringResource(R.string.perm_off),
            )
            HirzSettingRow(
                title = stringResource(R.string.home_perm_location),
                subtitle = stringResource(R.string.perm_off),
            )
            HirzSettingRow(
                title = stringResource(R.string.home_perm_admin),
                subtitle = stringResource(R.string.perm_off),
            )
        }

        Spacer(Modifier.height(24.dp))
        HirzPrimaryButton(text = stringResource(R.string.home_enable), onClick = {})
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.home_footer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
    }
}
