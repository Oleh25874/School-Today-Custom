package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.data.DataError
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.StudyScheduleViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ScheduleUkLocale = Locale.forLanguageTag("uk")
private val ScheduleDayMonthFmt = DateTimeFormatter.ofPattern("d MMM", ScheduleUkLocale)

private fun formatWeekRange(start: LocalDate, end: LocalDate): String =
    if (start.month == end.month) {
        "${start.dayOfMonth} – ${end.format(ScheduleDayMonthFmt)}"
    } else {
        "${start.format(ScheduleDayMonthFmt)} – ${end.format(ScheduleDayMonthFmt)}"
    }

/**
 * «Розклад Насті»: ізольований тижневий розклад другого акаунта.
 */
@Composable
fun StudyScheduleScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StudyScheduleViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    val app = LocalContext.current.applicationContext as SchoolTodayApplication
    val scheduleConfig by app.container.secondScheduleStore.config.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = scheduleConfig.title,
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::today) {
                Text(stringResource(R.string.today))
            }
            IconButton(onClick = viewModel::load) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                )
            }
        }

        Column(
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = AppSpacing.xs,
            ),
        ) {
            if (state.days.isNotEmpty()) {
                val rangeLabel = remember(state.days) {
                    formatWeekRange(state.days.first().date, state.days.last().date)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { viewModel.navigateWeek(-1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.schedule_prev_week),
                        )
                    }
                    Text(
                        text = rangeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { viewModel.navigateWeek(1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.schedule_next_week),
                        )
                    }
                }
                WeekStrip(
                    week = state.days,
                    selectedIndex = state.selectedIndex.coerceIn(0, state.days.lastIndex),
                    onSelect = viewModel::selectDay,
                )
            }
        }

        Spacer(Modifier.height(AppSpacing.md))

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
                events = emptyList(),
            )
        }
    }
}
