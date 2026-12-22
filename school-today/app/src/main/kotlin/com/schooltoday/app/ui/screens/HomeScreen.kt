package com.schooltoday.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.SectionHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.HomeUiState
import com.schooltoday.app.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    onOpenNews: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenOutages: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenNastyaSchedule: () -> Unit,
    onOpenChat: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        CompactInfoCard(state = state)

        Spacer(modifier = Modifier.height(AppSpacing.md))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = Spacing.screenHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
        ) {
            if (!state.isSignedIn) {
                ConnectAccountCard(onSignIn = onSignIn)
            } else {
                LiveLessonHeroCard(
                    todayLessons = state.todayLessons,
                    tomorrowLessonsCount = state.tomorrowLessonsCount,
                    onOpenDiary = onOpenDiary,
                )

                QuickMetricsStrip(
                    pendingHomeworkCount = state.pendingHomeworkCount,
                    averageGradeLabel = state.averageGradeLabel,
                    onOpenHomework = onOpenHomework,
                    onOpenProgress = onOpenProgress,
                    onOpenAttendance = onOpenAttendance,
                )
            }

            SectionHeader(title = stringResource(R.string.home_section_quick))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        title = stringResource(R.string.home_quick_diary),
                        subtitle = stringResource(R.string.home_quick_diary_sub),
                        onClick = onOpenDiary,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.AutoMirrored.Outlined.Assignment,
                        title = stringResource(R.string.home_quick_homework),
                        subtitle = stringResource(R.string.home_quick_homework_sub),
                        onClick = onOpenHomework,
                    ),
                )

                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.Outlined.CalendarMonth,
                        title = stringResource(R.string.home_quick_schedule),
                        subtitle = stringResource(R.string.home_quick_schedule_sub),
                        onClick = onOpenSchedule,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.Insights,
                        title = stringResource(R.string.home_quick_marks),
                        subtitle = stringResource(R.string.home_quick_marks_sub),
                        onClick = onOpenProgress,
                    ),
                )

                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.Outlined.Bolt,
                        title = stringResource(R.string.home_quick_outages),
                        subtitle = stringResource(R.string.home_quick_outages_sub),
                        onClick = onOpenOutages,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.EventAvailable,
                        title = stringResource(R.string.home_quick_attendance),
                        subtitle = stringResource(R.string.home_quick_attendance_sub),
                        onClick = onOpenAttendance,
                    ),
                )

                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.Outlined.WorkspacePremium,
                        title = stringResource(R.string.home_quick_reports),
                        subtitle = stringResource(R.string.home_quick_reports_sub),
                        onClick = onOpenReports,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.School,
                        title = stringResource(R.string.home_tab_news),
                        subtitle = stringResource(R.string.home_news_subtitle),
                        onClick = onOpenNews,
                    ),
                )

                if (state.showSecondSchedule) {
                    HomeTileRow(
                        leftTile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.EventNote,
                            title = state.secondScheduleTitle,
                            subtitle = stringResource(R.string.home_quick_nastya_sub),
                            onClick = onOpenNastyaSchedule,
                        ),
                        rightTile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            title = stringResource(R.string.home_quick_chat),
                            subtitle = stringResource(R.string.home_quick_chat_sub),
                            onClick = onOpenChat,
                        ),
                    )
                } else {
                    HomeTile(
                        tile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            title = stringResource(R.string.home_quick_chat),
                            subtitle = stringResource(R.string.home_quick_chat_sub),
                            onClick = onOpenChat,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }
}

private sealed interface LiveLessonStatus {
    data class InProgress(
        val lesson: Lesson,
        val progress: Float,
        val minutesLeft: Int,
    ) : LiveLessonStatus

    data class Upcoming(
        val lesson: Lesson,
        val minutesUntil: Int,
        val isBreak: Boolean,
    ) : LiveLessonStatus

    data class FinishedToday(val tomorrowCount: Int) : LiveLessonStatus
    data class FreeDay(val tomorrowCount: Int) : LiveLessonStatus
}

private val TimeFormat = DateTimeFormatter.ofPattern("H:mm")

private fun parseLessonTime(raw: String): LocalTime? = runCatching {
    val clean = raw.trim().substringBefore(' ').take(5)
    LocalTime.parse(clean, TimeFormat)
}.getOrNull()

