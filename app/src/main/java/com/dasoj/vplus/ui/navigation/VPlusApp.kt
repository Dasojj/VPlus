package com.dasoj.vplus.ui.navigation

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dasoj.vplus.ui.VPlusViewModel
import com.dasoj.vplus.ui.screens.*

enum class AppDestination(val route: String, val label: String) {
    DASHBOARD("dashboard", "Главная"), MONEY("money", "Деньги"), PURCHASE("purchase", "Покупка"),
    PLANS("plans", "Планы"), REPORTS("reports", "Отчёты"), SETTINGS("settings", "Настройки")
}

@Composable
fun VPlusApp(viewModel: VPlusViewModel, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val current = navController.currentBackStackEntryAsState().value?.destination?.route
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val navigateTopLevel: (AppDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(AppDestination.DASHBOARD.route)
            launchSingleTop = true
            restoreState = false
        }
    }
    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                AppDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = current == destination.route,
                        onClick = { navigateTopLevel(destination) },
                        icon = { Text(destination.label.take(1)) },
                        label = { Text(destination.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, AppDestination.DASHBOARD.route, modifier = Modifier.then(modifier).padding(padding)) {
            composable(AppDestination.DASHBOARD.route) { DashboardScreen(viewModel, navigateTopLevel) }
            composable(AppDestination.MONEY.route) { MoneyScreen(viewModel) }
            composable(AppDestination.PURCHASE.route) { PurchaseScreen(viewModel) }
            composable(AppDestination.PLANS.route) { PlansScreen(viewModel) }
            composable(AppDestination.REPORTS.route) { ReportsScreen(viewModel) }
            composable(AppDestination.SETTINGS.route) { SettingsScreen(viewModel) }
        }
    }
    if (!settings.onboardingCompleted) {
        OnboardingDialog { viewModel.setOnboardingCompleted(true) }
    }
}
