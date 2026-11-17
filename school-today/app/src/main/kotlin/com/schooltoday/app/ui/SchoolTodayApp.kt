package com.schooltoday.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schooltoday.app.R
import com.schooltoday.app.data.settings.ThemeStore
import com.schooltoday.app.ui.navigation.Destination
import com.schooltoday.app.ui.navigation.Routes
import com.schooltoday.app.ui.screens.AccountScreen
import com.schooltoday.app.ui.screens.AttendanceScreen
import com.schooltoday.app.ui.screens.CalendarScreen
import com.schooltoday.app.ui.screens.ChatListScreen
import com.schooltoday.app.ui.screens.ChatThreadScreen
import com.schooltoday.app.ui.screens.ClassScreen
import com.schooltoday.app.ui.screens.ConnectChildScreen
import com.schooltoday.app.ui.screens.DiaryScreen
import com.schooltoday.app.ui.screens.HomeScreen
import com.schooltoday.app.ui.screens.HomeworkScreen
import com.schooltoday.app.ui.screens.LoginScreen
import com.schooltoday.app.ui.screens.NewsScreen
import com.schooltoday.app.ui.screens.NotificationsScreen
import com.schooltoday.app.ui.screens.ProfileScreen
import com.schooltoday.app.ui.screens.ProgressScreen
import com.schooltoday.app.ui.screens.ReportsScreen
import com.schooltoday.app.ui.screens.SubjectGradesScreen
import com.schooltoday.app.ui.screens.StudyScreen
import com.schooltoday.app.ui.screens.StudySection
import com.schooltoday.app.ui.theme.SchoolTodayTheme
import androidx.navigation.NavType
import androidx.navigation.navArgument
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

        // Якщо сесії немає — йдемо на екран входу; якщо є — залишаємось на головній.
        LaunchedEffect(session) {
            if (session == null) {
                navController.navigate(Routes.Login) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isTopLevel = Destination.entries.any { it.route == currentRoute }

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val soonTemplate = stringResource(R.string.section_soon)
        val signedInMessage = stringResource(R.string.login_signed_in)
        val sectionLabels = StudySection.entries.associateWith { stringResource(it.labelRes) }

        // Перехід між вкладками — м'яке згасання; у другорівневий екран —
        // короткий зсув уперед, як у Material 3 Expressive.
        val tabRoutes = remember { Destination.entries.mapTo(HashSet()) { it.route } }
        fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
            initialState.destination.route in tabRoutes &&
                targetState.destination.route in tabRoutes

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
                                label = {
                                    // На вузьких екранах (360 dp) підпис не має
                                    // переноситися посеред слова.
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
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
                enterTransition = {
                    if (isTabSwitch()) {
                        fadeIn(tween(durationMillis = 120))
                    } else {
                        fadeIn(tween(durationMillis = 180))
                    }
                },
                exitTransition = {
                    fadeOut(tween(durationMillis = 120))
                },
                popEnterTransition = { fadeIn(tween(durationMillis = 150)) },
                popExitTransition = { fadeOut(tween(durationMillis = 120)) },
            ) {
                composable(Destination.Home.route) {
                    HomeScreen(
                        onOpenSchedule = { openTab(Destination.Calendar) },
                        onOpenProgress = { navController.navigate(Routes.Progress) },
                        onOpenHomework = { navController.navigate(Routes.Homework) },
                        onOpenChat = { navController.navigate(Routes.ChatList) },
                        onOpenNews = { navController.navigate(Routes.News) },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.News) {
                    NewsScreen(
                        onBack = { navController.popBackStack() },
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
                    ClassScreen(
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Destination.Profile.route) {
                    ProfileScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            themeStore.save(mode)
                        },
                        onSignIn = { navController.navigate(Routes.Login) },
                        onOpen = { screenName ->
                            when (screenName) {
                                "Зміна даних облікового запису" ->
                                    navController.navigate(Routes.Account)
                                "Підключити дитину" ->
                                    navController.navigate(Routes.ConnectChild)
                                "Сповіщення" ->
                                    navController.navigate(Routes.Notifications)
                                else -> showSoon(screenName)
                            }
                        },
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
                composable(Routes.Progress) {
                    ProgressScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                        onSubjectClick = { subjectId ->
                            navController.navigate(Routes.subjectGrades(subjectId))
                        },
                    )
                }
                composable(Routes.Attendance) {
                    AttendanceScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Reports) {
                    ReportsScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.ChatList) {
                    ChatListScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                        onOpenChat = { chatId, chatName ->
                            navController.navigate(Routes.chatThread(chatId, chatName)) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = Routes.ChatThread,
                    arguments = listOf(
                        navArgument("chatId") { type = NavType.IntType },
                        navArgument("chatName") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = ""
                        },
                    ),
                ) { entry ->
                    val chatId = entry.arguments?.getInt("chatId") ?: 0
                    val chatName = entry.arguments?.getString("chatName").orEmpty()
                    ChatThreadScreen(
                        chatId = chatId,
                        chatName = chatName.ifBlank { stringResource(R.string.chat_title) },
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Account) {
                    AccountScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.ConnectChild) {
                    ConnectChildScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.Notifications) {
                    NotificationsScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = Routes.SubjectGrades,
                    arguments = listOf(
                        navArgument("subjectId") { type = NavType.IntType },
                    ),
                ) { entry ->
                    val subjectId = entry.arguments?.getInt("subjectId") ?: 0
                    SubjectGradesScreen(
                        subjectId = subjectId,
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
