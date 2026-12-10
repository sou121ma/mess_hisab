package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.ExpensePeriodsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MealBillDetailScreen
import com.example.ui.screens.MealBillPeriodsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PeriodExpenseDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppBackground
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ProfileState

object Routes {
    const val HOME = "home"
    const val EXPENSES = "expenses"
    const val EXPENSE_DETAIL = "expense_detail/{periodId}"
    const val MEALS = "meals"
    const val MEAL_BILL_DETAIL = "meal_bill_detail/{periodId}"
    const val SETTINGS = "settings"

    fun expenseDetail(periodId: Long) = "expense_detail/$periodId"
    fun mealBillDetail(periodId: Long) = "meal_bill_detail/$periodId"
}

private data class BottomNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomDestinations = listOf(
    BottomNavDestination(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavDestination(Routes.EXPENSES, "খরচ / বাজার", Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_expenses"),
    BottomNavDestination(Routes.MEALS, "মিল হিসাব", Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_meals"),
    BottomNavDestination(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun MesserHisabApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.attemptSilentGoogleSignIn(context)
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    when (val state = profileState) {
        ProfileState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppBackground),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = NavyPrimary)
            }
        }

        ProfileState.NeedsSetup -> {
            OnboardingScreen(
                onSaveProfile = { name, mobile ->
                    viewModel.saveProfile(name, mobile)
                }
            )
        }

        is ProfileState.Ready -> {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

            fun activeTabRoute(route: String): String = when {
                route.startsWith("expense_detail") -> Routes.EXPENSES
                route.startsWith("meal_bill_detail") -> Routes.MEALS
                else -> route
            }

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val selectedTab = activeTabRoute(currentRoute)

                val navHostContent: @Composable (Modifier) -> Unit = { contentMod ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = contentMod
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                uiState = dashboardState,
                                viewModel = viewModel,
                                onOpenPeriodExpenses = { periodId ->
                                    navController.navigate(Routes.expenseDetail(periodId))
                                },
                                onOpenPeriodBill = { periodId ->
                                    navController.navigate(Routes.mealBillDetail(periodId))
                                }
                            )
                        }
                        composable(Routes.EXPENSES) {
                            ExpensePeriodsScreen(
                                uiState = dashboardState,
                                viewModel = viewModel,
                                onSelectPeriod = { periodId ->
                                    viewModel.selectPeriod(periodId)
                                    navController.navigate(Routes.expenseDetail(periodId))
                                },
                                onOpenPeriodBill = { periodId ->
                                    viewModel.selectPeriod(periodId)
                                    navController.navigate(Routes.mealBillDetail(periodId))
                                }
                            )
                        }
                        composable(
                            route = Routes.EXPENSE_DETAIL,
                            arguments = listOf(navArgument("periodId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val periodId = backStackEntry.arguments?.getLong("periodId") ?: return@composable
                            PeriodExpenseDetailScreen(
                                periodId = periodId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenBillSummary = { id ->
                                    navController.navigate(Routes.mealBillDetail(id))
                                }
                            )
                        }
                        composable(Routes.MEALS) {
                            MealBillPeriodsScreen(
                                uiState = dashboardState,
                                onSelectPeriod = { periodId ->
                                    viewModel.selectPeriod(periodId)
                                    navController.navigate(Routes.mealBillDetail(periodId))
                                },
                                onGoCreatePeriod = { navigateTab(Routes.EXPENSES) }
                            )
                        }
                        composable(
                            route = Routes.MEAL_BILL_DETAIL,
                            arguments = listOf(navArgument("periodId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val periodId = backStackEntry.arguments?.getLong("periodId") ?: return@composable
                            MealBillDetailScreen(
                                periodId = periodId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                profile = state.profile,
                                viewModel = viewModel
                            )
                        }
                    }
                }

                if (useNavigationRail) {
                    Row(modifier = Modifier.fillMaxSize().background(AppBackground)) {
                        NavigationRail(
                            containerColor = PureWhite,
                            contentColor = NavyPrimary
                        ) {
                            bottomDestinations.forEach { dest ->
                                val selected = selectedTab == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(dest.route) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NavyPrimary,
                                        selectedTextColor = NavyPrimary,
                                        indicatorColor = SoftBlueSurface,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                        navHostContent(Modifier.weight(1f).fillMaxSize())
                    }
                } else {
                    Scaffold(
                        containerColor = AppBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            NavigationBar(
                                containerColor = PureWhite,
                                tonalElevation = 4.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                bottomDestinations.forEach { dest ->
                                    val selected = selectedTab == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTab(dest.route) },
                                        modifier = Modifier.testTag(dest.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NavyPrimary,
                                            selectedTextColor = NavyPrimary,
                                            indicatorColor = SoftBlueSurface,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        navHostContent(Modifier.fillMaxSize().padding(innerPadding))
                    }
                }
            }
        }
    }
}
