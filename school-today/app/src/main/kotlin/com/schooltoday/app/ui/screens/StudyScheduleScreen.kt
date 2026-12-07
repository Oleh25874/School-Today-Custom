package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.StudyScheduleViewModel

/**
 * «Розклад Насті» з розділу «Навчання»: той самий тижневий розклад, що й у
 * вкладці «Календар», але без подій календаря — лише уроки з акаунта.
 * Якщо сесії немає, екран пропонує увійти й перезавантажується сам.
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
        DetailTopBar(
            title = scheduleConfig.title,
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
                    TextButton(onClick = { viewModel.navigateWeek(-1) }) {
                        Text(text = "‹")
                    }
                    Text(
                        text = state.days.first().date.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = { viewModel.navigateWeek(1) }) {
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
                // Календарні події тут навмисно не показуємо: екран бере лише розклад.
                events = emptyList(),
            )
        }
    }
}
