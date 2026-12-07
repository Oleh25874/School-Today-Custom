package com.schooltoday.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.export.ExportRow
import com.schooltoday.app.data.export.ReportExporter
import com.schooltoday.app.model.MarkBucket
import com.schooltoday.app.model.MarkBucketCount
import com.schooltoday.app.model.SubjectProgress
import com.schooltoday.app.model.bucketOfAverage
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.ExportFormatDialog
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.MarkTone
import com.schooltoday.app.ui.components.PeriodSelector
import com.schooltoday.app.ui.components.markToneContentColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.util.ukPlural
import com.schooltoday.app.ui.viewmodel.ProgressViewModel
import java.util.Locale

/** Максимальна оцінка в українській 12-бальній шкалі — для шкали смужок. */
private const val MAX_MARK = 12.0

/**
 * «Успішність»: середній бал за семестр, розподіл оцінок і відвідуваність
 * по кожному предмету. Дані — ті самі, що в щоденнику (`GetPupilProgress`).
 */
@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSubjectClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    val context = LocalContext.current
    var showExportDialog by remember { mutableStateOf(false) }
    var onlyBorderline by remember { mutableStateOf(false) }

    val borderlineCount = remember(state.subjects) {
        state.subjects.count { it.borderline != null }
    }
    val visibleSubjects = remember(state.subjects, onlyBorderline) {
        if (onlyBorderline) state.subjects.filter { it.borderline != null } else state.subjects
    }

    if (showExportDialog) {
        val periodName = state.periods.firstOrNull { it.id == state.selectedPeriodId }?.name.orEmpty()
        ExportFormatDialog(
            onSelect = { format ->
                showExportDialog = false
                ReportExporter.exportAndShare(
                    context = context,
                    format = format,
                    title = context.getString(R.string.study_progress),
                    subtitle = periodName,
                    summaryLabel = if (state.hideAverage) {
                        ""
                    } else {
                        "${context.getString(R.string.progress_average_weighted)}: ${state.averageLabel}"
                    },
                    rows = state.subjects.map { s ->
                        ExportRow(
                            subject = s.subject,
                            value = s.averageLabel.ifBlank { "—" },
                            secondary = s.attendanceLabel.takeIf { it.isNotBlank() }
                                ?.let { context.getString(R.string.progress_attendance_value, it) }
                                .orEmpty(),
                        )
                    },
                )
            },
            onDismiss = { showExportDialog = false },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = stringResource(R.string.study_progress),
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            if (state.subjects.isNotEmpty()) {
                IconButton(onClick = { showExportDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.IosShare,
                        contentDescription = stringResource(R.string.progress_export),
                    )
                }
            }
        }

        when {
            state.isInitialLoading -> LoadingState()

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
                item(key = "progress-period", contentType = "progress-period") {
                    PeriodSelector(
                        periods = state.periods,
                        selectedId = state.selectedPeriodId,
                        onSelect = viewModel::selectPeriod,
                    )
                }

                item(key = "progress-summary", contentType = "progress-summary") {
                    if (state.subjects.isNotEmpty()) {
                        SummaryCard(
                            averageLabel = state.averageLabel,
                            marksCount = state.marksCount,
                            missedCount = state.missedCount,
                            attendance = state.attendance,
                            hideAverage = state.hideAverage,
                            isAccumulating = state.isAccumulating,
                        )
                    }
                }

                if (state.buckets.isNotEmpty()) {
                    item(key = "progress-distribution", contentType = "progress-distribution") {
                        DistributionCard(buckets = state.buckets)
                    }
                }

                if (state.subjects.isEmpty()) {
                    item(key = "progress-empty", contentType = "progress-empty") {
                        EmptyProgress()
                    }
                } else {
                    if (borderlineCount > 0) {
                        item(key = "progress-borderline-filter", contentType = "filter") {
                            FilterChip(
                                selected = onlyBorderline,
                                onClick = { onlyBorderline = !onlyBorderline },
                                label = {
                                    Text(stringResource(R.string.progress_filter_borderline, borderlineCount))
                                },
                            )
                        }
                    }
                    items(visibleSubjects, key = { it.id }) { subject ->
                        SubjectProgressCard(subject) {
                            onSubjectClick(subject.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    averageLabel: String,
    marksCount: Int,
    missedCount: Int,
    attendance: Double?,
    hideAverage: Boolean,
    isAccumulating: Boolean,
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
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(
                    if (isAccumulating) R.string.progress_average_accumulated
                    else R.string.progress_average_weighted,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (hideAverage) "—" else averageLabel,
                    style = MaterialTheme.typography.displayMedium,
                )
                if (hideAverage) {
                    Text(
                        text = stringResource(R.string.progress_average_hidden),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = Spacing.sm, bottom = AppSpacing.xs),
                    )
                }
            }
            Text(
                text = listOfNotNull(
                    "$marksCount " + ukPlural(
                        marksCount,
                        stringResource(R.string.marks_one),
                        stringResource(R.string.marks_few),
                        stringResource(R.string.marks_many),
                    ),
                    "$missedCount " + ukPlural(
                        missedCount,
                        stringResource(R.string.missed_one),
                        stringResource(R.string.missed_few),
                        stringResource(R.string.missed_many),
                    ),
                    attendance?.let {
                        stringResource(
                            R.string.progress_attendance_value,
                            String.format(Locale.forLanguageTag("uk"), "%.0f%%", it * 100),
                        )
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Розподіл оцінок за групами якості: смужка й підпис під нею. */
@Composable
private fun DistributionCard(buckets: List<MarkBucketCount>) {
    val total = buckets.sumOf { it.count }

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
            Text(
                text = stringResource(R.string.progress_distribution),
                style = MaterialTheme.typography.titleMedium,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                buckets.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(item.count.toFloat().coerceAtLeast(0.01f))
                            .fillMaxSize()
                            .background(bucketColor(item.bucket)),
                    )
                }
            }

            buckets.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(AppSpacing.sm)
                            .clip(CircleShape)
                            .background(bucketColor(item.bucket)),
                    )
                    Text(
                        text = stringResource(bucketLabel(item.bucket)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = item.count.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectProgressCard(subject: SubjectProgress, onClick: () -> Unit) {
    val isBorderline = subject.borderline != null
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = if (isBorderline) {
            BorderStroke(AppSize.borderWidth, LocalWarningColor.current.copy(alpha = 0.55f))
        } else {
            null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = subject.subject,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                subject.trend14d?.let { delta ->
                    val isUp = delta > 0
                    val arrow = if (isUp) "↑" else "↓"
                    val sign = if (isUp) "+" else ""
                    val color = if (isUp) LocalSuccessColor.current else MaterialTheme.colorScheme.error
                    Text(
                        text = "$arrow $sign${String.format(Locale.forLanguageTag("uk"), "%.1f", delta)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = subject.averageLabel.ifBlank { "—" },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                    )
                }
                Text(
                    text = "›",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            subject.borderline?.let { hint ->
                Surface(
                    shape = RoundedCornerShape(AppRadius.badge),
                    color = LocalWarningColor.current.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = stringResource(
                            R.string.progress_borderline_badge,
                            hint.targetGrade,
                            hint.neededCount,
                            hint.neededMark,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalWarningColor.current,
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                    )
                }
            }

            val average = subject.average
            if (average != null) {
                LinearProgressIndicator(
                    progress = { (average / MAX_MARK).coerceIn(0.0, 1.0).toFloat() },
                    color = bucketColor(bucketOfAverage(average)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                )
            }

            Text(
                text = listOfNotNull(
                    "${subject.marksCount} " + ukPlural(
                        subject.marksCount,
                        stringResource(R.string.marks_one),
                        stringResource(R.string.marks_few),
                        stringResource(R.string.marks_many),
                    ),
                    "${subject.missedCount} " + ukPlural(
                        subject.missedCount,
                        stringResource(R.string.missed_one),
                        stringResource(R.string.missed_few),
                        stringResource(R.string.missed_many),
                    ),
                    subject.attendanceLabel.takeIf { it.isNotBlank() }
                        ?.let { stringResource(R.string.progress_attendance_value, it) },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyProgress() {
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
                imageVector = Icons.Outlined.Insights,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.progress_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.progress_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun bucketColor(bucket: MarkBucket): Color = markToneContentColor(
    when (bucket) {
        MarkBucket.Excellent -> MarkTone.Excellent
        MarkBucket.Good -> MarkTone.Good
        MarkBucket.Fair -> MarkTone.Fair
        MarkBucket.Low -> MarkTone.Low
        MarkBucket.Other -> MarkTone.Missing
    },
)

private fun bucketLabel(bucket: MarkBucket): Int = when (bucket) {
    MarkBucket.Excellent -> R.string.progress_bucket_excellent
    MarkBucket.Good -> R.string.progress_bucket_good
    MarkBucket.Fair -> R.string.progress_bucket_fair
    MarkBucket.Low -> R.string.progress_bucket_low
    MarkBucket.Other -> R.string.progress_bucket_other
}
