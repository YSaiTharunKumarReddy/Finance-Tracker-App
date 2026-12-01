package com.upitracker.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("transactions", "Transactions", Icons.AutoMirrored.Filled.List),
    Tab("summary", "Monthly", Icons.Filled.DateRange),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

/**
 * Switches bottom tabs: clears everything above Home, then shows the tab.
 * No saveState/restoreState on purpose: with them, a screen pushed on top of Home (e.g. Settings
 * opened from the setup card) was saved as part of Home's state and restored whenever Home was
 * tapped, so the Home tab kept showing Settings.
 */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { inclusive = false }
        launchSingleTop = true
    }
}

/** +1 when moving to a tab on the right, -1 to the left, 0 when either side is not a tab. */
private fun tabDirection(from: String?, to: String?): Int {
    val a = tabs.indexOfFirst { it.route == from }
    val b = tabs.indexOfFirst { it.route == to }
    return if (a < 0 || b < 0 || a == b) 0 else if (b > a) 1 else -1
}

@Composable
fun AppRoot() {
    val vm: FinanceViewModel = viewModel()
    // Import new bank SMS every time the app is opened or brought back; no refresh button needed.
    rememberOnResume { vm.autoSync() }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = tabs.any { it.route == currentRoute }
    val haptic = rememberHaptic()

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        // The chosen tab's icon pops up with a bouncy spring.
                        val scale by animateFloatAsState(
                            if (selected) 1.22f else 1f,
                            spring(dampingRatio = 0.35f, stiffness = 500f),
                            label = "tab-icon",
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) haptic()
                                nav.navigateToTab(tab.route)
                            },
                            icon = {
                                Icon(
                                    tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                                )
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = {
                val dir = tabDirection(initialState.destination.route, targetState.destination.route)
                if (dir == 0) {
                    // Detail screens rise from below.
                    slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 6 } + fadeIn(tween(260))
                } else {
                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { dir * it / 4 } + fadeIn(tween(240))
                }
            },
            exitTransition = {
                val dir = tabDirection(initialState.destination.route, targetState.destination.route)
                if (dir == 0) fadeOut(tween(200))
                else slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -dir * it / 4 } + fadeOut(tween(180))
            },
            popEnterTransition = { fadeIn(tween(240)) + scaleIn(tween(300), initialScale = 0.96f) },
            popExitTransition = {
                slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { it / 6 } + fadeOut(tween(220))
            },
        ) {
            composable("home") {
                HomeScreen(
                    vm = vm,
                    onOpenAccount = { nav.navigate("account/$it") },
                    onAddTransaction = { nav.navigate("transaction/0") },
                    onOpenSettings = { nav.navigateToTab("settings") },
                    onOpenTransaction = { nav.navigate("transaction/$it") },
                    onOpenTransactions = { nav.navigateToTab("transactions") },
                    onOpenMonthly = { nav.navigateToTab("summary") },
                )
            }
            composable("transactions") {
                TransactionsScreen(
                    vm = vm,
                    onOpen = { nav.navigate("transaction/$it") },
                    onAdd = { nav.navigate("transaction/0") },
                )
            }
            composable("summary") { SummaryScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
            composable(
                "transaction/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                EditTransactionScreen(
                    vm = vm,
                    id = entry.arguments?.getLong("id") ?: 0L,
                    onDone = { nav.popBackStack() },
                )
            }
            composable(
                "account/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                EditAccountScreen(
                    vm = vm,
                    id = entry.arguments?.getLong("id") ?: 0L,
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }
}
