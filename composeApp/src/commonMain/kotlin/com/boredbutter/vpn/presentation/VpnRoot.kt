package com.boredbutter.vpn.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.boredbutter.vpn.presentation.home.HomeScreen
import com.boredbutter.vpn.presentation.regions.RegionsScreen
import com.boredbutter.vpn.presentation.settings.SettingsScreen
import com.boredbutter.vpn.presentation.splash.SplashScreen
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

private data class TopLevelDestination<T : Any>(
    val route: T,
    val routeClass: KClass<T>,
    val title: String,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(route = OverviewRoute, routeClass = OverviewRoute::class, title = "Overview"),
    TopLevelDestination(route = RegionsRoute, routeClass = RegionsRoute::class, title = "Regions"),
    TopLevelDestination(route = SettingsRoute, routeClass = SettingsRoute::class, title = "Settings"),
)

@Composable
fun VpnRoot() {
    val rootNavController = rememberNavController()

    NavHost(
        navController = rootNavController,
        startDestination = SplashRoute,
    ) {
        composable<SplashRoute> {
            SplashScreen(
                onReady = {
                    rootNavController.navigate(MainRoute) {
                        popUpTo(SplashRoute) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<MainRoute> {
            MainShell()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentTopLevel = topLevelDestinations.firstOrNull { it.matches(currentDestination) }
    val currentTitle = currentTopLevel?.title ?: "VPN"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(currentTitle)
                },
            )
        },
        bottomBar = {
            NavigationBar {
                topLevelDestinations.forEach { destination ->
                    val isSelected = destination.matches(currentDestination)
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            navController.navigate(destination.route) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(topLevelDestinations.first().route) {
                                    saveState = true
                                }
                            }
                        },
                        icon = {},
                        label = {
                            Text(destination.title)
                        },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = topLevelDestinations.first().route,
            ) {
                composable<OverviewRoute> {
                    HomeScreen()
                }
                composable<RegionsRoute> {
                    RegionsScreen()
                }
                composable<SettingsRoute> {
                    SettingsScreen()
                }
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun TopLevelDestination<*>.matches(destination: NavDestination?): Boolean =
    destination?.hierarchy?.any { navDestination ->
        navDestination.hasRoute(routeClass as KClass<Any>)
    } == true

@Serializable
private data object SplashRoute

@Serializable
private data object MainRoute

@Serializable
private data object OverviewRoute

@Serializable
private data object RegionsRoute

@Serializable
private data object SettingsRoute
