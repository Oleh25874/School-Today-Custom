package com.schooltoday.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.CalendarViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShortWeekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд")

/** Формат дати створюється один раз: `ofPattern` у композиції — зайва робота. */
private val DayMonthFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

@Composable
fun CalendarScreen(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.sm,
            ),
        ) {
            ScreenHeader(
                title = stringResource(R.string.tab_calendar),
                subtitle = stringResource(R.string.calendar_subtitle),
            )
            if (state.days.isNotEmpty()) {
                WeekStrip(
                    week = state.days,
                    selectedIndex = state.selectedIndex.coerceIn(0, state.days.lastIndex),
                    onSelect = viewModel::selectDay,
                )
            }
        }

        Spacer(Modifier.height(Spacing.lg))

        when {
            state.isInitialLoading -> LoadingState()

            error == DataError.Unauthorized -> LoadErrorCard(
                error = error,
                onRetry = onSignIn,
                actionLabel = stringResource(R.string.action_sign_in),
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )

            error != null && state.days.isEmpty() -> LoadErrorCard(
                error = error,
                onRetry = viewModel::load,
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )

            state.days.isEmpty() -> Text(
                text = stringResource(R.string.calendar_no_lessons),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )

            else -> DayLessons(
                day = state.days[state.selectedIndex.coerceIn(0, state.days.lastIndex)],
            )
        }
    }
}

@Composable
private fun WeekStrip(
    week: List<DaySchedule>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        week.forEachIndexed { index, day ->
            val selected = index == selectedIndex
            val isToday = day.date == LocalDate.now()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(index) },
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = ShortWeekdays[(day.date.dayOfWeek.value - 1).coerceIn(0, 6)],
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(5.dp)
                                .background(
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    shape = RoundedCornerShape(50),
                                ),
                        )
                    } else {
                        Spacer(Modifier.height(7.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayLessons(day: DaySchedule) {
    val dateText = day.date.format(DayMonthFormat)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item {
            Text(
                text = "${day.dayOfWeekName}, $dateText",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.xs),
            )
        }
        if (day.lessons.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.calendar_no_lessons),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.lg),
                    )
                }
            }
        } else {
            items(
                day.lessons,
                key = { it.id },
                contentType = { "lesson" },
            ) { lesson ->
                LessonCard(lesson)
            }
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.lg),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(52.dp),
            ) {
                Text(
                    text = lesson.timeStart,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = lesson.timeEnd,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = Spacing.md)
                    .width(2.dp)
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Text(
                        text = lesson.subject,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (lesson.isCancelled) {
                        StatusChip(
                            text = stringResource(R.string.lesson_cancelled),
                            tone = ChipTone.Danger,
                        )
                    }
                }
                Text(
                    text = "${lesson.room} · ${lesson.teacher}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = lesson.topic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lesson.homework != null) {
                    Text(
                        text = stringResource(R.string.lesson_homework, lesson.homework),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.xs),
                    )
                }
            }
        }
    }
}
