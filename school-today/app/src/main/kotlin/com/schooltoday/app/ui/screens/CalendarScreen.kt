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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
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
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.CalendarViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Формат дати створюється один раз: `ofPattern` у композиції — зайва робота. */
private val DayMonthFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))
private val EventDayFormat = DateTimeFormatter.ofPattern("d", Locale.forLanguageTag("uk"))
private val EventMonthFormat = DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("uk"))

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.home_quick_schedule),
            onBack = onBack,
        )

        Column(
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.sm,
            ),
        ) {
            if (state.days.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { viewModel.navigateWeek(-1) },
                    ) {
                        Text(text = "‹")
                    }
                    Text(
                        text = state.days.first().date.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(
                        onClick = { viewModel.navigateWeek(1) },
                    ) {
                        Text(text = "›")
                    }
                }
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

            else -> CalendarContent(
                day = state.days[state.selectedIndex.coerceIn(0, state.days.lastIndex)],
                events = state.upcomingEvents,
            )
        }
    }
}

@Composable
internal fun WeekStrip(
    week: List<DaySchedule>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val shortWeekdays = stringArrayResource(R.array.weekdays_short)
    val spec = LocalAppDesignSpec.current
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
                shape = RoundedCornerShape(spec.controlRadius),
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
                    modifier = Modifier.padding(vertical = AppSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = shortWeekdays[(day.date.dayOfWeek.value - 1).coerceIn(0, 6)],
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
                                .size(AppSpacing.xs)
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
                        Spacer(Modifier.height(AppSpacing.sm))
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarContent(
    day: DaySchedule,
    events: List<com.schooltoday.app.model.CalendarEvent>,
) {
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
                AppCard(
                    contentPadding = PaddingValues(AppSpacing.lg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.calendar_no_lessons_for_day),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = day.lessons,
                key = { index, lesson ->
                    // Унікальний ключ: дата + id уроку + індекс. Неурокові записи
                    // (дні народження) відфільтровані у SchoolApi.daybook.
                    "${lesson.date?.toEpochDay() ?: 0}-${lesson.id}-$index"
                },
            ) { index, lesson ->
                LessonCard(lesson)
            }
        }

        if (events.isNotEmpty()) {
            item(key = "events-header", contentType = "events-header") {
                Text(
                    text = stringResource(R.string.calendar_events_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                )
            }
            items(
                events,
                key = { "event-${it.id}-${it.date?.toEpochDay() ?: -1}" },
                contentType = { "event" },
            ) { event ->
                EventCard(event)
            }
        }
    }
}

@Composable
private fun EventCard(event: com.schooltoday.app.model.CalendarEvent) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(56.dp),
            ) {
                Text(
                    text = event.date?.format(EventDayFormat) ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = event.date?.format(EventMonthFormat).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = event.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    event.time?.takeIf { it.isNotBlank() },
                    event.meetingName?.takeIf { it.isNotBlank() && it != event.name },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!event.notes.isNullOrBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    StatusChip(
                        text = stringResource(eventTypeLabel(event.type)),
                        tone = eventTypeTone(event.type),
                    )
                    if (event.hasVideoConference) {
                        StatusChip(
                            text = stringResource(R.string.calendar_event_online),
                            tone = ChipTone.Info,
                        )
                    }
                }
            }
        }
    }
}

private fun eventTypeLabel(type: com.schooltoday.app.model.CalendarEventType): Int =
    when (type) {
        com.schooltoday.app.model.CalendarEventType.Birthday -> R.string.calendar_event_birthday
        com.schooltoday.app.model.CalendarEventType.News -> R.string.calendar_event_news
        com.schooltoday.app.model.CalendarEventType.OwnMeeting -> R.string.calendar_event_own_meeting
        com.schooltoday.app.model.CalendarEventType.Meeting -> R.string.calendar_event_meeting
        com.schooltoday.app.model.CalendarEventType.Other -> R.string.calendar_event_other
    }

private fun eventTypeTone(type: com.schooltoday.app.model.CalendarEventType): ChipTone =
    when (type) {
        com.schooltoday.app.model.CalendarEventType.Birthday -> ChipTone.Warning
        com.schooltoday.app.model.CalendarEventType.News -> ChipTone.Info
        com.schooltoday.app.model.CalendarEventType.OwnMeeting -> ChipTone.Success
        com.schooltoday.app.model.CalendarEventType.Meeting -> ChipTone.Info
        com.schooltoday.app.model.CalendarEventType.Other -> ChipTone.Neutral
    }

@Composable
private fun LessonCard(lesson: Lesson) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(52.dp),
            ) {
                Text(
                    text = lesson.timeStart,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = lesson.timeEnd,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                    ),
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
                lesson.homeworkDue?.takeIf { it.isNotBlank() }?.let { due ->
                    Text(
                        text = stringResource(R.string.homework_due_today, due),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.xs),
                    )
                }
                lesson.homework?.takeIf { it.isNotBlank() }?.let { assigned ->
                    Text(
                        text = stringResource(R.string.homework_assigned_next, assigned),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.xs),
                    )
                }
            }
        }
    }
}
