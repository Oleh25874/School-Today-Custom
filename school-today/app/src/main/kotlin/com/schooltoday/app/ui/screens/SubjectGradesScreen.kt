package com.schooltoday.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.ui.theme.LocalSuccessColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.ui.AppViewModelProvider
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

    // При вході на екран (або зміні предмета) оновлюємо вибраний предмет у ViewModel.
    LaunchedEffect(subjectId) {
        viewModel.selectSubject(subjectId)
    }

    val marks = remember(state.selectedSubjectMarks, state.selectedMarkType) {
        val selected = state.selectedMarkType
        if (selected == null) state.selectedSubjectMarks
        else state.selectedSubjectMarks.filter { it.type == selected }
    }

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.study_progress),
            onBack = onBack,
        )

        when {
            state.isInitialLoading -> LoadingState()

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

/** Картка однієї оцінки: бейдж зліва, тип і дата праворуч, тема під ними. */
@Composable
private fun GradeCard(mark: MarkEntry) {
    val accent = markTypeAccent(mark.type)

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
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                // Бейдж оцінки в заокругленому контурі кольору типу роботи.
                Surface(
                    shape = RoundedCornerShape(AppRadius.control),
                    color = accent.copy(alpha = 0.12f),
                    contentColor = accent,
                    border = BorderStroke(AppSize.borderWidth, accent.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = mark.value.ifBlank { "—" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                    )
                }

                // Дата виставлення оцінки — під нею йде блок теми.
                mark.date?.let { date ->
                    Text(
                        text = date.format(MarkDateFormat),
                        style = MaterialTheme.typography.bodyMedium,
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
