package com.deeper.hirz.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.deeper.hirz.R
import com.deeper.hirz.data.HirzStore
import com.deeper.hirz.system.SystemAccess
import com.deeper.hirz.ui.screens.ActivityScreen
import com.deeper.hirz.ui.screens.AddAppsScreen
import com.deeper.hirz.ui.screens.AutoLockScreen
import com.deeper.hirz.ui.screens.AutomationScreen
import com.deeper.hirz.ui.screens.GateScreen
import com.deeper.hirz.ui.screens.HiddenAccessScreen
import com.deeper.hirz.ui.screens.HomeScreen
import com.deeper.hirz.ui.screens.LockCodeScreen
import com.deeper.hirz.ui.screens.NotificationPrivacyScreen
import com.deeper.hirz.ui.screens.OnboardingScreen
import com.deeper.hirz.ui.screens.PermissionsScreen
import com.deeper.hirz.ui.screens.ProtectedAppsScreen
import com.deeper.hirz.ui.screens.RulesScreen
import com.deeper.hirz.ui.screens.SettingsScreen
import com.deeper.hirz.ui.screens.TimeWindowsScreen
import com.deeper.hirz.ui.theme.HirzTheme

private data class HirzTab(val route: String, val labelRes: Int, val icon: ImageVector)

private val tabs = listOf(
    HirzTab("home", R.string.nav_home, Icons.Filled.Home),
    HirzTab("apps", R.string.nav_apps, Icons.Filled.Lock),
    HirzTab("automation", R.string.nav_automation, Icons.Filled.Place),
    HirzTab("settings", R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun HirzNavHost() {
    val context = LocalContext.current
    val store = remember { HirzStore.get(context) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val startRoute = remember { if (store.hasPin()) "home" else "onboarding" }
    val showBar = currentRoute in tabs.map { it.route }
    val colors = HirzTheme.colors

    // Nothing below is composed until the code is entered. The nav controller is
    // created above, so the person returns to the screen they left.
    if (store.hasPin() && !AppGate.unlocked) {
        GateScreen(onUnlocked = AppGate::unlock)
        return
    }

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBar) {
                Box(Modifier.fillMaxWidth().height(88.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, colors.background.copy(alpha = 0.96f), colors.background),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            Column(
                                modifier = Modifier
                                    .clickable {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.accent else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onDone = {
                        // The code was just chosen; do not ask for it again.
                        AppGate.unlock()
                        navController.navigate("permissions") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    },
                )
            }
            composable("home") {
                HomeScreen(
                    protectionOn = SystemAccess.isAccessibilityEnabled(context),
                    onOpenActivity = { navController.navigate("activity") },
                    onOpenApps = { navController.navigate("apps") },
                    onAddApps = { navController.navigate("add-apps") },
                )
            }
            composable("apps") {
                ProtectedAppsScreen(onAddApps = { navController.navigate("add-apps") })
            }
            composable("add-apps") {
                AddAppsScreen(onDone = { navController.popBackStack() })
            }
            composable("automation") {
                AutomationScreen(
                    onOpenWifiLocation = { navController.navigate("rules") },
                    onOpenSchedule = { navController.navigate("time") },
                )
            }
            composable("activity") { ActivityScreen() }
            composable("rules") { RulesScreen() }
            composable("time") { TimeWindowsScreen() }
            composable("permissions") {
                PermissionsScreen(onContinue = { navController.navigate("home") })
            }
            composable("notification-privacy") { NotificationPrivacyScreen() }
            composable("hidden-access") { HiddenAccessScreen() }
            composable("autolock") { AutoLockScreen() }
            composable("lockcode") {
                LockCodeScreen(onDone = { navController.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(
                    onOpenPermissions = { navController.navigate("permissions") },
                    onOpenNotificationPrivacy = { navController.navigate("notification-privacy") },
                    onOpenHiddenAccess = { navController.navigate("hidden-access") },
                    onOpenAutomation = { navController.navigate("rules") },
                    onOpenSchedule = { navController.navigate("time") },
                    onOpenLockCode = { navController.navigate("lockcode") },
                    onOpenAutoLock = { navController.navigate("autolock") },
                )
            }
        }
    }
}
