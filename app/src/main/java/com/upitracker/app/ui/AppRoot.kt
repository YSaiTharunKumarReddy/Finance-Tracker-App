package com.upitracker.app.ui

import androidx.compose.foundation.layout.padding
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

@Composable
fun AppRoot() {
    val vm: FinanceViewModel = viewModel()
    // Import new bank SMS every time the app is opened or brought back; no refresh button needed.
    rememberOnResume { vm.autoSync() }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = tabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { nav.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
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
