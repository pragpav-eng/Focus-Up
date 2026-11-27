package com.dailyflow.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.dailyflow.R

/** The five bottom-navigation destinations. */
enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.nav_home, Icons.Outlined.Home),
    Routines("routines", R.string.nav_routines, Icons.Outlined.EventRepeat),
    AppLimits("app_limits", R.string.nav_app_limits, Icons.Outlined.HourglassEmpty),
    Reports("reports", R.string.nav_reports, Icons.Outlined.BarChart),
    Settings("settings", R.string.nav_settings, Icons.Outlined.Settings),
}

/** Switches bottom-nav tabs with the standard save/restore-state behaviour. */
fun NavController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
