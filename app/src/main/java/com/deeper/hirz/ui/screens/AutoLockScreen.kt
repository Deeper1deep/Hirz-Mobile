package com.deeper.hirz.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import com.deeper.hirz.ui.components.HirzCard
import com.deeper.hirz.ui.components.HirzFooterNote
import com.deeper.hirz.ui.components.HirzRow
import com.deeper.hirz.ui.components.HirzScreen
import com.deeper.hirz.ui.components.HirzScreenHeader
import com.deeper.hirz.ui.formatCount
import com.deeper.hirz.ui.theme.HirzPrimary
import com.deeper.hirz.ui.theme.HirzTextFaint
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

/**
 * How long an unlocked app stays open before the lock returns.
 */
@Composable
fun AutoLockScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val state by store.state.collectAsState()
    val options = listOf(15, 30, 60, 120, 300)

    HirzScreen(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(20.dp))
            HirzScreenHeader(
                title = stringResource(R.string.settings_autolock),
                subtitle = stringResource(R.string.autolock_subtitle),
            )
            Spacer(Modifier.height(22.dp))
            HirzCard {
                options.forEachIndexed { index, seconds ->
                    HirzRow(
                        title = stringResource(R.string.settings_autolock_seconds, formatCount(seconds)),
                        divider = index != 0,
                        onClick = { store.setAutoLockSeconds(seconds) },
                        trailing = {
                            if (state.autoLockSeconds == seconds) {
                                Text(
                                    text = stringResource(R.string.value_selected),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HirzPrimary,
                                )
                            } else {
                                Text(
                                    text = "",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HirzTextFaint,
                                )
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            HirzFooterNote(stringResource(R.string.autolock_footer))
            Spacer(Modifier.height(40.dp))
        }
    }
}
