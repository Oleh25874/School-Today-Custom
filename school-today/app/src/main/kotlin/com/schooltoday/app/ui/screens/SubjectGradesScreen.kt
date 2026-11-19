package com.schooltoday.app.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.MarkBadge
import com.schooltoday.app.ui.components.MarkTone
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ProgressViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MarkDateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("uk"))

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

    // Запитуємо оцінки обраного предмета reactivity — при кожному вході на екран
    // (або зміні предмета) оновлюємо вибраний предмет у ViewModel.
    LaunchedEffect(subjectId) {
        viewModel.selectSubject(subjectId)
    }
    val marks = state.selectedSubjectMarks

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.study_progress),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Spacing.screenBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (marks.isEmpty()) {
                Text(
                    text = stringResource(R.string.progress_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    itemsIndexed(
                        items = marks,
                        key = { index, mark -> "${mark.id}-$index" },
                    ) { index, mark ->
                        GradeRow(mark)
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeRow(mark: MarkEntry) {
    val tone = mark.value?.let { v ->
        when {
            v.toIntOrNull() ?: -1 >= 9 -> MarkTone.Excellent
            v.toIntOrNull() ?: -1 >= 6 -> MarkTone.Good
            v.toIntOrNull() ?: -1 >= 4 -> MarkTone.Fair
            else -> MarkTone.Low
        }
    } ?: MarkTone.Missing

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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkBadge(value = mark.value.orEmpty(), tone = tone)
                mark.type?.let { type ->
                    Text(
                        text = type,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                mark.date?.let { date ->
                    Text(
                        text = date.format(MarkDateFormat),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            mark.topic?.let { topic ->
                Text(
                    text = stringResource(R.string.subject_topic, topic),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            mark.comment?.let { comment ->
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        }
    }
}
