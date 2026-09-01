package com.example.scheduledsms.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.scheduledsms.ui.screens.create.CreateEditScreen
import com.example.scheduledsms.ui.screens.details.DetailsScreen
import com.example.scheduledsms.ui.screens.history.HistoryScreen
import com.example.scheduledsms.ui.screens.home.HomeScreen
import com.example.scheduledsms.ui.screens.settings.SettingsScreen

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object History : Screen("history")
    object Settings : Screen("settings")
    object CreateSchedule : Screen("create")
    object EditSchedule : Screen("edit/{scheduleId}") {
        fun buildRoute(id: Long) = "edit/$id"
    }
    object ScheduleDetails : Screen("details/{scheduleId}") {
        fun buildRoute(id: Long) = "details/$id"
    }
}

data class BottomNavItem(val screen: Screen, val label: String, val icon: ImageVector)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, "Scheduled", Icons.Filled.Schedule),
    BottomNavItem(Screen.History, "History", Icons.Filled.History),
    BottomNavItem(Screen.Settings, "Settings", Icons.Filled.Settings)
)

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showBottomBar = bottomNavItems.any { item ->
        currentDestination?.hierarchy?.any { it.route == item.screen.route } == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            selected = currentDestination?.hierarchy?.any {
                                it.route == item.screen.route
                            } == true,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { _ ->
        AppNavHost(navController = navController)
    }
}

@Composable
fun AppNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Screen.Home.route) {
        composable(Screen.Home.route) {
            HomeScreen(
                onCreateNew = { navController.navigate(Screen.CreateSchedule.route) },
                onItemClick = { id -> navController.navigate(Screen.ScheduleDetails.buildRoute(id)) },
                onEditClick = { id -> navController.navigate(Screen.EditSchedule.buildRoute(id)) }
            )
        }
        composable(Screen.History.route) {
            HistoryScreen()
        }
        composable(Screen.Settings.route) {
            SettingsScreen()
        }
        composable(Screen.CreateSchedule.route) {
            CreateEditScreen(
                scheduleId = null,
                onSaved = { _ ->
                    navController.popBackStack(Screen.Home.route, inclusive = false)
                },
                onNavigateUp = { navController.navigateUp() }
            )
        }
        composable(Screen.EditSchedule.route) { backStackEntry ->
            val scheduleId = backStackEntry.arguments?.getString("scheduleId")?.toLongOrNull()
            CreateEditScreen(
                scheduleId = scheduleId,
                onSaved = { _ ->
                    navController.popBackStack()
                },
                onNavigateUp = { navController.navigateUp() }
            )
        }
        composable(Screen.ScheduleDetails.route) { backStackEntry ->
            val scheduleId = backStackEntry.arguments?.getString("scheduleId")?.toLongOrNull() ?: return@composable
            DetailsScreen(
                scheduleId = scheduleId,
                onEditClick = {
                    navController.navigate(Screen.EditSchedule.buildRoute(scheduleId))
                },
                onNavigateUp = { navController.navigateUp() }
            )
        }
    }
}
