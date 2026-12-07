package com.schooltoday.app.ui.screens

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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.export.ExportRow
import com.schooltoday.app.data.export.ReportExporter
import com.schooltoday.app.model.EvaluationColumn
import com.schooltoday.app.model.EvaluationDocument
import com.schooltoday.app.model.EvaluationRow
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.ExportFormatDialog
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.components.markToneOf
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.EvaluationsViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

/** «Навчальний рік 2025/2026» — дата документа. */
private val EvaluationDateFormat =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("uk"))

/**
 * «Табелі й свідоцтва»: архів семестрових і річних табелів та свідоцтв
 * учня за поточний і минулі навчальні роки — `GetPupilEvaluationList`.
 * Вгорі — сортування «За спаданням року» (за замовчуванням) / «За зростанням року».
 */
@Composable
fun EvaluationsScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onOpenDocument: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EvaluationsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.study_certificates),
            onBack = onBack,
        )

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

            error != null && state.documents.isEmpty() -> LoadErrorCard(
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
                item(key = "evals-pupil", contentType = "evals-pupil") {
                    if (state.pupilName.isNotBlank()) {
                        Text(
                            text = state.pupilName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item(key = "evals-sort", contentType = "evals-sort") {
                    SortSelector(
                        descending = state.sortDescending,
                        onSelect = viewModel::selectSort,
                    )
                }

                if (state.documents.isEmpty()) {
                    item(key = "evals-empty", contentType = "evals-empty") {
                        EmptyEvaluations()
                    }
                } else {
                    items(state.documents, key = { "${it.kind}-${it.id}" }) { document ->
                        EvaluationCard(document) { onOpenDocument(document.id) }
                    }
                }
            }
        }
    }
}

/** Випадаючий селектор сортування за роком. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSelector(
    descending: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = stringResource(
                if (descending) R.string.evals_sort_descending
                else R.string.evals_sort_ascending,
            ),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.evals_sorting)) },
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
                text = { Text(stringResource(R.string.evals_sort_descending)) },
                onClick = {
                    onSelect(true)
                    expanded = false
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.evals_sort_ascending)) },
                onClick = {
                    onSelect(false)
                    expanded = false
                },
            )
        }
    }
}

/** Картка табеля/свідоцтва: іконка документа, повна назва періоду, статус. */
@Composable
private fun EvaluationCard(document: EvaluationDocument, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.name.ifBlank { stringResource(R.string.reports_untitled) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        document.date?.format(EvaluationDateFormat),
                        document.previewMark?.let {
                            stringResource(R.string.evals_preview_mark, it)
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (document.isSigned) {
                Icon(
                    imageVector = Icons.Outlined.Verified,
                    contentDescription = stringResource(R.string.evals_signed),
                    tint = LocalSuccessColor.current,
                )
            }
            Text(
                text = "›",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyEvaluations() {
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
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.evals_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.evals_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Детальний перегляд табеля: усі предмети з підсумковими оцінками за
 * вибраний семестр або рік. Якщо сервер повертає зведені оцінки
 * (I семестр, II семестр, річна) — показуємо всі колонки по кожному предмету.
 */
@Composable
fun EvaluationDetailScreen(
    documentId: Int,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EvaluationsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    val context = LocalContext.current
    var showExportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load() }

    val document = remember(state.documents, documentId) {
        state.documents.firstOrNull { it.id == documentId }
    }

    if (showExportDialog && document != null) {
        ExportFormatDialog(
            onSelect = { format ->
                showExportDialog = false
                ReportExporter.exportAndShare(
                    context = context,
                    format = format,
                    title = document.name,
                    subtitle = document.date?.format(EvaluationDateFormat).orEmpty(),
                    summaryLabel = document.previewMark?.let {
                        context.getString(R.string.evals_preview_mark, it)
                    }.orEmpty(),
                    rows = document.rows.map { row ->
                        val colNames = document.columns.associate { it.typeId to it.name }
                        val summaryCols = row.values.entries
                            .joinToString(" · ") { (typeId, mark) ->
                                val name = colNames[typeId]
                                if (name != null) "$name: $mark" else mark
                            }
                        val mainMark = row.values.values.lastOrNull().orEmpty()
                        ExportRow(
                            subject = row.subject,
                            value = mainMark,
                            secondary = summaryCols,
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
                title = document?.name ?: stringResource(R.string.study_certificates),
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            if (document != null && document.rows.isNotEmpty()) {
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

            error != null && document == null -> LoadErrorCard(
                error = error,
                onRetry = viewModel::load,
                modifier = Modifier
                    .padding(horizontal = Spacing.screenHorizontal)
                    .padding(top = Spacing.md),
            )

            else -> document?.let { doc ->
                EvaluationDetail(doc)
            }
        }
    }
}

@Composable
private fun EvaluationDetail(document: EvaluationDocument) {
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
        item(key = "eval-detail-meta", contentType = "eval-detail-meta") {
            val meta = listOfNotNull(
                document.date?.format(EvaluationDateFormat),
                if (document.isSigned) stringResource(R.string.evals_signed) else null,
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                StatusChip(text = meta, tone = ChipTone.Neutral)
            }
        }

        if (document.columns.size > 1) {
            item(key = "eval-detail-columns", contentType = "eval-detail-columns") {
                Text(
                    text = document.columns.joinToString(" · ") { it.name },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (document.rows.isEmpty()) {
            item(key = "eval-detail-empty", contentType = "eval-detail-empty") {
                EmptyEvaluations()
            }
        } else {
            items(document.rows, key = { it.disciplineId }) { row ->
                EvaluationRowCard(row, document.columns)
            }
        }
    }
}

/** Рядок табеля: предмет зліва, оцінки за всіма колонками праворуч. */
@Composable
private fun EvaluationRowCard(row: EvaluationRow, columns: List<EvaluationColumn>) {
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
            Text(
                text = row.subject.ifBlank { stringResource(R.string.evals_unknown_subject) },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                columns.forEach { column ->
                    val value = row.values[column.typeId].orEmpty()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (columns.size > 1) {
                            Text(
                                text = column.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (value.isBlank()) {
                            Text(
                                text = "—",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            MarkBadge(value = value, tone = markToneOf(value))
                        }
                    }
                }
            }

            row.comment?.let { comment ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
