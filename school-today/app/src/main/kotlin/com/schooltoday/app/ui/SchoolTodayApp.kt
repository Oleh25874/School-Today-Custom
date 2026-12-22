package com.schooltoday.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.AppNavigationBar
import com.schooltoday.app.ui.components.AppScaffold
import com.schooltoday.app.ui.components.OfflineBanner
import com.schooltoday.app.ui.navigation.Destination
import com.schooltoday.app.ui.navigation.Routes
import com.schooltoday.app.ui.screens.AttendanceScreen
import com.schooltoday.app.ui.screens.CalendarScreen
import com.schooltoday.app.ui.screens.ChatListScreen
import com.schooltoday.app.ui.screens.ChatThreadScreen
import com.schooltoday.app.ui.screens.ClassScreen
import com.schooltoday.app.ui.screens.ClassroomCourseScreen
import com.schooltoday.app.ui.screens.ClassroomDetailScreen
import com.schooltoday.app.ui.screens.ClassroomPdfViewerScreen
import com.schooltoday.app.ui.screens.ClassroomPostDetailScreen
import com.schooltoday.app.ui.screens.ClassroomScreen
import com.schooltoday.app.ui.screens.ClassroomTodoScreen
import com.schooltoday.app.ui.screens.ClassroomUrlUtils
import com.schooltoday.app.ui.screens.ClassroomWebViewScreen
import com.schooltoday.app.ui.screens.DiaryScreen
import com.schooltoday.app.ui.screens.EvaluationDetailScreen
import com.schooltoday.app.ui.screens.EvaluationsScreen
import com.schooltoday.app.ui.screens.HomeScreen
import com.schooltoday.app.ui.screens.HomeworkScreen
import com.schooltoday.app.ui.screens.LoginScreen
import com.schooltoday.app.ui.screens.NastyaLoginScreen
import com.schooltoday.app.ui.screens.NewsScreen
import com.schooltoday.app.ui.screens.OutagesScreen
import com.schooltoday.app.ui.screens.ProfileScreen
import com.schooltoday.app.ui.screens.ProgressScreen
import com.schooltoday.app.ui.screens.ReportsScreen
import com.schooltoday.app.ui.screens.SettingsScreen
import com.schooltoday.app.ui.screens.SubjectGradesScreen
import com.schooltoday.app.ui.screens.StudyScheduleScreen
import com.schooltoday.app.ui.theme.SchoolTodayTheme
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel
import com.schooltoday.app.ui.viewmodel.ProgressViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import kotlinx.coroutines.launch

