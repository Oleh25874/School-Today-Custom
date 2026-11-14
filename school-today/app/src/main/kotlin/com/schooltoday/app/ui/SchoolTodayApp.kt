package com.schooltoday.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schooltoday.app.R
import com.schooltoday.app.data.settings.ThemeStore
import com.schooltoday.app.ui.navigation.Destination
import com.schooltoday.app.ui.screens.CalendarScreen
import com.schooltoday.app.ui.screens.ClassScreen
import com.schooltoday.app.ui.screens.HomeScreen
import com.schooltoday.app.ui.screens.ProfileScreen
import com.schooltoday.app.ui.screens.StudyScreen
import com.schooltoday.app.ui.theme.SchoolTodayTheme
import kotlinx.coroutines.launch

@Composable
fun SchoolTodayApp() {
    val context = LocalContext.current
    val themeStore = remember(context) { ThemeStore(context) }
    var themeMode by rememberSaveable { mutableStateOf(themeStore.load()) }

    SchoolTodayTheme(themeMode = themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = Destination.fromRoute(backStackEntry?.destination?.route)

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val soonTemplate = stringResource(R.string.section_soon)
        val showSoon: (String) -> Unit = { name ->
            scope.launch {
                snackbarHostState.showSnackbar(soonTemplate.format(name))
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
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
                composable(Destination.Home.route) {
                    HomeScreen(onOpen = showSoon)
                }
                composable(Destination.Calendar.route) {
                    CalendarScreen()
                }
                composable(Destination.Study.route) {
                    StudyScreen(onOpenSection = showSoon)
                }
                composable(Destination.Class.route) {
                    ClassScreen()
                }
                composable(Destination.Profile.route) {
                    ProfileScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            themeStore.save(mode)
                        },
                        onOpen = showSoon,
                    )
                }
            }
        }
    }
}
