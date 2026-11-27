package com.dailyflow.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.dailyflow.feature.applimits.AppLimitEditScreen
import com.dailyflow.feature.applimits.AppLimitsScreen
import com.dailyflow.feature.applimits.WellbeingTab
import com.dailyflow.feature.home.HomeScreen
import com.dailyflow.feature.reports.ReportsScreen
import com.dailyflow.feature.routines.RoutineEditScreen
import com.dailyflow.feature.onboarding.OnboardingScreen
import com.dailyflow.feature.settings.SettingsScreen
import com.dailyflow.feature.tasks.TaskEditScreen
import com.dailyflow.feature.tasks.TasksScreen

@Composable
fun DailyFlowNavHost(navController: NavHostController, startDestination: String, modifier: Modifier = Modifier) {
    // Lets Home's "View all routines" open App Limits on its Routines tab.
    var tabRequest by remember { mutableStateOf<WellbeingTab?>(null) }
    NavHost(navController, startDestination = startDestination, modifier = modifier) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onFinished = {
                navController.navigate(TopLevelDestination.Home.route) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(TopLevelDestination.Home.route) {
            HomeScreen(
                onAddRoutine = { navController.navigate(Routes.routineEdit()) },
                onOpenRoutines = {
                    tabRequest = WellbeingTab.Routines
                    navController.navigateToTopLevel(TopLevelDestination.AppLimits)
                },
                onEditRoutine = { navController.navigate(Routes.routineEdit(it)) },
                onAddLimit = { navController.navigate(Routes.appLimitEdit()) },
                onOpenLimits = { navController.navigateToTopLevel(TopLevelDestination.AppLimits) },
                onOpenSettings = { navController.navigateToTopLevel(TopLevelDestination.Settings) },
                onAddTask = { navController.navigate(Routes.taskEdit()) },
                onEditTask = { navController.navigate(Routes.taskEdit(it)) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
            )
        }
        composable(TopLevelDestination.AppLimits.route) {
            AppLimitsScreen(
                onAddLimit = { navController.navigate(Routes.appLimitEdit()) },
                onEditLimit = { navController.navigate(Routes.appLimitEdit(it)) },
                onAddRoutine = { navController.navigate(Routes.routineEdit()) },
                onEditRoutine = { navController.navigate(Routes.routineEdit(it)) },
                onOpenSettings = { navController.navigateToTopLevel(TopLevelDestination.Settings) },
                tabRequest = tabRequest,
                onTabRequestHandled = { tabRequest = null },
            )
        }
        composable(TopLevelDestination.Reports.route) { ReportsScreen() }
        composable(TopLevelDestination.Settings.route) { SettingsScreen() }

        composable(
            Routes.ROUTINE_EDIT,
            arguments = listOf(navArgument(Routes.ARG_ROUTINE_ID) { type = NavType.LongType; defaultValue = Routes.NEW_ID }),
        ) { RoutineEditScreen(onBack = { navController.popBackStack() }) }

        composable(Routes.TASKS) {
            TasksScreen(
                onBack = { navController.popBackStack() },
                onAddTask = { navController.navigate(Routes.taskEdit()) },
                onEditTask = { navController.navigate(Routes.taskEdit(it)) },
            )
        }
        composable(
            Routes.TASK_EDIT,
            arguments = listOf(navArgument(Routes.ARG_TASK_ID) { type = NavType.LongType; defaultValue = Routes.NEW_ID }),
        ) { TaskEditScreen(onBack = { navController.popBackStack() }) }

        composable(
            Routes.APP_LIMIT_EDIT,
            arguments = listOf(navArgument(Routes.ARG_LIMIT_ID) { type = NavType.LongType; defaultValue = Routes.NEW_ID }),
        ) { AppLimitEditScreen(onBack = { navController.popBackStack() }) }
    }
}
