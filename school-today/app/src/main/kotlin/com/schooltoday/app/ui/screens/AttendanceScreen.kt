package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import com.schooltoday.app.model.AttendanceDay
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.PeriodSelector
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.util.ukPlural
import com.schooltoday.app.ui.viewmodel.AttendanceViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AttendanceDateFormat = DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("uk"))

/**
 * «Відвідуваність»: щоденна присутність за семестр, пропуски й причини.
 * Дані — `api/PupilPresence2/GetPupilPresenceView`.
 */
@Composable
fun AttendanceScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AttendanceViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.attendance_title),
            onBack = onBack,
        )

        when {
            state.isLoading -> LoadingState()

            error == DataError.Unauthorized -> LoadErrorCard(
                error = error,
                onRetry = onSignIn,
                actionLabel = stringResource(R.string.action_sign_in),
                modifier = Modifier
                    .padding(horizontal = Spacing.screenHorizontal)
                    .padding(top = Spacing.md),
            )

            error != null && state.days.isEmpty() -> LoadErrorCard(
                error = error,
                onRetry = viewModel::load,
                modifier = Modifier
                    .padding(horizontal = Spacing.screenHorizontal)
                    .padding(top = Spacing.md),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Spacing.screenBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                item(key = "attendance-period", contentType = "attendance-period") {
                    PeriodSelector(
                        periods = state.periods,
                        selectedId = state.selectedPeriodId,
                        onSelect = viewModel::selectPeriod,
                    )
                }

                item(key = "attendance-summary", contentType = "attendance-summary") {
                    AttendanceSummary(
                        present = state.presentCount,
                        absent = state.absentCount,
                        percent = state.presencePercent,
                    )
                }

                if (state.days.isEmpty()) {
                    item(key = "attendance-empty", contentType = "attendance-empty") {
                        EmptyAttendance()
                    }
                } else {
                    items(state.days, key = { it.date.toString() }) { day ->
                        AttendanceDayCard(day)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceSummary(
    present: Int,
    absent: Int,
    percent: Int?,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.attendance_presence_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = percent?.let { "$it%" } ?: "—",
                    style = MaterialTheme.typography.displayMedium,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                AttendanceStat(
                    text = stringResource(
                        R.string.attendance_present_count,
                        present,
                        ukPlural(
                            present,
                            stringResource(R.string.attendance_day_one),
                            stringResource(R.string.attendance_day_few),
                            stringResource(R.string.attendance_day_many),
                        ),
                    ),
                    color = LocalSuccessColor.current,
                )
                AttendanceStat(
                    text = stringResource(
                        R.string.attendance_absent_count,
                        absent,
                        ukPlural(
                            absent,
                            stringResource(R.string.attendance_day_one),
                            stringResource(R.string.attendance_day_few),
                            stringResource(R.string.attendance_day_many),
                        ),
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AttendanceStat(text: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.18f),
            contentColor = color,
            modifier = Modifier.size(AppSpacing.sm),
        ) {}
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun AttendanceDayCard(day: AttendanceDay) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = day.date.format(AttendanceDateFormat),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = listOfNotNull(
                    day.absenceType,
                    day.comment,
                    day.attendanceTimes.takeIf { it.isNotEmpty() }?.joinToString(", "),
                ).joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (day.isPresent) {
                StatusChip(
                    text = stringResource(R.string.attendance_present),
                    tone = ChipTone.Success,
                )
            } else {
                StatusChip(
                    text = stringResource(R.string.attendance_absent),
                    tone = ChipTone.Danger,
                )
            }
        }
    }
}

@Composable
private fun EmptyAttendance() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.EventBusy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.attendance_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.attendance_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
