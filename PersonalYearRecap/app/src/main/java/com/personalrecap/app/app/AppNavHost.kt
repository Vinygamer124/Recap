package com.personalrecap.app.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personalrecap.app.R
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.feature.home.HomeScreen
import com.personalrecap.app.feature.onboarding.OnboardingScreen
import com.personalrecap.app.feature.recap.RecapHubScreen
import com.personalrecap.app.feature.recap.RecapScreen
import com.personalrecap.app.feature.settings.SettingsScreen
import com.personalrecap.app.feature.statistics.StatisticsScreen
import com.personalrecap.app.feature.widgets.WidgetsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val STATISTICS = "statistics"
    const val RECAPS = "recaps"
    const val WIDGETS = "widgets"
    const val SETTINGS = "settings"
    const val STORY = "story/{period}"
    fun story(period: Period) = "story/${period.name}"
}

private data class TopLevel(val route: String, val label: Int, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.HOME, R.string.nav_home, Icons.Default.Home),
    TopLevel(Routes.STATISTICS, R.string.nav_statistics, Icons.AutoMirrored.Filled.List),
    TopLevel(Routes.RECAPS, R.string.nav_recap, Icons.Default.PlayArrow),
    TopLevel(Routes.WIDGETS, R.string.nav_widgets, Icons.Default.Add),
    TopLevel(Routes.SETTINGS, R.string.settings_title, Icons.Default.Settings),
)

@Composable
fun AppNavHost(startOnboarding: Boolean, externalRoute: String?, onRouteHandled: () -> Unit) {
    val nav = rememberNavController()
    val start = remember { if (startOnboarding) Routes.ONBOARDING else Routes.HOME } // decided once
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val showBar = topLevel.any { it.route == route }

    // Taps on home-screen widgets arrive here as a validated route.
    LaunchedEffect(externalRoute, route) {
        val target = externalRoute ?: return@LaunchedEffect
        if (route == null) return@LaunchedEffect // graph not ready yet
        if (route != Routes.ONBOARDING && DeepLinks.isAllowed(target)) {
            nav.navigate(target) { launchSingleTop = true }
        }
        onRouteHandled()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0), // screens handle their own insets
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    topLevel.forEach { item ->
                        NavigationBarItem(
                            selected = route == item.route,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(if (showBar) inner else PaddingValues(0.dp)),
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onFinished = {
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.HOME) { HomeScreen(onOpenStory = { nav.navigate(Routes.story(it)) }) }
            composable(Routes.STATISTICS) { StatisticsScreen() }
            composable(Routes.RECAPS) { RecapHubScreen(onOpenStory = { nav.navigate(Routes.story(it)) }) }
            composable(Routes.WIDGETS) { WidgetsScreen() }
            composable(Routes.SETTINGS) { SettingsScreen() }
            composable(
                Routes.STORY,
                arguments = listOf(navArgument("period") { type = NavType.StringType; defaultValue = Period.WEEK.name }),
            ) { RecapScreen(onClose = { nav.popBackStack() }) }
        }
    }
}
