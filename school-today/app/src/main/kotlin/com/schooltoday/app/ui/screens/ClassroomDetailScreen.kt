package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Нативний екран деталей завдання Google Classroom:
 * - DetailTopBar + кнопка відкриття оригіналу у WebView
 * - Бейдж предмета та чіп статусу/дедлайну
 * - Опис завдання в картці (AppRadius.card, AppSpacing.lg)
 * - Нативні картки вкладень (презентації, документи, PDF, форми) -> відкриваються у WebView
 * - Нижня кнопка дії (AppSize.primaryButtonHeight = 52.dp)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassroomDetailScreen(
    assignmentId: String,
    onBack: () -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val assignment = state.assignments.firstOrNull { it.id == assignmentId }
    val hasAssignment = assignment != null

    LaunchedEffect(assignmentId, hasAssignment) {
        val current = assignment ?: return@LaunchedEffect
        val needsFetch = (current.description.isBlank() && current.attachments.isEmpty()) ||
            (current.dueText.isBlank() && current.pointsText.isBlank())
        viewModel.setDetailLoading(needsFetch)
    }

    DisposableEffect(assignmentId) {
        onDispose {
            viewModel.setDetailLoading(false)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailTopBar(
                    title = stringResource(R.string.classroom_detail_title),
                    onBack = onBack,
                    modifier = Modifier.weight(1f),
                )
                if (assignment != null) {
                    IconButton(onClick = { viewModel.refreshDetail() }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.classroom_refresh),
                        )
                    }
                    IconButton(onClick = { onOpenWeb(assignment.url, assignment.title) }) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = stringResource(R.string.classroom_open_web),
                        )
                    }
                }
            }

            if (state.isLoadingDetail) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (assignment == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(Spacing.screenHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.classroom_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val spec = LocalAppDesignSpec.current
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
                                modifier = Modifier.padding(
                                    horizontal = AppSpacing.sm,
                                    vertical = AppSpacing.xs,
                                ),
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        val (statusLabel, tone) = when (assignment.tab) {
                            ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_status_assigned) to ChipTone.Info
                            ClassroomTab.MISSING -> stringResource(R.string.classroom_status_missing) to ChipTone.Danger
                            ClassroomTab.DONE -> stringResource(R.string.classroom_status_done) to ChipTone.Success
                        }
                        StatusChip(text = statusLabel, tone = tone)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Text(
                            text = assignment.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val metaChips = buildList {
                            if (assignment.dueText.isNotBlank()) {
                                add(Triple(Icons.Outlined.Schedule, assignment.dueText, assignment.tab == ClassroomTab.MISSING))
                            }
                            if (assignment.publishedDate.isNotBlank() && assignment.publishedDate != assignment.dueText) {
                                add(Triple(Icons.Outlined.CalendarToday, assignment.publishedDate, false))
                            }
                            if (assignment.pointsText.isNotBlank()) {
                                add(Triple(Icons.Outlined.Grade, assignment.pointsText, false))
                            }
                        }
                        if (metaChips.isNotEmpty()) {
                            val metaSpec = LocalAppDesignSpec.current
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                metaChips.forEach { (icon, label, isUrgent) ->
                                    Surface(
                                        shape = RoundedCornerShape(metaSpec.badgeRadius),
                                        color = if (isUrgent) {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                        } else {
                                            metaSpec.surfaceNestedColor
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                horizontal = AppSpacing.sm,
                                                vertical = AppSpacing.xs,
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isUrgent) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isUrgent) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AppCard(
                        contentPadding = PaddingValues(AppSpacing.lg),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Text(
                                text = stringResource(R.string.classroom_description_header),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = assignment.description.ifBlank {
                                    if (state.isLoadingDetail) {
                                        stringResource(R.string.classroom_loading_detail)
                                    } else {
                                        stringResource(R.string.classroom_no_description)
                                    }
                                },
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }

                    if (assignment.attachments.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            Text(
                                text = stringResource(R.string.classroom_attachments_header),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            assignment.attachments.forEach { attachment ->
                                AttachmentCard(
                                    attachment = attachment,
                                    onClick = { onOpenWeb(attachment.url, attachment.title) },
                                )
                            }
                        }
                    }

                    val detailSpec = LocalAppDesignSpec.current
                    Button(
                        onClick = { onOpenWeb(assignment.url, assignment.title) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSize.primaryButtonHeight),
                        shape = RoundedCornerShape(detailSpec.controlRadius),
                    ) {
                        Text(stringResource(R.string.classroom_turn_in_or_open))
                    }

                    Spacer(modifier = Modifier.height(AppSpacing.xl))
                }
            }
        }

        if (assignment != null && state.isLoadingDetail) {
            HiddenDetailExtractor(
                url = assignment.url,
                syncTrigger = state.detailSyncTrigger,
                onExtracted = { json -> viewModel.onDetailExtracted(assignment.id, json) },
                onAuthRequired = { viewModel.onDetailAuthRequired() },
            )
        }
    }
}

@Composable
internal fun AttachmentCard(
    attachment: ClassroomAttachment,
    onClick: () -> Unit,
) {
    val (icon, typeLabel) = attachmentMeta(attachment.type)
    val spec = LocalAppDesignSpec.current
    AppCard(
        onClick = onClick,
        useNestedSurface = true,
        radius = spec.controlRadius,
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun attachmentMeta(type: ClassroomAttachmentType): Pair<ImageVector, String> = when (type) {
    ClassroomAttachmentType.SLIDES -> Icons.Outlined.Slideshow to stringResource(R.string.classroom_type_slides)
    ClassroomAttachmentType.DOCS -> Icons.Outlined.Description to stringResource(R.string.classroom_type_docs)
    ClassroomAttachmentType.PDF -> Icons.Outlined.PictureAsPdf to stringResource(R.string.classroom_type_pdf)
    ClassroomAttachmentType.FORM -> Icons.Outlined.Quiz to stringResource(R.string.classroom_type_form)
    ClassroomAttachmentType.VIDEO -> Icons.Outlined.PlayCircleOutline to stringResource(R.string.classroom_type_video)
    ClassroomAttachmentType.IMAGE -> Icons.Outlined.Image to stringResource(R.string.classroom_type_image)
    ClassroomAttachmentType.LINK -> Icons.Outlined.Link to stringResource(R.string.classroom_type_link)
}
