package com.schooltoday.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.ClassroomCourse
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.liquidGlassSurface
import com.schooltoday.app.ui.theme.AppDesignStyle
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
    val classroomTitle = stringResource(R.string.tab_classroom)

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
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(
                        onClick = { viewModel.refreshCourses() },
                        enabled = !state.isSyncingCourses,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.classroom_refresh),
                        )
                    }
                    IconButton(
                        onClick = { onOpenWeb("https://classroom.google.com/u/0/h", classroomTitle) },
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
                                "https://classroom.google.com/u/0/h",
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
                            onClick = { onOpenWeb("https://classroom.google.com/u/0/h", classroomTitle) },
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

                        items(
                            items = state.courses,
                            key = { it.id },
                        ) { course ->
                            CourseBannerCard(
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
internal fun CourseBannerCard(
    course: ClassroomCourse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    val shape = RoundedCornerShape(spec.cardRadius)
    val palette = courseBannerColors(course.bannerColorIndex)

    val borderMod = if (spec.borderBrush != null) {
        Modifier.border(spec.borderWidth, spec.borderBrush, shape)
    } else {
        Modifier.border(spec.borderWidth, Color.White.copy(alpha = 0.14f), shape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(128.dp)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(palette.first, palette.second),
                ),
            )
            .liquidGlassSurface(
                enabled = spec.style == AppDesignStyle.LIQUID_GLASS,
                cornerRadius = spec.cardRadius,
                isDark = true,
            )
            .then(borderMod)
            .clickable(onClick = onClick),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.height * 0.85f,
                center = Offset(size.width * 0.92f, size.height * 0.18f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.height * 0.55f,
                center = Offset(size.width * 0.72f, size.height * 0.95f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (course.subtitle.isNotBlank()) {
                    Text(
                        text = course.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (course.teacherName.isNotBlank()) {
                Text(
                    text = course.teacherName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
