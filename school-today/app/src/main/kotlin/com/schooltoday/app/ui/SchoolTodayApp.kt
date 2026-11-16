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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schooltoday.app.R
import com.schooltoday.app.data.settings.ThemeStore
import com.schooltoday.app.ui.navigation.Destination
import com.schooltoday.app.ui.navigation.Routes
import com.schooltoday.app.ui.screens.CalendarScreen
import com.schooltoday.app.ui.screens.ClassScreen
import com.schooltoday.app.ui.screens.DiaryScreen
import com.schooltoday.app.ui.screens.HomeScreen
import com.schooltoday.app.ui.screens.HomeworkScreen
import com.schooltoday.app.ui.screens.LoginScreen
import com.schooltoday.app.ui.screens.ProfileScreen
import com.schooltoday.app.ui.screens.StudyScreen
import com.schooltoday.app.ui.screens.StudySection
import com.schooltoday.app.ui.theme.SchoolTodayTheme
import kotlinx.coroutines.launch

@Composable
fun SchoolTodayApp() {
    val context = LocalContext.current
    val application = context.applicationContext as com.schooltoday.app.SchoolTodayApplication
    val container = remember(application) { application.container }

    val themeStore = remember(context) { ThemeStore(context) }
    var themeMode by rememberSaveable { mutableStateOf(themeStore.load()) }

    val session by container.auth.session.collectAsStateWithLifecycle()

    // Сесію треба перевірити один раз: cookie могла лишитись з минулого запуску.
    LaunchedEffect(Unit) {
        container.auth.restore()
        container.refreshRepository()
    }

    SchoolTodayTheme(themeMode = themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isTopLevel = Destination.entries.any { it.route == currentRoute }

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val soonTemplate = stringResource(R.string.section_soon)
        val signedInMessage = stringResource(R.string.login_signed_in)
        val sectionLabels = StudySection.entries.associateWith { stringResource(it.labelRes) }

        val showMessage: (String) -> Unit = { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
        val showSoon: (String) -> Unit = { name ->
            showMessage(soonTemplate.format(name))
        }
        val openTab: (Destination) -> Unit = { destination ->
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        // Після входу чи виходу екрани мають перезавантажити дані з іншого джерела.
        LaunchedEffect(session?.userId) {
            container.refreshRepository()
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopLevel) {
                    NavigationBar {
                        Destination.entries.forEach { destination ->
                            val selected = destination == Destination.fromRoute(currentRoute)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) openTab(destination)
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
                    HomeScreen(
                        onOpenSchedule = { openTab(Destination.Calendar) },
                        onOpenDiary = { navController.navigate(Routes.Diary) },
                        onOpenHomework = { navController.navigate(Routes.Homework) },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Destination.Calendar.route) {
                    CalendarScreen(
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Destination.Study.route) {
                    StudyScreen(
                        onOpenSection = { section ->
                            val route = section.route
                            if (route != null) {
                                navController.navigate(route)
                            } else {
                                showSoon(sectionLabels.getValue(section))
                            }
                        },
                    )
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
                        onSignIn = { navController.navigate(Routes.Login) },
                        onOpen = showSoon,
                    )
                }
                composable(Routes.Diary) {
                    DiaryScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Homework) {
                    HomeworkScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Login) {
                    LoginScreen(
                        onBack = { navController.popBackStack() },
                        onSignedIn = {
                            container.refreshRepository()
                            navController.popBackStack()
                            showMessage(signedInMessage)
                        },
                    )
                }
            }
        }
    }
}
