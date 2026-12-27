package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.schooltoday.app.R
import com.schooltoday.app.model.AnnualGoalStatus
import com.schooltoday.app.model.GoalImpossibleReason
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.calculateAnnualForecast
import com.schooltoday.app.model.calculateAnnualGoal
import com.schooltoday.app.model.calculateGradePushHint
import com.schooltoday.app.model.calculateSemesterForecast
import com.schooltoday.app.model.extractThematicMarks
import com.schooltoday.app.model.simulateAverage
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.Spacing
import java.util.Locale

private enum class SimulatorMode {
    ThematicAndAnnual,
    CurrentMarks,
}

@Immutable
private data class SimThematicItem(
    val id: Int,
    val value: Int,
    val isSimulated: Boolean,
)

private val UkLocale: Locale = Locale.forLanguageTag("uk")
private const val MAX_THEMATIC_ITEMS = 20
private const val MAX_CURRENT_ADDED = 10

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeSimulatorSheet(
    subjectName: String,
    allMarks: List<MarkEntry>,
    numericMarks: List<Int>,
    firstSemesterFromReport: Int?,
    evaluationSource: String?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(SimulatorMode.ThematicAndAnnual) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenHorizontal)
                .padding(bottom = AppSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.simulator_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (subjectName.isNotBlank()) {
                    Text(
                        text = subjectName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                FilterChip(
                    selected = mode == SimulatorMode.ThematicAndAnnual,
                    onClick = { mode = SimulatorMode.ThematicAndAnnual },
                    label = { Text(stringResource(R.string.simulator_mode_thematic)) },
                )
                FilterChip(
                    selected = mode == SimulatorMode.CurrentMarks,
                    onClick = { mode = SimulatorMode.CurrentMarks },
                    label = { Text(stringResource(R.string.simulator_mode_current)) },
                )
            }

            when (mode) {
                SimulatorMode.ThematicAndAnnual -> ThematicAndAnnualContent(
                    allMarks = allMarks,
                    firstSemesterFromReport = firstSemesterFromReport,
                    evaluationSource = evaluationSource,
                )
                SimulatorMode.CurrentMarks -> CurrentMarksSimulatorContent(
                    numericMarks = numericMarks,
                )
            }

            Spacer(modifier = Modifier.height(AppSpacing.sm))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThematicAndAnnualContent(
    allMarks: List<MarkEntry>,
    firstSemesterFromReport: Int?,
    evaluationSource: String?,
) {
    val spec = LocalAppDesignSpec.current
    val initialThematics = remember(allMarks) {
        extractThematicMarks(allMarks).mapIndexed { idx, value ->
            SimThematicItem(id = idx + 1, value = value, isSimulated = false)
        }
    }

    var thematicItems by remember(initialThematics) { mutableStateOf(initialThematics) }
    var nextId by remember(initialThematics) { mutableIntStateOf(initialThematics.size + 1) }
    var editingItemId by remember { mutableStateOf<Int?>(null) }

    var firstSemester by remember(firstSemesterFromReport) { mutableStateOf(firstSemesterFromReport) }
    val isManualSem1 = firstSemester != firstSemesterFromReport

    val thematicValues = remember(thematicItems) { thematicItems.map { it.value } }
    val sem2Forecast = remember(thematicValues) { calculateSemesterForecast(thematicValues) }
    val annualForecast = remember(firstSemester, sem2Forecast) {
        val sem1 = firstSemester
        val sem2 = sem2Forecast?.roundedGrade
        if (sem1 != null && sem2 != null) calculateAnnualForecast(sem1, sem2) else null
    }

    var targetAnnual by remember(annualForecast?.roundedGrade) {
        mutableIntStateOf((annualForecast?.roundedGrade ?: 10).coerceIn(7, 12))
    }
    val goalResult = remember(firstSemester, thematicValues, targetAnnual) {
        calculateAnnualGoal(
            firstSemester = firstSemester,
            currentThematicMarks = thematicValues,
            targetAnnualGrade = targetAnnual,
        )
    }

    // 1. Головна картка прогнозів: II семестр та Річна
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.simulator_semester2_forecast),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    MarkBadge(
                        value = sem2Forecast?.roundedGrade?.toString() ?: "—",
                    )
                    Text(
                        text = sem2Forecast?.let {
                            String.format(UkLocale, "%.2f", it.exactAverage)
                        } ?: "—",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.simulator_annual_forecast),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    MarkBadge(
                        value = annualForecast?.roundedGrade?.toString() ?: "—",
                    )
                    Column {
                        Text(
                            text = annualForecast?.let {
                                stringResource(
                                    R.string.simulator_exact_to_rounded,
                                    String.format(UkLocale, "%.2f", it.exactAverage),
                                    it.roundedGrade,
                                )
                            } ?: "—",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (firstSemester != null) {
                            Text(
                                text = stringResource(R.string.simulator_sem1_short, firstSemester ?: 0),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. Картка I семестру (підтягнуто з табеля або ручний ввід)
    AppCard(
        contentPadding = PaddingValues(AppSpacing.md),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.simulator_first_semester_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val subtitle = when {
                        !isManualSem1 && firstSemesterFromReport != null && !evaluationSource.isNullOrBlank() ->
                            stringResource(R.string.simulator_from_report_card_named, evaluationSource)
                        !isManualSem1 && firstSemesterFromReport != null ->
                            stringResource(R.string.simulator_from_report_card)
                        firstSemester != null ->
                            stringResource(R.string.simulator_manual_input)
                        else ->
                            stringResource(R.string.simulator_not_in_report_card)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    IconButton(
                        onClick = {
                            val current = firstSemester
                            firstSemester = when {
                                current == null -> 9
                                current > 1 -> current - 1
                                else -> 1
                            }
                        },
                        enabled = firstSemester == null || (firstSemester ?: 1) > 1,
                        modifier = Modifier.sizeIn(
                            minWidth = AppSize.minTouchTarget,
                            minHeight = AppSize.minTouchTarget,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Remove,
                            contentDescription = stringResource(R.string.simulator_decrease),
                        )
                    }

                    MarkBadge(
                        value = firstSemester?.toString() ?: "—",
                    )

                    IconButton(
                        onClick = {
                            val current = firstSemester
                            firstSemester = when {
                                current == null -> 10
                                current < 12 -> current + 1
                                else -> 12
                            }
                        },
                        enabled = firstSemester == null || (firstSemester ?: 12) < 12,
                        modifier = Modifier.sizeIn(
                            minWidth = AppSize.minTouchTarget,
                            minHeight = AppSize.minTouchTarget,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.simulator_increase),
                        )
                    }
                }
            }

            if (isManualSem1 && firstSemesterFromReport != null) {
                TextButton(
                    onClick = { firstSemester = firstSemesterFromReport },
                    contentPadding = PaddingValues(horizontal = AppSpacing.sm),
                ) {
                    Text(stringResource(R.string.simulator_restore_report_card))
                }
            }
        }
    }

    // 3. Тематичні оцінки (зі щоденника + додавання / редагування / видалення)
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.simulator_thematic_header, thematicItems.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (thematicItems != initialThematics) {
                TextButton(
                    onClick = {
                        thematicItems = initialThematics
                        editingItemId = null
                    },
                ) {
                    Text(stringResource(R.string.simulator_reset))
                }
            }
        }

        if (thematicItems.isEmpty()) {
            Text(
                text = stringResource(R.string.simulator_thematic_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                thematicItems.forEach { item ->
                    val isEditing = editingItemId == item.id
                    val label = if (item.isSimulated) "+${item.value}" else item.value.toString()
                    InputChip(
                        selected = isEditing || item.isSimulated,
                        onClick = {
                            editingItemId = if (isEditing) null else item.id
                        },
                        label = { Text(label) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    thematicItems = thematicItems.filterNot { it.id == item.id }
                                    if (editingItemId == item.id) editingItemId = null
                                },
                                modifier = Modifier.sizeIn(minWidth = AppSpacing.xl, minHeight = AppSpacing.xl),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.simulator_delete_mark),
                                )
                            }
                        },
                    )
                }
            }
        }

        val activeEditId = editingItemId
        if (activeEditId != null && thematicItems.any { it.id == activeEditId }) {
            Text(
                text = stringResource(R.string.simulator_thematic_edit_hint),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                val currentVal = thematicItems.firstOrNull { it.id == activeEditId }?.value
                (12 downTo 1).forEach { mark ->
                    FilterChip(
                        selected = currentVal == mark,
                        onClick = {
                            thematicItems = thematicItems.map {
                                if (it.id == activeEditId) it.copy(value = mark) else it
                            }
                            editingItemId = null
                        },
                        label = { Text(mark.toString()) },
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.simulator_thematic_add),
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
                        enabled = thematicItems.size < MAX_THEMATIC_ITEMS,
                        onClick = {
                            if (thematicItems.size < MAX_THEMATIC_ITEMS) {
                                val id = nextId++
                                thematicItems = thematicItems + SimThematicItem(
                                    id = id,
                                    value = mark,
                                    isSimulated = true,
                                )
                            }
                        },
                        label = { Text("+$mark") },
                    )
                }
            }
        }
    }

    // 4. Зворотний калькулятор «Ціль на річну»
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            Text(
                text = stringResource(R.string.simulator_goal_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                (7..12).forEach { goal ->
                    FilterChip(
                        selected = targetAnnual == goal,
                        onClick = { targetAnnual = goal },
                        label = { Text(goal.toString()) },
                    )
                }
            }

            val bannerColors = when (goalResult.status) {
                AnnualGoalStatus.AlreadyAchieved ->
                    LocalSuccessColor.current.copy(alpha = 0.16f) to LocalSuccessColor.current
                AnnualGoalStatus.Achievable ->
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) to
                        MaterialTheme.colorScheme.onPrimaryContainer
                AnnualGoalStatus.Impossible ->
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f) to
                        MaterialTheme.colorScheme.onErrorContainer
                AnnualGoalStatus.MissingFirstSemester ->
                    MaterialTheme.colorScheme.surfaceVariant to
                        MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                shape = RoundedCornerShape(spec.controlRadius),
                color = bannerColors.first,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    when (goalResult.status) {
                        AnnualGoalStatus.MissingFirstSemester -> {
                            Text(
                                text = stringResource(R.string.simulator_goal_need_sem1),
                                style = MaterialTheme.typography.bodyMedium,
                                color = bannerColors.second,
                            )
                        }
                        AnnualGoalStatus.AlreadyAchieved -> {
                            Text(
                                text = stringResource(R.string.simulator_goal_achieved),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = bannerColors.second,
                            )
                            goalResult.requiredSecondSemester?.let { reqSem2 ->
                                Text(
                                    text = stringResource(R.string.simulator_goal_need_sem2, reqSem2),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerColors.second,
                                )
                            }
                        }
                        AnnualGoalStatus.Achievable -> {
                            goalResult.requiredSecondSemester?.let { reqSem2 ->
                                Text(
                                    text = stringResource(R.string.simulator_goal_need_sem2, reqSem2),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerColors.second,
                                )
                            }
                            val neededMark = goalResult.neededThematicMark
                            if (neededMark != null) {
                                val text = if (goalResult.neededThematicCount <= 1) {
                                    stringResource(R.string.simulator_goal_need_one, neededMark)
                                } else {
                                    stringResource(
                                        R.string.simulator_goal_need_many,
                                        goalResult.neededThematicCount,
                                        neededMark,
                                    )
                                }
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bannerColors.second,
                                )
                            }
                        }
                        AnnualGoalStatus.Impossible -> {
                            val text = when (goalResult.impossibleReason) {
                                GoalImpossibleReason.SecondSemesterExceedsMax ->
                                    stringResource(
                                        R.string.simulator_goal_impossible_sem2,
                                        goalResult.maxPossibleAnnual ?: 12,
                                    )
                                GoalImpossibleReason.ThematicUnreachable, null ->
                                    stringResource(R.string.simulator_goal_impossible_thematic)
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = bannerColors.second,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentMarksSimulatorContent(
    numericMarks: List<Int>,
) {
    val spec = LocalAppDesignSpec.current
    var addedMarks by remember { mutableStateOf<List<Int>>(emptyList()) }

    val currentAvg = remember(numericMarks) {
        if (numericMarks.isEmpty()) null else numericMarks.average()
    }
    val simulatedAvg = remember(numericMarks, addedMarks) {
        simulateAverage(numericMarks, addedMarks) ?: currentAvg
    }
    val pushHint = remember(numericMarks, addedMarks) {
        calculateGradePushHint(numericMarks + addedMarks)
    }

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
                    currentAvg?.let { String.format(UkLocale, "%.2f", it) } ?: "—",
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val delta = if (currentAvg != null && simulatedAvg != null) simulatedAvg - currentAvg else 0.0
            val deltaStr = if (addedMarks.isEmpty() || currentAvg == null) {
                ""
            } else {
                val sign = if (delta >= 0) "+" else ""
                " ($sign${String.format(UkLocale, "%.2f", delta)})"
            }
            Text(
                text = stringResource(
                    R.string.simulator_predicted_avg,
                    (simulatedAvg?.let { String.format(UkLocale, "%.2f", it) } ?: "—") + deltaStr,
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
        val hintText = when {
            numericMarks.isEmpty() && addedMarks.isEmpty() ->
                stringResource(R.string.simulator_no_current_marks)
            pushHint != null ->
                stringResource(
                    R.string.simulator_push_hint,
                    pushHint.targetGrade,
                    pushHint.neededCount,
                    pushHint.neededMark,
                )
            else ->
                stringResource(R.string.simulator_already_max)
        }
        Text(
            text = hintText,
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
                enabled = addedMarks.size < MAX_CURRENT_ADDED,
                onClick = {
                    if (addedMarks.size < MAX_CURRENT_ADDED) {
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
}
