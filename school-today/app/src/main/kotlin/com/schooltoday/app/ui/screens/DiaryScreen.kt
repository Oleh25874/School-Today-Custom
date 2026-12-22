package com.schooltoday.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.schooltoday.app.ui.components.ChipTone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.components.MarkTone
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalIsDarkTheme
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.DiaryViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Компактна дата для пігулки навігації: «6 груд.». */
private val ShortDateLabel = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("uk"))

@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    val today = LocalDate.now()
    val dateLabel = when (state.selectedDate) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.date_yesterday)
        today.plusDays(1) -> stringResource(R.string.date_tomorrow)
        else -> remember(state.selectedDate) { state.selectedDate.format(ShortDateLabel) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = stringResource(R.string.study_diary),
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = viewModel::load) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.action_retry),
                )
            }
        }

        var dragAccum by remember { mutableStateOf(0f) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.selectedDate) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 110f) {
                                viewModel.selectDay(-1)
                            } else if (dragAccum < -110f) {
                                viewModel.selectDay(1)
                            }
                            dragAccum = 0f
                        },
                    )
                }
                .padding(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = AppSpacing.xs,
                    bottom = Spacing.screenBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            // Навігація по днях із повноцінними 48dp IconButton і кнопкою «Сьогодні»
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.selectDay(-1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.diary_prev_day),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.today() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = state.dateHeader,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewModel.selectDay(1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.diary_next_day),
                    )
                }
            }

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

                error != null && state.lessons.isEmpty() -> LoadErrorCard(
                    error = error,
                    onRetry = viewModel::load,
                    modifier = Modifier
                        .padding(horizontal = Spacing.screenHorizontal)
                        .padding(top = Spacing.md),
                )

                state.lessons.isEmpty() -> Text(
                    text = stringResource(R.string.diary_period_empty_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    itemsIndexed(
                        items = state.lessons,
                        key = { index, lesson ->
                            // Ключ має бути унікальним: поєднуємо індекс, дату й id уроку.
                            // Geburtstags-/неурокові записи вже відфільтровані у SchoolApi.daybook.
                            "${lesson.date?.toEpochDay() ?: 0}-${lesson.id}-$index"
                        },
                    ) { index, lesson ->
                        DiaryLessonCard(lesson)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryLessonCard(lesson: Lesson) {
    val gradeTone = lesson.grade?.let {
        when {
            it.toIntOrNull() ?: -1 >= 9 -> MarkTone.Excellent
            it.toIntOrNull() ?: -1 >= 6 -> MarkTone.Good
            it.toIntOrNull() ?: -1 >= 4 -> MarkTone.Fair
            else -> MarkTone.Low
        }
    } ?: MarkTone.Missing

    val spec = LocalAppDesignSpec.current
    var showRemarkDialog by remember(lesson.id, lesson.remark) { mutableStateOf(false) }
    val remarkText = lesson.remark?.takeIf { it.isNotBlank() }

    if (showRemarkDialog && remarkText != null) {
        AlertDialog(
            onDismissRequest = { showRemarkDialog = false },
            title = { Text(stringResource(R.string.lesson_remark_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = listOfNotNull(
                            lesson.subject.takeIf { it.isNotBlank() },
                            lesson.teacher.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = remarkText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemarkDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            // Номер предмета, назва, підгрупа
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = "${lesson.number}.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = lesson.subject,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (lesson.isCancelled) {
                    StatusChip(
                        text = stringResource(R.string.lesson_cancelled),
                        tone = ChipTone.Danger,
                    )
                }
                if (remarkText != null) {
                    IconButton(
                        onClick = { showRemarkDialog = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.lesson_remark_open),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Час і вчитель
            Text(
                text = "${lesson.timeStart} - ${lesson.timeEnd} · ${lesson.teacher}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Тема уроку — folded to 1 line by default, expands inline when overflowing
            lesson.topic.takeIf { it.isNotBlank() }?.let { topic ->
                val expandedTopic = remember { mutableStateOf(false) }
                val topicOverflows = topic.length > 60 // rough heuristic: one line at ~60 chars
                val showExpanded = expandedTopic.value
                Text(
                    text = if (showExpanded || !topicOverflows) topic else "${topic.take(57)}…",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (showExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
                if (topicOverflows) {
                    Text(
                        text = stringResource(
                            if (expandedTopic.value) R.string.lesson_collapse else R.string.lesson_read_more,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable {
                                val current = expandedTopic.value
                                expandedTopic.value = !current
                            },
                    )
                }
            }

            // Домашнє завдання. `homeworkDue` — це завдання попереднього уроку
            // цього предмета (здати сьогодні), `homework` — те, що задали сьогодні.
            lesson.homeworkDue?.takeIf { it.isNotBlank() }?.let { due ->
                var expandedDue by remember(lesson.id) { mutableStateOf(false) }
                val clipboard = LocalClipboardManager.current
                val isDark = LocalIsDarkTheme.current
                AppCard(
                    useNestedSurface = true,
                    containerColor = LocalSuccessColor.current.copy(
                        alpha = if (isDark) 0.18f else 0.10f,
                    ),
                    radius = spec.controlRadius,
                    contentPadding = PaddingValues(AppSpacing.sm),
                    onClick = { expandedDue = !expandedDue },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.homework_due_today, due),
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalSuccessColor.current,
                            maxLines = if (expandedDue) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.homework_copy_action),
                            tint = LocalSuccessColor.current.copy(alpha = 0.75f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { clipboard.setText(AnnotatedString(due)) },
                        )
                    }
                }
            }
            lesson.homework?.takeIf { it.isNotBlank() }?.let { assigned ->
                var expanded by remember(lesson.id) { mutableStateOf(false) }
                val isDark = LocalIsDarkTheme.current
                AppCard(
                    useNestedSurface = true,
                    containerColor = LocalWarningColor.current.copy(
                        alpha = if (isDark) 0.18f else 0.10f,
                    ),
                    radius = spec.controlRadius,
                    contentPadding = PaddingValues(AppSpacing.sm),
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.homework_assigned_next, assigned),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalWarningColor.current,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (remarkText != null) {
                AppCard(
                    useNestedSurface = true,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    radius = spec.controlRadius,
                    contentPadding = PaddingValues(AppSpacing.sm),
                    onClick = { showRemarkDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.lesson_remark_preview, remarkText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Оцінка та відвідування в одному рядку
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Оцінка
                lesson.grade?.takeIf { it.isNotBlank() }?.let { grade ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        MarkBadge(value = grade, tone = gradeTone)
                        lesson.gradeType?.takeIf { it.isNotBlank() }?.let { type ->
                            Text(
                                text = type,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Відвідування
                when (lesson.isPresent) {
                    true -> StatusChip(
                        text = stringResource(R.string.attendance_present),
                        tone = ChipTone.Success,
                    )
                    false -> StatusChip(
                        text = stringResource(R.string.attendance_absent),
                        tone = ChipTone.Danger,
                    )
                    null -> Unit
                }
            }
        }
    }
}
