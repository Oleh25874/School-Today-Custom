package com.schooltoday.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.model.ClassroomCourse
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Головний екран вкладки «Класрум» (аналог домашнього екрана Google Classroom):
 * - ScreenHeader + кнопки оновлення та відкриття веб-версії
 * - Швидкий доступ до глобального «Список завдань» (To-Do)
 * - Список карток активних курсів із темним градієнтним банером, назвою, предметом та вчителем
 * - Прихований WebView-скрейпер [HiddenClassroomScraper] у режимі [ClassroomScrapeMode.Courses]
 */
@Composable
fun ClassroomScreen(
    onOpenCourse: (ClassroomCourse) -> Unit,
    onOpenTodo: () -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val app = LocalContext.current.applicationContext as SchoolTodayApplication
    val accountIndex by app.container.classroomSettingsStore.accountIndex.collectAsStateWithLifecycle()
    val homeUrl = remember(accountIndex) { "https://classroom.google.com/u/$accountIndex/h" }
    val classroomTitle = stringResource(R.string.tab_classroom)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredCourses = remember(state.courses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) state.courses
        else state.courses.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.subtitle.contains(q, ignoreCase = true) ||
                it.teacherName.contains(q, ignoreCase = true)
        }
    }
    val syncedAt = state.lastSyncedAtMs
    val freshnessLabel = if (syncedAt != null && syncedAt > 0L) {
        val mins = ((System.currentTimeMillis() - syncedAt) / 60_000L).coerceAtLeast(0L)
        when {
            mins < 1L -> stringResource(R.string.classroom_synced_just_now)
            mins < 60L -> stringResource(R.string.classroom_synced_mins_ago, mins.toInt())
            else -> stringResource(R.string.classroom_synced_hours_ago, (mins / 60L).toInt())
        }
    } else {
        null
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.screenHorizontal,
                        end = Spacing.screenHorizontal,
                        top = Spacing.sm,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ScreenHeader(
                    title = classroomTitle,
                    subtitle = freshnessLabel,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(
                        onClick = { viewModel.refreshCourses() },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.classroom_refresh),
                        )
                    }
                    IconButton(
                        onClick = { onOpenWeb(homeUrl, classroomTitle) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = stringResource(R.string.classroom_open_web),
                        )
                    }
                }
            }

            if (state.isSyncingCourses) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                state.needsLogin -> {
                    ClassroomLoginPrompt(
                        onLogin = {
                            onOpenWeb(
                                homeUrl,
                                classroomTitle,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.lg),
                    )
                }

                state.courses.isEmpty() && !state.isSyncingCourses -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = Spacing.screenHorizontal),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.School,
                            title = stringResource(R.string.classroom_courses_empty_title),
                            body = stringResource(R.string.classroom_courses_empty_body),
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.lg))
                        val emptySpec = LocalAppDesignSpec.current
                        OutlinedButton(
                            onClick = { onOpenWeb(homeUrl, classroomTitle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSize.primaryButtonHeight),
                            shape = RoundedCornerShape(emptySpec.controlRadius),
                        ) {
                            Text(stringResource(R.string.classroom_open_web))
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = Spacing.screenHorizontal,
                            end = Spacing.screenHorizontal,
                            top = AppSpacing.sm,
                            bottom = Spacing.screenBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        item(key = "todo_quick_access") {
                            TodoQuickAccessChip(
                                onClick = onOpenTodo,
                                modifier = Modifier.animateItem(),
                            )
                        }

                        if (state.courses.size >= 4) {
                            item(key = "course_search") {
                                val spec = LocalAppDesignSpec.current
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(stringResource(R.string.classroom_search_courses)) },
                                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Outlined.Close, contentDescription = null)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(spec.controlRadius),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        items(
                            items = filteredCourses,
                            key = { it.id },
                        ) { course ->
                            CourseTileCard(
                                course = course,
                                onClick = { onOpenCourse(course) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }

        HiddenClassroomScraper(
            mode = ClassroomScrapeMode.Courses,
            syncTrigger = state.coursesSyncTrigger,
            onLoginRequired = { viewModel.onLoginRequired() },
            onExtracted = { json -> viewModel.onCoursesExtracted(json) },
            onTimeout = { viewModel.onCoursesTimeout() },
            accountIndex = accountIndex,
        )
    }
}

@Composable
private fun TodoQuickAccessChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        onClick = onClick,
        radius = spec.controlRadius,
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Surface(
                shape = RoundedCornerShape(spec.badgeRadius),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Checklist,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.classroom_todo_quick),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun CourseTileCard(
    course: ClassroomCourse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    val accentColor = courseBannerColors(course.bannerColorIndex).first
    val primaryTitle = formatCoursePrimaryTitle(course)

    AppCard(
        onClick = onClick,
        radius = spec.cardRadius,
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 44.dp)
                    .clip(RoundedCornerShape(spec.badgeRadius))
                    .background(accentColor),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (course.teacherName.isNotBlank()) {
                    Text(
                        text = course.teacherName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun formatCoursePrimaryTitle(course: ClassroomCourse): String {
    val title = course.title.trim()
    val subtitle = course.subtitle.trim()
    return when {
        subtitle.isBlank() -> title
        subtitle.equals(title, ignoreCase = true) -> title
        subtitle.equals(course.teacherName.trim(), ignoreCase = true) -> title
        title.contains(subtitle, ignoreCase = true) -> title
        else -> "$title • $subtitle"
    }
}

internal fun courseBannerColors(index: Int): Pair<Color, Color> = when (Math.floorMod(index, 8)) {
    0 -> Color(0xFF1A3A5C) to Color(0xFF0F233A) // Глибокий сапфір
    1 -> Color(0xFF164B44) to Color(0xFF0D2F2B) // Смарагдовий
    2 -> Color(0xFF3E2D5C) to Color(0xFF231936) // Сливовий індиго
    3 -> Color(0xFF5A3720) to Color(0xFF361F11) // Теплий бурштин
    4 -> Color(0xFF18495B) to Color(0xFF0E2C38) // Морська бірюза
    5 -> Color(0xFF542838) to Color(0xFF321621) // Бордо
    6 -> Color(0xFF2E472D) to Color(0xFF1A2B1A) // Хвойний
    else -> Color(0xFF333C47) to Color(0xFF1E242B) // Графіт
}

@Composable
internal fun ClassroomLoginPrompt(
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(R.string.classroom_login_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.classroom_login_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSize.primaryButtonHeight),
                shape = RoundedCornerShape(spec.controlRadius),
            ) {
                Text(stringResource(R.string.classroom_login_btn))
            }
        }
    }
}
