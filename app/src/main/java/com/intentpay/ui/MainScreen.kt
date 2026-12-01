package com.intentpay.ui

import com.intentpay.ui.rules.MerchantRulesScreen
import com.intentpay.ui.rules.MerchantRulesViewModel
import com.intentpay.ui.rules.MerchantRulesViewModelFactory
import com.intentpay.ui.insights.InsightsScreen
import com.intentpay.ui.insights.InsightsViewModel
import com.intentpay.ui.insights.InsightsViewModelFactory
import com.intentpay.ui.categories.CategoriesScreen
import com.intentpay.ui.categories.CategoriesViewModel
import com.intentpay.ui.categories.CategoriesViewModelFactory
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.intentpay.ui.analytics.AnalyticsScreen
import com.intentpay.ui.analytics.AnalyticsViewModel
import com.intentpay.ui.analytics.AnalyticsViewModelFactory
import com.intentpay.ui.dashboard.DashboardScreen
import com.intentpay.ui.dashboard.DashboardViewModel
import com.intentpay.ui.dashboard.DashboardViewModelFactory
import com.intentpay.ui.history.HistoryScreen
import com.intentpay.ui.history.HistoryViewModel
import com.intentpay.ui.history.HistoryViewModelFactory
import com.intentpay.ui.manualpayment.ManualPaymentScreen
import com.intentpay.ui.manualpayment.ManualPaymentViewModel
import com.intentpay.ui.manualpayment.ManualPaymentViewModelFactory
import com.intentpay.ui.pending.PendingReviewScreen
import com.intentpay.ui.pending.PendingReviewViewModel
import com.intentpay.ui.pending.PendingReviewViewModelFactory
import com.intentpay.ui.qrscanner.QrScannerScreen
import com.intentpay.ui.settings.SettingsScreen
import com.intentpay.ui.settings.SettingsViewModelFactory

private data class Tab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

// Four sections and the add button, icon only. Each icon carries its label as the
// accessibility name. Insights opens from Analytics and keeps that tab highlighted.
private val leftTabs = listOf(
    Tab("dashboard", "Overview", Icons.Rounded.Home, Icons.Outlined.Home),
    Tab("analytics", "Analytics", Icons.Rounded.PieChart, Icons.Outlined.PieChart)
)
private val rightTabs = listOf(
    Tab("history", "History", Icons.Rounded.History, Icons.Outlined.History),
    Tab("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)
private val barRoutes = listOf("dashboard", "analytics", "history", "settings", "insights")

@Composable
private fun NavItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant
        )
    }
}

@Composable
fun MainScreen(
    dashboardFactory: DashboardViewModelFactory,
    manualPayFactory: ManualPaymentViewModelFactory,
    settingsFactory: SettingsViewModelFactory,
    pendingReviewFactory: PendingReviewViewModelFactory,
    analyticsFactory: AnalyticsViewModelFactory,
    historyFactory: HistoryViewModelFactory,
    categoriesFactory: CategoriesViewModelFactory,
    merchantRulesFactory: MerchantRulesViewModelFactory,
    insightsFactory: InsightsViewModelFactory
) {
    val navController = rememberNavController()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination

            if (currentDestination?.route in barRoutes) {
                val route = currentDestination?.route
                val go: (String) -> Unit = { target ->
                    navController.navigate(target) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        leftTabs.forEach { tab ->
                            val selected = route == tab.route || (tab.route == "analytics" && route == "insights")
                            NavItem(tab, selected, Modifier.weight(1f)) { go(tab.route) }
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(role = Role.Button) { navController.navigate("manual_payment") { launchSingleTop = true } }
                                .semantics { contentDescription = "Add payment" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        rightTabs.forEach { tab ->
                            NavItem(tab, route == tab.route, Modifier.weight(1f)) { go(tab.route) }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(innerPadding),
            // One short fade for every move. Tabs are peers, so they should not slide.
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(120)) }
        ) {
            composable("dashboard") {
                val viewModel: DashboardViewModel = viewModel(factory = dashboardFactory)
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToManualPayment = { navController.navigate("manual_payment") },
                    onNavigateToSettings = { navController.navigate("settings") },
                    onNavigateToPendingReview = { navController.navigate("pending_review") },
                    onNavigateToHistory = { navController.navigate("history") }
                )
            }

            composable("manual_payment") { backStackEntry ->
                val viewModel: ManualPaymentViewModel = viewModel(factory = manualPayFactory)
                val qrResult by backStackEntry.savedStateHandle.getStateFlow<String?>("qr_result", null).collectAsState()

                ManualPaymentScreen(
                    viewModel = viewModel,
                    qrResult = qrResult,
                    onClearQrResult = { backStackEntry.savedStateHandle.remove<String>("qr_result") },
                    onNavigateToScanner = { navController.navigate("qr_scanner") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("qr_scanner") {
                QrScannerScreen(
                    onScanSuccess = { result ->
                        navController.previousBackStackEntry?.savedStateHandle?.set("qr_result", result)
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("settings") {
                val viewModel: com.intentpay.ui.settings.SettingsViewModel = viewModel(factory = settingsFactory)
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenCategories = { navController.navigate("categories") },
                    onOpenMerchantRules = { navController.navigate("merchant_rules") }
                )
            }

            composable("merchant_rules") {
                val viewModel: MerchantRulesViewModel = viewModel(factory = merchantRulesFactory)
                MerchantRulesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("categories") {
                val viewModel: CategoriesViewModel = viewModel(factory = categoriesFactory)
                CategoriesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("pending_review") {
                val viewModel: PendingReviewViewModel = viewModel(factory = pendingReviewFactory)
                PendingReviewScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("analytics") {
                val viewModel: AnalyticsViewModel = viewModel(factory = analyticsFactory)
                AnalyticsScreen(viewModel = viewModel, onOpenInsights = { navController.navigate("insights") })
            }

            composable("history") {
                val viewModel: HistoryViewModel = viewModel(factory = historyFactory)
                HistoryScreen(viewModel = viewModel)
            }

            composable("insights") {
                val viewModel: InsightsViewModel = viewModel(factory = insightsFactory)
                InsightsScreen(viewModel = viewModel)
            }
        }
    }
}
