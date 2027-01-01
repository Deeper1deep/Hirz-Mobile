package com.deeper.hirz.ui.nav

import com.deeper.hirz.ui.screens.LooksScreen
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.deeper.hirz.R
import com.deeper.hirz.ui.AppPrefs
import com.deeper.hirz.ui.Session
import com.deeper.hirz.ui.auth.VerifyPin
import com.deeper.hirz.lock.Decoy
import com.deeper.hirz.lock.DecoyCorner
import com.deeper.hirz.lock.Guest
import com.deeper.hirz.lock.SecretCorner
import com.deeper.hirz.lock.ownerUnlocked
import com.deeper.hirz.ui.screens.DamagedScreen
import com.deeper.hirz.ui.screens.DuressScreen
import com.deeper.hirz.ui.screens.GuestScreen
import com.deeper.hirz.ui.screens.PhotosScreen
import com.deeper.hirz.ui.screens.ProtectionScreen
import com.deeper.hirz.ui.components.HirzIcon
import com.deeper.hirz.ui.components.Tone
import com.deeper.hirz.ui.screens.AboutScreen
import com.deeper.hirz.ui.screens.ActivityScreen
import com.deeper.hirz.ui.screens.AddAppsScreen
import com.deeper.hirz.ui.screens.AppDetailScreen
import com.deeper.hirz.ui.screens.AppsScreen
import com.deeper.hirz.ui.screens.HiddenAccessScreen
import com.deeper.hirz.ui.screens.HomeScreen
import com.deeper.hirz.ui.screens.LockCodeScreen
import com.deeper.hirz.ui.screens.NotificationsScreen
import com.deeper.hirz.ui.screens.OnboardingScreen
import com.deeper.hirz.ui.screens.PlacesScreen
import com.deeper.hirz.ui.screens.RecoveryScreen
import com.deeper.hirz.ui.screens.ScheduleEditScreen
import com.deeper.hirz.ui.screens.SchedulesScreen
import com.deeper.hirz.ui.screens.SecurityScreen
import com.deeper.hirz.ui.screens.SettingsScreen
import com.deeper.hirz.ui.screens.UpdatesScreen
import com.deeper.hirz.ui.screens.WifiScreen
import com.deeper.hirz.ui.screens.rememberStore
import com.deeper.hirz.ui.theme.HirzTheme

private data class Tab(val route: String, val label: Int, val icon: Int)

private val tabs = listOf(
    Tab("home", R.string.nav_home, R.drawable.ic_home),
    Tab("apps", R.string.nav_apps, R.drawable.ic_apps),
    Tab("security", R.string.nav_security, R.drawable.ic_shield),
    Tab("settings", R.string.nav_settings, R.drawable.ic_settings),
)

/**
 * Decides what may be seen: first run, the code, or the app. Nothing behind the
 * code is composed until it has been entered.
 */
@Composable
fun HirzRoot() {
    val context = LocalContext.current
    val store = rememberStore()
    val navController = rememberNavController()
    val state by store.state.collectAsState()
    var onboarding by remember {
        val step = AppPrefs.onboardingStep(context)
        mutableStateOf(if (step == null) !store.hasPin() else step != AppPrefs.DONE)
    }

    Box(Modifier.fillMaxSize().background(HirzTheme.colors.background)) {
        when {
            state.pinHash != null && !Session.unlocked -> Gate()
            state.damaged -> DamagedScreen(store, Modifier.systemBarsPadding())
            onboarding -> Box(Modifier.systemBarsPadding()) { OnboardingScreen(onDone = { onboarding = false }) }
            else -> HirzNavHost(navController)
        }
    }
}

@Composable
private fun Gate() {
    val context = LocalContext.current
    val store = rememberStore()
    // As on the lock screen: the content is padded, the corner is not.
    Box(Modifier.fillMaxSize()) {
        VerifyPin(
            modifier = Modifier.systemBarsPadding(),
            store = store,
            header = { HirzIcon(R.drawable.ic_shield, Tone.ACCENT, 72.dp) },
            title = stringResource(R.string.gate_title),
            onVerified = {
                Decoy.clear()
                ownerUnlocked(context)
                Session.unlock()
            },
            // The decoy and its fingerprint switch work here as on a lock screen, or this
            // screen would be the way to turn them off.
            check = { pin -> store.checkPin(pin) { Decoy.refuse(store.current) } },
            onInput = { Decoy.input(store.current) },
            fingerprintAllowed = {
                Decoy.fingerprintAllowed() &&
                    !store.current.duressActive && !Guest.isActive(store.current)
            },
        )
        SecretCorner(store, Modifier.align(AbsoluteAlignment.TopLeft))
        DecoyCorner(store, Modifier.align(AbsoluteAlignment.TopRight))
    }
}

private fun NavHostController.open(route: String) {
    if (tabs.any { it.route == route }) {
        navigate(route) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    } else {
        navigate(route) { launchSingleTop = true }
    }
}

@Composable
fun HirzNavHost(navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val colors = HirzTheme.colors
    val open: (String) -> Unit = { navController.open(it) }
    val back: () -> Unit = { navController.popBackStack() }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            if (route in tabs.map { it.route }) {
                NavigationBar(containerColor = colors.surface) {
                    val density = LocalDensity.current
                    // Four labels share the width: very large text would break a word in two.
                    val labelDensity = Density(density.density, density.fontScale.coerceAtMost(1.15f))
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { open(tab.route) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = {
                                CompositionLocalProvider(LocalDensity provides labelDensity) {
                                    Text(
                                        stringResource(tab.label),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.accentText,
                                selectedTextColor = colors.accentText,
                                indicatorColor = colors.accent.copy(alpha = 0.16f),
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(120)) },
        ) {
            composable("home") { HomeScreen(onNavigate = open) }
            composable("apps") {
                AppsScreen(onOpenApp = { open("app/$it") }, onAddApps = { open("add-apps") })
            }
            composable("security") { SecurityScreen(onNavigate = open) }
            composable("settings") { SettingsScreen(onNavigate = open) }
            composable("app/{pkg}") {
                AppDetailScreen(it.arguments?.getString("pkg").orEmpty(), onBack = back, onNavigate = open)
            }
            composable("add-apps") { AddAppsScreen(onBack = back, onDone = back) }
            composable("wifi") { WifiScreen(onBack = back) }
            composable("places") { PlacesScreen(onBack = back) }
            composable("schedules") { SchedulesScreen(onBack = back, onNavigate = open) }
            composable("schedule/{pkg}/{index}") {
                ScheduleEditScreen(
                    packageName = it.arguments?.getString("pkg").orEmpty(),
                    index = it.arguments?.getString("index")?.toIntOrNull() ?: -1,
                    onDone = back,
                )
            }
            composable("notifications") { NotificationsScreen(onBack = back, onNavigate = open) }
            composable("hidden") { HiddenAccessScreen(onBack = back) }
            composable("activity") { ActivityScreen(onBack = back) }
            composable("lockcode") { LockCodeScreen(onDone = back) }
            composable("recovery") { RecoveryScreen(onDone = back) }
            composable("protection") { ProtectionScreen(onBack = back, onNavigate = open) }
            composable("guest") { GuestScreen(onBack = back) }
            composable("duress") { DuressScreen(onBack = back) }
            composable("looks") { LooksScreen(onBack = back) }
            composable("photos") { PhotosScreen(onBack = back) }
            composable("updates") { UpdatesScreen(onBack = back) }
            composable("about") { AboutScreen(onBack = back) }
        }
    }
}
