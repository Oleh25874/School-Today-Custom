package com.schooltoday.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.calculateGradePushHint
import com.schooltoday.app.model.simulateAverage
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ProgressViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

/** «25 вересня 2026» — дата виставлення оцінки. */
private val MarkDateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("uk"))

/**
 * Акцентний колір типу роботи: тематична — кораловий, контрольна —
 * бурштиновий, самостійна/поточна — бірюзовий (успіх), решта — основний.
 */
@Composable
private fun markTypeAccent(type: String?) = when {
    type == null -> MaterialTheme.colorScheme.primary
    type.contains("тематичн", ignoreCase = true) -> MaterialTheme.colorScheme.error
    type.contains("контрольн", ignoreCase = true) -> LocalWarningColor.current
    type.contains("самостійн", ignoreCase = true) ||
        type.contains("поточн", ignoreCase = true) -> LocalSuccessColor.current
    else -> MaterialTheme.colorScheme.primary
}

/**
 * Оцінки одного предмета: картка з бейджем, датою, типом роботи і темою
 * уроку — як в оригінальному клієнті, але в темній стилістиці School Today.
 * Вгорі — фільтр «Тип оцінки», що формується з типів цього предмета.
 */
@Composable
fun SubjectGradesScreen(
    subjectId: Int,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    var showSimulator by remember { mutableStateOf(false) }

    // При вході на екран (або зміні предмета) оновлюємо вибраний предмет у ViewModel.
    LaunchedEffect(subjectId) {
        viewModel.selectSubject(subjectId)
    }

    val marks = remember(state.selectedSubjectMarks, state.selectedMarkType) {
        val selected = state.selectedMarkType
        if (selected == null) state.selectedSubjectMarks
        else state.selectedSubjectMarks.filter { it.type == selected }
    }
    val numericMarks = remember(state.selectedSubjectMarks) {
        state.selectedSubjectMarks.mapNotNull { it.value.trim().toIntOrNull() }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = state.selectedSubjectName.ifBlank { stringResource(R.string.study_progress) },
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            if (numericMarks.isNotEmpty()) {
                TextButton(onClick = { showSimulator = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Calculate,
                        contentDescription = null,
                        modifier = Modifier.padding(end = AppSpacing.xs),
                    )
                    Text(stringResource(R.string.simulator_open))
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

            error != null && state.selectedSubjectMarks.isEmpty() -> LoadErrorCard(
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
                if (numericMarks.size >= 2) {
                    item(key = "grades-trend-chart", contentType = "grades-trend-chart") {
                        GradeTrendChartCard(marks = state.selectedSubjectMarks)
                    }
                }

                if (state.selectedSubjectMarkTypes.isNotEmpty()) {
                    item(key = "grades-filter", contentType = "grades-filter") {
                        MarkTypeFilter(
                            options = state.selectedSubjectMarkTypes,
                            selected = state.selectedMarkType,
                            onSelect = viewModel::selectMarkType,
                        )
                    }
                }

                if (marks.isEmpty()) {
                    item(key = "grades-empty", contentType = "grades-empty") {
                        Text(
                            text = stringResource(R.string.progress_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = Spacing.lg),
                        )
                    }
                } else {
                    items(marks, key = { it.id }) { mark ->
                        GradeCard(mark)
                    }
                }
            }
        }
    }

    if (showSimulator) {
        GradeSimulatorSheet(
            numericMarks = numericMarks,
            onDismiss = { showSimulator = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GradeSimulatorSheet(
    numericMarks: List<Int>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var addedMarks by remember { mutableStateOf<List<Int>>(emptyList()) }

    val currentAvg = remember(numericMarks) { numericMarks.average() }
    val simulatedAvg = remember(numericMarks, addedMarks) {
        simulateAverage(numericMarks, addedMarks) ?: currentAvg
    }
    val pushHint = remember(numericMarks, addedMarks) {
        calculateGradePushHint(numericMarks + addedMarks)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenHorizontal)
                .padding(bottom = AppSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.simulator_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            val spec = LocalAppDesignSpec.current
            AppCard(
                contentPadding = PaddingValues(AppSpacing.lg),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.simulator_current_avg,
                            String.format(Locale.forLanguageTag("uk"), "%.2f", currentAvg),
                        ),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val delta = simulatedAvg - currentAvg
                    val deltaStr = if (addedMarks.isEmpty()) {
                        ""
                    } else {
                        val sign = if (delta >= 0) "+" else ""
                        " ($sign${String.format(Locale.forLanguageTag("uk"), "%.2f", delta)})"
                    }
                    Text(
                        text = stringResource(
                            R.string.simulator_predicted_avg,
                            String.format(Locale.forLanguageTag("uk"), "%.2f", simulatedAvg) + deltaStr,
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = if (delta > 0.005) LocalSuccessColor.current else MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(spec.controlRadius),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (pushHint != null) {
                        stringResource(
                            R.string.simulator_push_hint,
                            pushHint.targetGrade,
                            pushHint.neededCount,
                            pushHint.neededMark,
                        )
                    } else {
                        stringResource(R.string.simulator_already_max)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(AppSpacing.md),
                )
            }

            Text(
                text = stringResource(R.string.simulator_add_marks),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                (12 downTo 1).forEach { mark ->
                    FilterChip(
                        selected = false,
                        enabled = addedMarks.size < 10,
                        onClick = {
                            if (addedMarks.size < 10) {
                                addedMarks = addedMarks + mark
                            }
                        },
                        label = { Text("+$mark") },
                    )
                }
            }

            if (addedMarks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        addedMarks.forEachIndexed { idx, mark ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    addedMarks = addedMarks.filterIndexed { i, _ -> i != idx }
                                },
                                label = { Text(mark.toString()) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = null,
                                    )
                                },
                            )
                        }
                    }
                    OutlinedButton(onClick = { addedMarks = emptyList() }) {
                        Text(stringResource(R.string.simulator_reset))
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.sm))
        }
    }
}

/** Випадаючий селектор «Тип оцінки» зі значенням за замовчуванням «Всі». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarkTypeFilter(
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = selected ?: stringResource(R.string.filter_all)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.grades_filter_type)) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                )
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filter_all)) },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }

}

@Composable
private fun GradeCard(mark: MarkEntry) {
    val accent = markTypeAccent(mark.type)
    val spec = LocalAppDesignSpec.current

    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                // Бейдж оцінки в заокругленому контурі кольору типу роботи.
                Surface(
                    shape = RoundedCornerShape(spec.badgeRadius),
                    color = accent.copy(alpha = 0.12f),
                    contentColor = accent,
                    border = BorderStroke(AppSize.borderWidth, accent.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = mark.value.ifBlank { "—" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                        ),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                    )
                }

                // Дата виставлення оцінки — під нею йде блок теми.
                mark.date?.let { date ->
                    Text(
                        text = date.format(MarkDateFormat),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                } ?: Spacer(modifier = Modifier.weight(1f))

                // Тип роботи праворуч у верхньому рядку — своїм акцентним кольором.
                // Дата й тип ділять рядок порівну: на вузьких екранах обидва
                // переносяться на новий рядок, а не обрізаються й не насідають.
                if (!mark.type.isNullOrBlank()) {
                    Text(
                        text = mark.type.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Тема уроку/роботи — повний текст, без обрізання.
            if (!mark.topic.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.subject_topic, mark.topic.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!mark.comment.isNullOrBlank()) {
                Text(
                    text = mark.comment.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

}

/** Графік динаміки числових оцінок предмета за 12-бальною шкалою. */
@Composable
private fun GradeTrendChartCard(
    marks: List<MarkEntry>,
    modifier: Modifier = Modifier,
) {
    val points = remember(marks) {
        marks.mapNotNull { entry ->
            val num = entry.value.trim().toIntOrNull()?.coerceIn(1, 12) ?: return@mapNotNull null
            (entry.date ?: java.time.LocalDate.MIN) to num
        }.sortedBy { it.first }.takeLast(14).map { it.second }
    }
    if (points.size < 2) return

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val fillTop = lineColor.copy(alpha = 0.24f)
    val fillBottom = lineColor.copy(alpha = 0.0f)

    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.grades_trend_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.grades_trend_subtitle, points.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
            ) {
                val padX = 12.dp.toPx()
                val padY = 10.dp.toPx()
                val chartW = (size.width - padX * 2).coerceAtLeast(1f)
                val chartH = (size.height - padY * 2).coerceAtLeast(1f)

                // Горизонтальні лінії-орієнтири (4, 7, 10, 12)
                listOf(4, 7, 10, 12).forEach { ref ->
                    val y = padY + chartH * (1f - (ref - 1f) / 11f)
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val stepX = chartW / (points.size - 1).coerceAtLeast(1)
                val coords = points.mapIndexed { idx, value ->
                    val x = padX + stepX * idx
                    val y = padY + chartH * (1f - (value - 1f) / 11f)
                    Offset(x, y)
                }

                val fillPath = Path().apply {
                    moveTo(coords.first().x, size.height - padY)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, size.height - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(fillTop, fillBottom),
                        startY = padY,
                        endY = size.height - padY,
                    ),
                )

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    coords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )

                coords.forEach { pt ->
                    drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                }
            }
        }
    }
}
