package com.schooltoday.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Глобальний екран «Список завдань» (To-Do) з фільтрами Призначені / Пропущені / Здані.
 * Відкривається з кнопки швидкого доступу на головному екрані Класруму.
 */
@Composable
fun ClassroomTodoScreen(
    onBack: () -> Unit,
    onOpenAssignment: (ClassroomAssignment) -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val todoTitle = stringResource(R.string.classroom_todo_title)

    LaunchedEffect(Unit) {
        viewModel.refreshTodo()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailTopBar(
                    title = todoTitle,
                    onBack = onBack,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { viewModel.refreshTodo() },
                    enabled = !state.isSyncingTodo,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.classroom_refresh),
                    )
                }
                IconButton(
                    onClick = { onOpenWeb(state.selectedTab.urlPath, todoTitle) },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = stringResource(R.string.classroom_open_web),
                    )
                }
            }

            if (state.isSyncingTodo) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                ClassroomTab.entries.forEach { tab ->
                    val label = when (tab) {
                        ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_tab_assigned)
                        ClassroomTab.MISSING -> stringResource(R.string.classroom_tab_missing)
                        ClassroomTab.DONE -> stringResource(R.string.classroom_tab_done)
                    }
                    FilterChip(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTodoTab(tab) },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            when {
                state.needsLogin -> {
                    ClassroomLoginPrompt(
                        onLogin = { onOpenWeb(state.selectedTab.urlPath, todoTitle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.lg),
                    )
                }

                state.visibleTodoAssignments.isEmpty() && !state.isSyncingTodo -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = Spacing.screenHorizontal),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Outlined.Assignment,
                            title = stringResource(R.string.classroom_empty_title),
                            body = stringResource(R.string.classroom_empty_body),
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.lg))
                        val emptySpec = LocalAppDesignSpec.current
                        OutlinedButton(
                            onClick = { onOpenWeb(state.selectedTab.urlPath, todoTitle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSize.primaryButtonHeight),
                            shape = RoundedCornerShape(emptySpec.controlRadius),
                        ) {
                            Text(stringResource(R.string.classroom_open_web))
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = Spacing.screenHorizontal,
                            end = Spacing.screenHorizontal,
                            top = AppSpacing.sm,
                            bottom = Spacing.screenBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        items(
                            items = state.visibleTodoAssignments,
                            key = { it.id },
                        ) { assignment ->
                            TodoAssignmentCard(
                                assignment = assignment,
                                onClick = { onOpenAssignment(assignment) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }

        HiddenClassroomScraper(
            mode = ClassroomScrapeMode.GlobalAssignments(state.selectedTab),
            syncTrigger = state.todoSyncTrigger,
            onLoginRequired = { viewModel.onLoginRequired() },
            onExtracted = { json -> viewModel.onAssignmentsExtracted(state.selectedTab, json) },
            onTimeout = { viewModel.onTodoTimeout() },
        )
    }
}

@Composable
private fun TodoAssignmentCard(
    assignment: ClassroomAssignment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalAppDesignSpec.current
    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(spec.badgeRadius),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = assignment.courseName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                    )
                }
                val metaDate = assignment.dueText.ifBlank { assignment.publishedDate }
                if (metaDate.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = if (assignment.tab == ClassroomTab.MISSING) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = metaDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (assignment.tab == ClassroomTab.MISSING) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text(
                text = assignment.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
