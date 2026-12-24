package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.HirzNotifier
import com.deeper.hirz.system.IconHider
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzChip
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.components.HirzSectionLabel
import com.deeper.hirz.ui.components.HirzSwitch
import com.deeper.hirz.ui.components.HirzTile
import com.deeper.hirz.ui.theme.HirzTheme

@Composable
fun HiddenAccessScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val colors = HirzTheme.colors

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(16.dp))
            HirzScreenHeader(
                title = stringResource(R.string.hidden_access_title),
                subtitle = stringResource(R.string.hidden_access_subtitle),
            )

            HirzSectionLabel(stringResource(R.string.hidden_access_status))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.settings_hide_icon),
                    subtitle = stringResource(R.string.hidden_access_toggle_sub),
                    leading = { HirzTile(letter = "\u0639", tinted = state.hideIcon) },
                    divider = false,
                    trailing = {
                        HirzSwitch(
                            checked = state.hideIcon,
                            onCheckedChange = {
                                store.setHideIcon(it)
                                IconHider.setVisible(context, !it)
                                if (it) {
                                    HirzNotifier.showStatus(context, state.lockedApps.size)
                                } else {
                                    HirzNotifier.hideStatus(context)
                                }
                            },
                        )
                    },
                )
            }

            HirzSectionLabel(stringResource(R.string.hidden_access_ways))
            HirzCard {
                HirzRow(
                    title = stringResource(R.string.hidden_access_dial),
                    subtitle = "*#*#4479#*#*",
                    leading = { HirzTile(letter = "#") },
                    divider = false,
                )
                HirzRow(
                    title = stringResource(R.string.hidden_access_notification),
                    subtitle = stringResource(R.string.hidden_access_notification_sub),
                    leading = { HirzTile(letter = "\u0628") },
                )
            }

            Spacer(Modifier.height(18.dp))
            HirzFooterNote(
                text = stringResource(R.string.hidden_access_warning),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(10.dp))
            HirzChip(
                text = stringResource(R.string.hidden_access_chip),
                positive = true,
            )
            Spacer(Modifier.height(120.dp))
        }
    }
}
