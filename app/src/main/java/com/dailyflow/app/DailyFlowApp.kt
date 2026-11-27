package com.dailyflow.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dailyflow.app.navigation.DailyFlowNavHost
import com.dailyflow.app.navigation.TopLevelDestination
import com.dailyflow.app.navigation.navigateToTopLevel

@Composable
fun DailyFlowApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Create/edit screens are full-screen: hide the bottom bar there.
            val showBottomBar = TopLevelDestination.entries.any { dest ->
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
            }
            if (showBottomBar) NavigationBar {
                TopLevelDestination.entries.forEach { dest ->
                    val label = stringResource(dest.labelRes)
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true,
                        onClick = { navController.navigateToTopLevel(dest) },
                        icon = { Icon(dest.icon, contentDescription = null) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        DailyFlowNavHost(navController, Modifier.padding(innerPadding))
    }
}