private fun computeLiveStatus(
    todayLessons: List<Lesson>,
    tomorrowCount: Int,
    now: LocalTime,
): LiveLessonStatus {
    val activeLessons = todayLessons.filterNot { it.isCancelled }
    if (activeLessons.isEmpty()) return LiveLessonStatus.FreeDay(tomorrowCount)

    val timed = activeLessons.mapNotNull { lesson ->
        val start = parseLessonTime(lesson.timeStart) ?: return@mapNotNull null
        val end = parseLessonTime(lesson.timeEnd) ?: start.plusMinutes(45)
        Triple(lesson, start, end)
    }.sortedBy { it.second }

    if (timed.isEmpty()) return LiveLessonStatus.FreeDay(tomorrowCount)

    timed.firstOrNull { (_, start, end) -> !now.isBefore(start) && now.isBefore(end) }?.let { (lesson, start, end) ->
        val total = Duration.between(start, end).toMinutes().coerceAtLeast(1)
        val elapsed = Duration.between(start, now).toMinutes().coerceIn(0, total)
        val left = (total - elapsed).toInt().coerceAtLeast(1)
        return LiveLessonStatus.InProgress(
            lesson = lesson,
            progress = elapsed.toFloat() / total.toFloat(),
            minutesLeft = left,
        )
    }

    val next = timed.firstOrNull { (_, start, _) -> now.isBefore(start) }
    if (next != null) {
        val hadEarlier = timed.any { (_, _, end) -> !now.isBefore(end) }
        val mins = Duration.between(now, next.second).toMinutes().toInt().coerceAtLeast(1)
        return LiveLessonStatus.Upcoming(
            lesson = next.first,
            minutesUntil = mins,
            isBreak = hadEarlier,
        )
    }

    return LiveLessonStatus.FinishedToday(tomorrowCount)
}

@Composable
private fun LiveLessonHeroCard(
    todayLessons: List<Lesson>,
    tomorrowLessonsCount: Int,
    onOpenDiary: () -> Unit,
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = LocalTime.now()
        }
    }

    val status = remember(todayLessons, tomorrowLessonsCount, now) {
        computeLiveStatus(todayLessons, tomorrowLessonsCount, now)
    }

    AppCard(
        onClick = onOpenDiary,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            when (status) {
                is LiveLessonStatus.InProgress -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(
                            text = stringResource(R.string.home_live_now),
                            tone = ChipTone.Success,
                        )
                        Text(
                            text = stringResource(R.string.home_live_mins_left, status.minutesLeft),
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalSuccessColor.current,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = status.lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${status.lesson.timeStart} – ${status.lesson.timeEnd}" +
                            status.lesson.room.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = { status.progress },
                        color = LocalSuccessColor.current,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                }

                is LiveLessonStatus.Upcoming -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(
                            text = if (status.isBreak) {
                                stringResource(R.string.home_live_break, status.lesson.timeStart)
                            } else {
                                stringResource(R.string.home_live_upcoming, status.lesson.timeStart)
                            },
                            tone = ChipTone.Info,
                        )
                        Text(
                            text = stringResource(R.string.home_live_starts_in, status.minutesUntil),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = status.lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        status.lesson.room.takeIf { it.isNotBlank() },
                        status.lesson.teacher.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                is LiveLessonStatus.FinishedToday -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_live_done_today),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (status.tomorrowCount > 0) {
                        Text(
                            text = stringResource(R.string.home_live_tomorrow_count, status.tomorrowCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is LiveLessonStatus.FreeDay -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_live_free_day),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (status.tomorrowCount > 0) {
                        Text(
                            text = stringResource(R.string.home_live_tomorrow_count, status.tomorrowCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMetricsStrip(
    pendingHomeworkCount: Int,
    averageGradeLabel: String,
    onOpenHomework: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenAttendance: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        AppCard(
            onClick = onOpenHomework,
            useNestedSurface = true,
            contentPadding = PaddingValues(AppSpacing.md),
            modifier = Modifier.weight(1f),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.home_metric_homework),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (pendingHomeworkCount > 0) {
                        stringResource(R.string.home_metric_homework_active, pendingHomeworkCount)
                    } else {
                        stringResource(R.string.home_metric_homework_all_done)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (pendingHomeworkCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalSuccessColor.current
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        AppCard(
            onClick = if (averageGradeLabel.isNotBlank()) onOpenProgress else onOpenAttendance,
            useNestedSurface = true,
            contentPadding = PaddingValues(AppSpacing.md),
            modifier = Modifier.weight(1f),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = if (averageGradeLabel.isNotBlank()) {
                        stringResource(R.string.home_metric_average)
                    } else {
                        stringResource(R.string.home_metric_attendance)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = averageGradeLabel.ifBlank { "→" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

data class HomeTileData(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

@Composable
private fun HomeTileRow(
    leftTile: HomeTileData,
    rightTile: HomeTileData,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        HomeTile(tile = leftTile, modifier = Modifier.weight(1f))
        HomeTile(tile = rightTile, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HomeTile(
    tile: HomeTileData,
    modifier: Modifier = Modifier,
) {
    AppCard(
        onClick = tile.onClick,
        useNestedSurface = true,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Картка привітання у верхній частині екрана. */
@Composable
private fun CompactInfoCard(state: HomeUiState) {
    val greeting = if (state.name.isBlank()) {
        stringResource(R.string.home_greeting)
    } else {
        stringResource(R.string.home_greeting_name, state.name)
    }

    AppCard(
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal)
            .padding(top = AppSpacing.xs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!state.isSignedIn) {
                Text(
                    text = stringResource(R.string.home_connect_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Підключення облікового запису для тих, хто ще не ввійшов. */
@Composable
private fun ConnectAccountCard(onSignIn: () -> Unit) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(AppSpacing.xl),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(AppSpacing.sm)
                        .size(24.dp),
                )
            }
            Text(
                text = stringResource(R.string.home_connect_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.home_connect_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Button(
                onClick = onSignIn,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(spec.controlRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.action_sign_in))
            }
        }
    }
}
