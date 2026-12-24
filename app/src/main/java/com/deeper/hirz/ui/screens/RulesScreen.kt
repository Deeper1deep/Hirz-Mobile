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
import com.deeper.hirz.ui.components.HirzSettingRow

@Composable
fun RulesScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.rules_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.rules_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        HirzCard {
            HirzSettingRow(
                title = stringResource(R.string.rules_wifi),
                subtitle = stringResource(R.string.rules_wifi_sub),
                checked = false,
                onCheckedChange = {},
            )
        }
        Spacer(Modifier.height(12.dp))
        HirzCard {
            HirzSettingRow(
                title = stringResource(R.string.rules_place),
                subtitle = stringResource(R.string.rules_place_sub),
                checked = false,
                onCheckedChange = {},
            )
        }
        Spacer(Modifier.height(12.dp))
        HirzCard {
            HirzSettingRow(
                title = stringResource(R.string.rules_time),
                subtitle = stringResource(R.string.rules_time_sub),
                checked = false,
                onCheckedChange = {},
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}