@Composable
fun SchoolTodayApp(
    initialRoute: String? = null,
    onInitialRouteConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val application = context.applicationContext as com.schooltoday.app.SchoolTodayApplication
    val container = remember(application) { application.container }
    val classroomEnabled by container.classroomSettingsStore.enabled.collectAsStateWithLifecycle()
    val designSettings by container.designSettingsStore.state.collectAsStateWithLifecycle()

    val session by container.auth.session.collectAsStateWithLifecycle()
    val mainCache by container.mainSnapshotStatus.collectAsStateWithLifecycle()
    val nastyaCache by container.nastyaSnapshotStatus.collectAsStateWithLifecycle()
    val classroomViewModel: ClassroomViewModel? = if (classroomEnabled) {
        viewModel(factory = AppViewModelProvider.Factory)
    } else {
        null
    }

    SchoolTodayTheme(
        themeMode = designSettings.themeMode,
        designStyle = designSettings.style,
        accentColorArgb = designSettings.accentColorArgb,
        useDynamicColor = designSettings.useDynamicColor,
    ) {
        val navController = rememberNavController()

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val isTopLevel = Destination.entries.any { it.route == currentRoute }
        val cacheStatus = if (currentRoute == Routes.StudySchedule) {
            nastyaCache
        } else {
            mainCache
        }

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val soonTemplate = stringResource(R.string.section_soon)
        val signedInMessage = stringResource(R.string.login_signed_in)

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
        val openClassroomWeb: (String, String) -> Unit = { url, title ->
            when {
                ClassroomUrlUtils.isIntentScheme(url) || ClassroomUrlUtils.isMeetUrl(url) ->
                    ClassroomUrlUtils.launchExternalUrl(context, url)

                ClassroomUrlUtils.resolvePdfDownloadUrl(url) != null ->
                    navController.navigate(Routes.classroomPdf(url, title))

                else ->
                    navController.navigate(Routes.classroomWeb(url, title))
            }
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

        // Тап по сповіщенню про оцінку: одразу відкриваємо потрібний екран.
        LaunchedEffect(initialRoute) {
            val route = initialRoute ?: return@LaunchedEffect
            navController.navigate(route) { launchSingleTop = true }
            onInitialRouteConsumed()
        }

        AppScaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopLevel) {
                    val visibleDestinations = remember(classroomEnabled) {
                        Destination.entries.filter { it != Destination.Classroom || classroomEnabled }
                    }
                    AppNavigationBar {
                        visibleDestinations.forEach { destination ->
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                OfflineBanner(
                    visible = cacheStatus.isOffline,
                    hasCachedData = cacheStatus.hasData,
                )
                NavHost(
                    navController = navController,
                    startDestination = Destination.startRoute,
                    modifier = Modifier.fillMaxSize(),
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
                        onOpenNews = { navController.navigate(Routes.News) },
                        onOpenSchedule = { navController.navigate(Routes.Calendar) },
                        onOpenDiary = { navController.navigate(Routes.Diary) },
                        onOpenHomework = { navController.navigate(Routes.Homework) },
                        onOpenProgress = { navController.navigate(Routes.Progress) },
                        onOpenAttendance = { navController.navigate(Routes.Attendance) },
                        onOpenOutages = { navController.navigate(Routes.Outages) },
                        onOpenReports = { navController.navigate(Routes.Evaluations) },
                        onOpenNastyaSchedule = { navController.navigate(Routes.StudySchedule) },
                        onOpenChat = { navController.navigate(Routes.ChatList) },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.News) {
                    NewsScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Calendar) {
                    CalendarScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Destination.Classroom.route) {
                    val activeClassroomViewModel = classroomViewModel
                    if (classroomEnabled && activeClassroomViewModel != null) {
                        ClassroomScreen(
                            onOpenCourse = { course ->
                                navController.navigate(Routes.classroomCourse(course.id))
                            },
                            onOpenTodo = {
                                navController.navigate(Routes.ClassroomTodo)
                            },
                            onOpenWeb = openClassroomWeb,
                            viewModel = activeClassroomViewModel,
                        )
                    }
                }
                composable(
                    route = Routes.ClassroomCourse,
                    arguments = listOf(navArgument("courseId") { type = NavType.StringType }),
                ) { entry ->
                    val courseId = android.net.Uri.decode(
                        entry.arguments?.getString("courseId").orEmpty(),
                    )
                    val activeClassroomViewModel =
                        classroomViewModel ?: viewModel(factory = AppViewModelProvider.Factory)
                    ClassroomCourseScreen(
                        courseId = courseId,
                        onBack = { navController.popBackStack() },
                        onOpenAssignment = { assignment ->
                            navController.navigate(Routes.classroomDetail(assignment.id))
                        },
                        onOpenPost = { cId, post ->
                            navController.navigate(Routes.classroomPostDetail(cId, post.id))
                        },
                        onOpenWeb = openClassroomWeb,
                        viewModel = activeClassroomViewModel,
                    )
                }
                composable(
                    route = Routes.ClassroomPostDetail,
                    arguments = listOf(
                        navArgument("courseId") { type = NavType.StringType },
                        navArgument("postId") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val courseId = android.net.Uri.decode(
                        entry.arguments?.getString("courseId").orEmpty(),
                    )
                    val postId = android.net.Uri.decode(
                        entry.arguments?.getString("postId").orEmpty(),
                    )
                    val activeClassroomViewModel =
                        classroomViewModel ?: viewModel(factory = AppViewModelProvider.Factory)
                    ClassroomPostDetailScreen(
                        courseId = courseId,
                        postId = postId,
                        onBack = { navController.popBackStack() },
                        onOpenWeb = openClassroomWeb,
                        viewModel = activeClassroomViewModel,
                    )
                }
                composable(Routes.ClassroomTodo) {
                    val activeClassroomViewModel =
                        classroomViewModel ?: viewModel(factory = AppViewModelProvider.Factory)
                    ClassroomTodoScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAssignment = { assignment ->
                            navController.navigate(Routes.classroomDetail(assignment.id))
                        },
                        onOpenWeb = openClassroomWeb,
                        viewModel = activeClassroomViewModel,
                    )
                }
                composable(
                    route = Routes.ClassroomDetail,
                    arguments = listOf(navArgument("assignmentId") { type = NavType.StringType }),
                ) { entry ->
                    val assignmentId = android.net.Uri.decode(
                        entry.arguments?.getString("assignmentId").orEmpty(),
                    )
                    val activeClassroomViewModel =
                        classroomViewModel ?: viewModel(factory = AppViewModelProvider.Factory)
                    ClassroomDetailScreen(
                        assignmentId = assignmentId,
                        onBack = { navController.popBackStack() },
                        onOpenWeb = openClassroomWeb,
                        viewModel = activeClassroomViewModel,
                    )
                }
                composable(
                    route = Routes.ClassroomPdf,
                    arguments = listOf(
                        navArgument("url") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                    ),
                ) { entry ->
                    val url = android.net.Uri.decode(entry.arguments?.getString("url").orEmpty())
                    val title = android.net.Uri.decode(entry.arguments?.getString("title").orEmpty())
                    ClassroomPdfViewerScreen(
                        url = url,
                        title = title,
                        onBack = { navController.popBackStack() },
                        onOpenWebFallback = {
                            navController.popBackStack()
                            navController.navigate(Routes.classroomWeb(url, title))
                        },
                    )
                }
                composable(
                    route = Routes.ClassroomWeb,
                    arguments = listOf(
                        navArgument("url") {
                            type = NavType.StringType
                            defaultValue = "https://classroom.google.com/a/not-turned-in/all"
                        },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                    ),
                ) { entry ->
                    val url = android.net.Uri.decode(entry.arguments?.getString("url").orEmpty())
                    val title = android.net.Uri.decode(entry.arguments?.getString("title").orEmpty())
                    ClassroomWebViewScreen(
                        url = url,
                        title = title,
                        onBack = { navController.popBackStack() },
                        onAuthCompleted = { classroomViewModel?.refresh() },
                    )
                }
                composable(Destination.Class.route) {
                    ClassScreen(
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Destination.Profile.route) {
                    ProfileScreen(
                        onOpenSettings = { navController.navigate(Routes.Settings) },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Settings) {
                    SettingsScreen(
                        designStyle = designSettings.style,
                        onDesignStyleChange = { container.designSettingsStore.setStyle(it) },
                        themeMode = designSettings.themeMode,
                        onThemeModeChange = { container.designSettingsStore.setThemeMode(it) },
                        accentColorArgb = designSettings.accentColorArgb,
                        onAccentColorChange = { container.designSettingsStore.setAccentColor(it) },
                        useDynamicColor = designSettings.useDynamicColor,
                        onUseDynamicColorChange = { container.designSettingsStore.setUseDynamicColor(it) },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.Diary) {
                    DiaryScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.StudySchedule) {
                    StudyScheduleScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.NastyaLogin) },
                    )
                }
                composable(Routes.NastyaLogin) {
                    NastyaLoginScreen(
                        onBack = { navController.popBackStack() },
                        onSignedIn = { navController.popBackStack() },
                    )
                }
                composable(Routes.Homework) {
                    HomeworkScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                    )
                }
                composable(Routes.Outages) {
                    OutagesScreen(
                        onBack = { navController.popBackStack() },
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
                composable(Routes.Evaluations) {
                    EvaluationsScreen(
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                        onOpenDocument = { documentId ->
                            navController.navigate(Routes.evaluationDetail(documentId))
                        },
                    )
                }
                composable(
                    route = Routes.EvaluationDetail,
                    arguments = listOf(navArgument("documentId") { type = NavType.IntType }),
                ) { entry ->
                    EvaluationDetailScreen(
                        documentId = entry.arguments?.getInt("documentId") ?: 0,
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
                composable(
                    route = Routes.SubjectGrades,
                    arguments = listOf(
                        navArgument("subjectId") { type = NavType.IntType },
                    ),
                ) { entry ->
                    val subjectId = entry.arguments?.getInt("subjectId") ?: 0
                    val progressEntry = remember(entry) {
                        runCatching { navController.getBackStackEntry(Routes.Progress) }.getOrNull()
                    }
                    val sharedProgressViewModel: ProgressViewModel = if (progressEntry != null) {
                        viewModel(progressEntry, factory = AppViewModelProvider.Factory)
                    } else {
                        viewModel(factory = AppViewModelProvider.Factory)
                    }
                    SubjectGradesScreen(
                        subjectId = subjectId,
                        onBack = { navController.popBackStack() },
                        onSignIn = { navController.navigate(Routes.Login) },
                        viewModel = sharedProgressViewModel,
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
}