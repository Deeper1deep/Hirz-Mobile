package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzEmptyState
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzTile

@Composable
fun RulesScreen(modifier: Modifier = Modifier) {
    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.rules_title),
                subtitle = stringResource(R.string.rules_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.rules_section_trusted))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_wifi),
                    subtitle = stringResource(R.string.rules_wifi_sub),
                    leading = { HirzTile(letter = "\u0648") },
                    trailing = { HirzChevron() },
                    divider = false,
                )
                HirzRow(
                    title = stringResource(R.string.rules_place),
                    subtitle = stringResource(R.string.rules_place_sub),
                    leading = { HirzTile(letter = "\u0645") },
                    trailing = { HirzChevron() },
                )
            }

            HirzSectionLabel(stringResource(R.string.rules_section_time))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.rules_time),
                    subtitle = stringResource(R.string.rules_time_sub),
                    leading = { HirzTile(letter = "\u0633") },
                    trailing = { HirzChevron() },
                    divider = false,
                )
            }

            HirzEmptyState(
                title = stringResource(R.string.rules_empty_title),
                body = stringResource(R.string.rules_empty_body),
            )
            HirzFooterNote(stringResource(R.string.rules_footer))
            Spacer(Modifier.height(120.dp))
        }
    }
}
