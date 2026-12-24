package com.deeper.hirz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChevron
import com.deeper.hirz.ui.components.HirzEmptyState
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.theme.HirzTextFaint
import com.deeper.hirz.ui.theme.HirzTextMuted
import com.deeper.hirz.ui.theme.HirzWhiteLow

@Composable
fun AppsScreen(modifier: Modifier = Modifier) {
    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.apps_title),
                subtitle = stringResource(R.string.apps_subtitle),
            )

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .padding(horizontal = 26.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(HirzWhiteLow)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(HirzTextMuted),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.apps_search),
                    style = MaterialTheme.typography.bodyLarge,
                    color = HirzTextFaint,
                )
            }

            HirzSectionLabel(stringResource(R.string.apps_group_protected))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.apps_placeholder_title),
                    subtitle = stringResource(R.string.apps_placeholder_sub),
                    leading = { HirzTile(letter = "\u062D") },
                    trailing = { HirzSwitch(checked = false, onCheckedChange = {}) },
                    divider = false,
                )
            }

            HirzSectionLabel(stringResource(R.string.apps_group_open))
            HirzEmptyState(
                title = stringResource(R.string.apps_empty_title),
                body = stringResource(R.string.apps_empty_body),
            )
            Spacer(Modifier.height(120.dp))
        }
    }
}
