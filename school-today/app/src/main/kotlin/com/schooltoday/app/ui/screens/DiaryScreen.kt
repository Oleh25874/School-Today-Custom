package com.schooltoday.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.data.repository.FakeRepository
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.Period
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.components.MarkTone
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.components.markToneOf
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.util.ukPlural
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var period by rememberSaveable { mutableStateOf(Period.FirstSemester) }
    var expandedId by rememberSaveable { mutableStateOf(-1) }

    val visible = FakeRepository.diaries
        .map { diary -> diary.copy(marks = diary.marks.filter { inPeriod(it.date, period) }) }
        .filter { it.marks.isNotEmpty() }

    val allMarks = visible.flatMap { it.marks }.mapNotNull { it.value.toIntOrNull() }
    val average = if (allMarks.isEmpty()) 0.0 else allMarks.average()
    val missed = visible.sumOf { it.missedLessons }

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.study_diary),
            onBack = onBack,
        )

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
                ScreenHeader(
                    title = stringResource(R.string.tab_study),
                    subtitle = stringResource(R.string.diary_subtitle),
                )
            }

            item {
                PeriodSelector(
                    selected = period,
                    onSelect = { period = it },
                )
            }

            item {
                SummaryCard(
                    average = String.format(Locale.forLanguageTag("uk"), "%.1f", average),
                    marksCount = allMarks.size,
                    missedCount = missed,
                )
            }

            if (visible.isEmpty()) {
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
                items(visible, key = { it.id }) { diary ->
                    SubjectCard(
                        diary = diary,
                        expanded = expandedId == diary.id,
                        onToggle = {
                            expandedId = if (expandedId == diary.id) -1 else diary.id
                        },
                    )
                }
            }
        }
    }
}

private fun inPeriod(date: LocalDate, period: Period): Boolean {
    val year = LocalDate.now().year
    return when (period) {
        Period.FirstSemester -> !date.isBefore(LocalDate.of(year, 9, 1)) &&
            !date.isAfter(LocalDate.of(year, 12, 31))

        Period.SecondSemester -> !date.isBefore(LocalDate.of(year, 1, 1)) &&
            !date.isAfter(LocalDate.of(year, 5, 31))

        Period.Year -> true
    }
}

@Composable
private fun PeriodSelector(
    selected: Period,
    onSelect: (Period) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Period.entries.forEach { period ->
            FilterChip(
                selected = period == selected,
                onClick = { onSelect(period) },
                label = {
                    Text(
                        text = period.title,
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
    val numeric = diary.marks.mapNotNull { it.value.toIntOrNull() }
    val average = if (numeric.isEmpty()) "—" else {
        String.format(Locale.forLanguageTag("uk"), "%.1f", numeric.average())
    }
    val averageTone = if (numeric.isEmpty()) {
        MarkTone.Missing
    } else {
        markToneOf(numeric.average().roundToInt().toString())
    }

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
                    Text(
                        text = diary.teacher,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (diary.missedLessons > 0) {
                    StatusChip(
                        text = diary.missedLessons.toString(),
                        tone = ChipTone.Warning,
                    )
                }
                MarkBadge(value = average, tone = averageTone)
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

private val MarkDateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("uk"))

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
            Text(
                text = mark.type.title,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (mark.topic != null) {
                Text(
                    text = mark.topic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = mark.date.format(MarkDateFormat),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
