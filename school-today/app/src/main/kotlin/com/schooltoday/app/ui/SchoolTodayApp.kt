package com.schooltoday.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schooltoday.app.ui.navigation.Destination
import com.schooltoday.app.ui.screens.CalendarScreen
import com.schooltoday.app.ui.screens.ClassScreen
import com.schooltoday.app.ui.screens.HomeScreen
import com.schooltoday.app.ui.screens.ProfileScreen
import com.schooltoday.app.ui.screens.StudyScreen
import com.schooltoday.app.ui.theme.SchoolTodayTheme

@Composable
fun SchoolTodayApp() {
    SchoolTodayTheme {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = Destination.fromRoute(backStackEntry?.destination?.route)

        Scaffold(
            bottomBar = {
                NavigationBar {
                    Destination.entries.forEach { destination ->
                        val selected = destination == currentDestination
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) {
                                        destination.selectedIcon
                                    } else {
                                        destination.unselectedIcon
                                    },
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Destination.startRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                composable(Destination.Home.route) { HomeScreen() }
                composable(Destination.Calendar.route) { CalendarScreen() }
                composable(Destination.Study.route) { StudyScreen() }
                composable(Destination.Class.route) { ClassScreen() }
                composable(Destination.Profile.route) { ProfileScreen() }
            }
        }
    }
}
