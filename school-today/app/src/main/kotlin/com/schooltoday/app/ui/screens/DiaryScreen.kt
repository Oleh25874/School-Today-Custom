package com.schooltoday.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.components.MarkTone
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.components.markToneOf
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.util.ukPlural
import com.schooltoday.app.ui.viewmodel.DiaryViewModel
import com.schooltoday.app.ui.viewmodel.averageToneValue
import java.util.Locale

@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.study_diary),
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

            error != null && state.subjects.isEmpty() -> LoadErrorCard(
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
                item {
                    ScreenHeader(
                        title = stringResource(R.string.tab_study),
                        subtitle = stringResource(R.string.diary_subtitle),
                    )
                }

                item {
                    PeriodSelector(
                        periods = state.periods,
                        selectedId = state.selectedPeriodId,
                        onSelect = viewModel::selectPeriod,
                    )
                }

                item {
                    SummaryCard(
                        average = state.averageLabel,
                        marksCount = state.marksCount,
                        missedCount = state.missedCount,
                    )
                }

                if (state.subjects.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.sm),
                        ) {
                            Column(
                                modifier = Modifier.padding(Spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.diary_period_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.diary_period_empty_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(state.subjects, key = { it.id }) { diary ->
                        SubjectCard(
                            diary = diary,
                            expanded = state.expandedId == diary.id,
                            onToggle = { viewModel.toggleSubject(diary.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSelector(
    periods: List<StudyPeriod>,
    selectedId: Int?,
    onSelect: (Int) -> Unit,
) {
    if (periods.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        periods.forEach { period ->
            FilterChip(
                selected = period.id == selectedId,
                onClick = { onSelect(period.id) },
                label = {
                    Text(
                        text = period.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun SummaryCard(
    average: String,
    marksCount: Int,
    missedCount: Int,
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
            .padding(vertical = Spacing.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Metric(
                value = average,
                label = stringResource(R.string.diary_average),
            )
            Metric(
                value = marksCount.toString(),
                label = ukPlural(
                    marksCount,
                    stringResource(R.string.marks_one),
                    stringResource(R.string.marks_few),
                    stringResource(R.string.marks_many),
                ),
            )
            Metric(
                value = missedCount.toString(),
                label = ukPlural(
                    missedCount,
                    stringResource(R.string.missed_one),
                    stringResource(R.string.missed_few),
                    stringResource(R.string.missed_many),
                ),
            )
        }
    }
}

@Composable
private fun Metric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.headlineMedium)
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SubjectCard(
    diary: DisciplineDiary,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val averageValue = diary.averageToneValue()
    val averageTone = if (averageValue == null) MarkTone.Missing else markToneOf(averageValue)
    // Середній бал показуємо так, як його порахував сервер, інакше рахуємо самі.
    val averageLabel = diary.averageMark?.takeIf { it.isNotBlank() }
        ?: averageValue?.let { String.format(Locale.forLanguageTag("uk"), "%.1f", diary.numericMarks.average()) }
        ?: "—"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = diary.subject,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!diary.teacher.isNullOrBlank()) {
                        Text(
                            text = diary.teacher.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (diary.missedLessons > 0) {
                    StatusChip(
                        text = ukPlural(
                            diary.missedLessons,
                            stringResource(R.string.missed_one),
                            stringResource(R.string.missed_few),
                            stringResource(R.string.missed_many),
                        ),
                        tone = ChipTone.Warning,
                    )
                }
                MarkBadge(value = averageLabel, tone = averageTone)
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.padding(top = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                diary.marks.forEach { mark ->
                    MarkBadge(value = mark.value)
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = Spacing.md),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    diary.marks.forEach { mark ->
                        MarkRow(mark)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkRow(mark: MarkEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        MarkBadge(value = mark.value)
        Column(modifier = Modifier.weight(1f)) {
            mark.type?.let { type ->
                Text(
                    text = type,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            mark.topic?.let { topic ->
                Text(
                    text = topic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
