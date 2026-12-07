package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.AnnouncementCategory
import com.schooltoday.app.model.ClassroomAnnouncement
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomMeetCourse
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Екран Google Classroom:
 * - ScreenHeader + кнопки оновлення/веб-версії
 * - Чіпи фільтрів (Призначені / Пропущені / Здані) з AppSpacing.sm
 * - Нативний список карток (AppRadius.card, AppSpacing.lg) або картка входу
 * - Прихований WebView (1.dp) для витягу даних із веб-сесії Classroom
 */
@Composable
fun ClassroomScreen(
    onOpenAssignment: (ClassroomAssignment) -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val classroomTitle = stringResource(R.string.tab_classroom)
    val context = LocalContext.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screenHorizontal),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ScreenHeader(
                    title = classroomTitle,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(
                        onClick = { viewModel.refresh() },
                        enabled = !state.isSyncing,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.classroom_refresh),
                        )
                    }
                    IconButton(
                        onClick = { onOpenWeb(state.selectedTab.urlPath, classroomTitle) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = stringResource(R.string.classroom_open_web),
                        )
                    }
                }
            }

            if (state.isSyncing) {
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
                        ClassroomTab.ANNOUNCEMENTS -> stringResource(R.string.classroom_tab_announcements)
                        ClassroomTab.MEET -> stringResource(R.string.classroom_tab_meet)
                    }
                    FilterChip(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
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
                        onLogin = {
                            onOpenWeb(
                                "https://classroom.google.com/a/not-turned-in/all",
                                classroomTitle,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.lg),
                    )
                }

                state.selectedTab == ClassroomTab.ANNOUNCEMENTS -> {
                    AnnouncementsTabContent(
                        announcements = state.visibleAnnouncements,
                        availableCourses = state.availableCourses,
                        selectedCategory = state.selectedAnnCategory,
                        selectedCourse = state.selectedAnnCourse,
                        isSyncing = state.isSyncing,
                        onSelectCategory = viewModel::selectAnnouncementCategory,
                        onSelectCourse = viewModel::selectAnnouncementCourse,
                        onOpenWeb = onOpenWeb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                state.selectedTab == ClassroomTab.MEET && state.meetCourses.isEmpty() && !state.isSyncing -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = Spacing.screenHorizontal),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.Videocam,
                            title = stringResource(R.string.classroom_meet_empty_title),
                            body = stringResource(R.string.classroom_meet_empty_body),
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.lg))
                        OutlinedButton(
                            onClick = { onOpenWeb(state.selectedTab.urlPath, classroomTitle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSize.primaryButtonHeight),
                            shape = RoundedCornerShape(AppRadius.control),
                        ) {
                            Text(stringResource(R.string.classroom_open_web))
                        }
                    }
                }

                state.selectedTab == ClassroomTab.MEET -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = Spacing.screenHorizontal,
                            end = Spacing.screenHorizontal,
                            top = AppSpacing.sm,
                            bottom = AppSpacing.xl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        items(
                            items = state.meetCourses,
                            key = { it.id },
                        ) { course ->
                            ClassroomMeetCard(
                                course = course,
                                onJoin = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(course.meetUrl))
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onOpenWeb(course.meetUrl, course.courseName)
                                    }
                                },
                            )
                        }
                    }
                }

                state.visibleAssignments.isEmpty() && !state.isSyncing -> {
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
                        OutlinedButton(
                            onClick = { onOpenWeb(state.selectedTab.urlPath, classroomTitle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSize.primaryButtonHeight),
                            shape = RoundedCornerShape(AppRadius.control),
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
                            bottom = AppSpacing.xl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        items(
                            items = state.visibleAssignments,
                            key = { it.id },
                        ) { assignment ->
                            ClassroomAssignmentCard(
                                assignment = assignment,
                                onClick = { onOpenAssignment(assignment) },
                            )
                        }
                    }
                }
            }
        }

        HiddenClassroomScraper(
            tab = state.selectedTab,
            url = state.selectedTab.urlPath,
            syncTrigger = state.syncTrigger,
            onLoginRequired = { viewModel.onLoginRequired() },
            onExtracted = { json ->
                when (state.selectedTab) {
                    ClassroomTab.MEET -> viewModel.onMeetCoursesExtracted(json)
                    ClassroomTab.ANNOUNCEMENTS -> viewModel.onAnnouncementsExtracted(json)
                    else -> viewModel.onAssignmentsExtracted(state.selectedTab, json)
                }
            },
            onTimeout = { viewModel.onExtractionTimeout() },
        )
    }
}

@Composable
private fun ClassroomLoginPrompt(
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            AppSize.borderWidth,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(R.string.classroom_login_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.classroom_login_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSize.primaryButtonHeight),
                shape = RoundedCornerShape(AppRadius.control),
            ) {
                Text(stringResource(R.string.classroom_login_btn))
            }
        }
    }
}

@Composable
private fun ClassroomAssignmentCard(
    assignment: ClassroomAssignment,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            AppSize.borderWidth,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(AppRadius.badge),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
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
                if (assignment.dueText.isNotBlank()) {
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
                            text = assignment.dueText,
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

@Composable
private fun AnnouncementsTabContent(
    announcements: List<ClassroomAnnouncement>,
    availableCourses: List<String>,
    selectedCategory: AnnouncementCategory?,
    selectedCourse: String?,
    isSyncing: Boolean,
    onSelectCategory: (AnnouncementCategory?) -> Unit,
    onSelectCourse: (String?) -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // Фільтр категорій: Усі / Заміни / Завдання
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text(stringResource(R.string.classroom_ann_all)) },
            )
            FilterChip(
                selected = selectedCategory == AnnouncementCategory.SCHEDULE_CHANGE,
                onClick = { onSelectCategory(AnnouncementCategory.SCHEDULE_CHANGE) },
                label = { Text(stringResource(R.string.classroom_ann_schedule)) },
            )
            FilterChip(
                selected = selectedCategory == AnnouncementCategory.HOMEWORK,
                onClick = { onSelectCategory(AnnouncementCategory.HOMEWORK) },
                label = { Text(stringResource(R.string.classroom_ann_homework)) },
            )
        }

        // Фільтр за предметом
        if (availableCourses.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                FilterChip(
                    selected = selectedCourse == null,
                    onClick = { onSelectCourse(null) },
                    label = { Text(stringResource(R.string.classroom_ann_all_courses)) },
                )
                availableCourses.forEach { course ->
                    FilterChip(
                        selected = selectedCourse == course,
                        onClick = { onSelectCourse(course) },
                        label = {
                            Text(
                                text = course,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        if (announcements.isEmpty() && !isSyncing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = Spacing.screenHorizontal),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(
                    icon = Icons.Outlined.Campaign,
                    title = stringResource(R.string.classroom_ann_empty_title),
                    body = stringResource(R.string.classroom_ann_empty_body),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = AppSpacing.sm,
                    bottom = AppSpacing.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                items(
                    items = announcements,
                    key = { it.id },
                ) { ann ->
                    ClassroomAnnouncementCard(
                        announcement = ann,
                        onOpenWeb = onOpenWeb,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassroomAnnouncementCard(
    announcement: ClassroomAnnouncement,
    onOpenWeb: (url: String, title: String) -> Unit,
) {
    Card(
        onClick = { onOpenWeb(announcement.courseUrl, announcement.courseName) },
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            AppSize.borderWidth,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(AppRadius.badge),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = announcement.courseName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                    )
                }
                when (announcement.category) {
                    AnnouncementCategory.SCHEDULE_CHANGE -> StatusChip(
                        text = stringResource(R.string.classroom_badge_schedule),
                        tone = ChipTone.Warning,
                    )
                    AnnouncementCategory.HOMEWORK -> StatusChip(
                        text = stringResource(R.string.classroom_badge_homework),
                        tone = ChipTone.Info,
                    )
                    AnnouncementCategory.GENERAL -> Unit
                }
            }

            if (announcement.author.isNotBlank() || announcement.dateText.isNotBlank()) {
                val meta = listOf(announcement.author, announcement.dateText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = announcement.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )

            if (announcement.attachments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    announcement.attachments.forEach { att ->
                        Surface(
                            onClick = { onOpenWeb(att.url, att.title) },
                            shape = RoundedCornerShape(AppRadius.badge),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = att.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassroomMeetCard(
    course: ClassroomMeetCourse,
    onJoin: () -> Unit,
) {
    Card(
        onClick = onJoin,
        shape = RoundedCornerShape(AppRadius.card),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            AppSize.borderWidth,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Surface(
                shape = RoundedCornerShape(AppRadius.control),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(AppSpacing.sm)
                        .size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = course.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = course.meetUrl.removePrefix("https://"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(AppRadius.badge),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    text = stringResource(R.string.classroom_meet_join),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HiddenClassroomScraper(
    tab: ClassroomTab,
    url: String,
    syncTrigger: Int,
    onLoginRequired: () -> Unit,
    onExtracted: (String) -> Unit,
    onTimeout: () -> Unit,
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    val lastTrigger = remember { intArrayOf(-1) }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            handler.removeCallbacksAndMessages(null)
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = Modifier
            .size(1.dp)
            .alpha(0f),
        update = { view ->
            if (lastTrigger[0] == syncTrigger) return@AndroidView
            lastTrigger[0] = syncTrigger
            handler.removeCallbacksAndMessages(null)

            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    v: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val target = request?.url?.toString().orEmpty()
                    if ("accounts.google.com" in target) {
                        onLoginRequired()
                        return true
                    }
                    return false
                }

                override fun onPageFinished(v: WebView?, loadedUrl: String?) {
                    val currentUrl = loadedUrl.orEmpty()
                    if ("accounts.google.com" in currentUrl) {
                        onLoginRequired()
                        return
                    }
                    if ("classroom.google.com" !in currentUrl) return

                    when (tab) {
                        ClassroomTab.MEET -> {
                            v?.evaluateJavascript(MEET_START_JS, null)
                            fun pollMeet(attempt: Int) {
                                v?.evaluateJavascript(MEET_POLL_JS) { result ->
                                    val clean = result?.trim().orEmpty()
                                    val done = clean.startsWith("\"DONE:")
                                    if (done) {
                                        val json = "\"" + clean.removePrefix("\"DONE:")
                                        onExtracted(json)
                                    } else if (attempt >= 8) {
                                        onTimeout()
                                    } else {
                                        handler.postDelayed({ pollMeet(attempt + 1) }, 900L)
                                    }
                                }
                            }
                            handler.postDelayed({ pollMeet(1) }, 1600L)
                        }
                        ClassroomTab.ANNOUNCEMENTS -> {
                            v?.evaluateJavascript(ANNOUNCEMENTS_START_JS, null)
                            fun pollAnn(attempt: Int) {
                                v?.evaluateJavascript(ANNOUNCEMENTS_POLL_JS) { result ->
                                    val clean = result?.trim().orEmpty()
                                    val done = clean.startsWith("\"DONE:")
                                    if (done) {
                                        val json = "\"" + clean.removePrefix("\"DONE:")
                                        onExtracted(json)
                                    } else if (attempt >= 8) {
                                        onTimeout()
                                    } else {
                                        handler.postDelayed({ pollAnn(attempt + 1) }, 900L)
                                    }
                                }
                            }
                            handler.postDelayed({ pollAnn(1) }, 1600L)
                        }
                        else -> {
                            fun attemptExtract(attempt: Int) {
                                v?.evaluateJavascript(ASSIGNMENTS_EXTRACTOR_JS) { result ->
                                    val hasItems = result != null && result != "null" && result.length > 6
                                    if (hasItems || attempt >= 3) {
                                        if (hasItems) {
                                            onExtracted(result)
                                        } else {
                                            onTimeout()
                                        }
                                    } else {
                                        handler.postDelayed({ attemptExtract(attempt + 1) }, 1400L)
                                    }
                                }
                            }
                            handler.postDelayed({ attemptExtract(1) }, 1500L)
                        }
                    }
                }
            }
            view.loadUrl(url)
        },
    )
}

private const val ASSIGNMENTS_EXTRACTOR_JS = """
(function() {
  try {
    var iconWords = /^(assignment|assignment_turned_in|assignment_late|quiz|description|more_vert|videocam|attachment|menu_book|book|folder|help_outline|info)$/i;
    var dateRegex = /(\d{1,2}:\d{2}|завтра|сьогодні|строк|термін|due|опубліковано|posted|січ|лют|бер|квіт|трав|черв|лип|серп|вер|жовт|лист|груд)/i;
    var items = [];
    var seen = {};
    var links = document.querySelectorAll('a[href*="/c/"][href*="/a/"]');
    for (var i = 0; i < links.length; i++) {
      var a = links[i];
      var href = a.href || '';
      if (!href || seen[href]) continue;
      seen[href] = true;
      var card = a.closest('[role="listitem"]') || a.closest('li') || a.parentElement;
      var rawText = (card ? card.innerText : a.innerText) || '';
      var lines = rawText.split('\n').map(function(s) { return s.trim(); }).filter(function(s) {
        return s.length > 0 && !iconWords.test(s);
      });
      if (lines.length === 0) continue;
      var aLines = (a.innerText || '').split('\n').map(function(s) { return s.trim(); }).filter(function(s) {
        return s.length > 0 && !iconWords.test(s);
      });
      var title = aLines[0] || lines[0];
      var due = '';
      var course = 'Google Classroom';
      for (var j = 0; j < lines.length; j++) {
        if (lines[j] === title) continue;
        if (!due && dateRegex.test(lines[j])) {
          due = lines[j];
        } else if (course === 'Google Classroom' && !dateRegex.test(lines[j])) {
          course = lines[j];
        }
      }
      items.push({ title: title, course: course, due: due, url: href });
    }
    return JSON.stringify(items);
  } catch (e) {
    return '[]';
  }
})();
"""

private const val ANNOUNCEMENTS_START_JS = """
(function() {
  window.__annDone = false;
  window.__annData = '[]';
  try {
    var links = document.querySelectorAll('a[href*="/c/"]');
    var courses = [];
    var seen = {};
    for (var i = 0; i < links.length; i++) {
      var a = links[i];
      var href = a.href || '';
      var m = href.match(/(https:\/\/classroom\.google\.com(?:\/u\/\d+)?\/c\/[^\/?#]+)/);
      if (!m) continue;
      var courseUrl = m[1];
      if (seen[courseUrl]) continue;
      seen[courseUrl] = true;
      var name = (a.innerText || '').trim().split('\n')[0];
      if (!name) continue;
      courses.push({ courseName: name, courseUrl: courseUrl });
    }
    var blockedHosts = ['accounts.google.com', 'workspace.google.com', 'myaccount.google.com', 'support.google.com', 'policies.google.com', 'about.google', 'play.google.com'];
    Promise.all(courses.slice(0, 12).map(function(c) {
      return fetch(c.courseUrl, { credentials: 'include' })
        .then(function(r) { return r.text(); })
        .then(function(html) {
          var doc = new DOMParser().parseFromString(html, 'text/html');
          var posts = doc.querySelectorAll('[data-stream-item-id], [role="article"]');
          var out = [];
          for (var p = 0; p < Math.min(posts.length, 6); p++) {
            var post = posts[p];
            var lines = (post.innerText || '').split('\n').map(function(s) { return s.trim(); }).filter(function(s) {
              return s.length > 0 && s !== 'Add class comment' && s !== 'Додати коментар';
            });
            if (lines.length < 2) continue;
            var author = lines[0];
            var date = lines.length > 1 ? lines[1] : '';
            var body = lines.slice(2).join('\n');
            if (!body) continue;
            var atts = [];
            var seenAtt = {};
            var aTags = post.querySelectorAll('a[href]');
            for (var k = 0; k < aTags.length; k++) {
              var ah = aTags[k].href || '';
              if (!ah || seenAtt[ah] || ah.indexOf('http') !== 0) continue;
              if (ah.indexOf('classroom.google.com') !== -1 && ah.indexOf('/drive') === -1) continue;
              var skip = false;
              for (var b = 0; b < blockedHosts.length; b++) {
                if (ah.indexOf(blockedHosts[b]) !== -1) { skip = true; break; }
              }
              if (skip) continue;
              seenAtt[ah] = true;
              var at = (aTags[k].getAttribute('aria-label') || aTags[k].innerText || '').trim().split('\n')[0];
              atts.push({ title: at, url: ah });
            }
            out.push({ courseName: c.courseName, courseUrl: c.courseUrl, author: author, date: date, text: body, attachments: atts });
          }
          return out;
        })
        .catch(function() { return []; });
    })).then(function(groups) {
      var flat = [];
      for (var g = 0; g < groups.length; g++) {
        flat = flat.concat(groups[g]);
      }
      window.__annData = JSON.stringify(flat);
      window.__annDone = true;
    });
  } catch (e) {
    window.__annDone = true;
  }
})();
"""

private const val ANNOUNCEMENTS_POLL_JS = """
(function() {
  if (!window.__annDone) return 'WAIT';
  return 'DONE:' + window.__annData;
})();
"""

private const val MEET_START_JS = """
(function() {
  window.__meetDone = false;
  window.__meetData = '[]';
  try {
    var links = document.querySelectorAll('a[href*="/c/"]');
    var courses = [];
    var seen = {};
    for (var i = 0; i < links.length; i++) {
      var a = links[i];
      var href = a.href || '';
      var m = href.match(/(https:\/\/classroom\.google\.com(?:\/u\/\d+)?\/c\/[^\/?#]+)/);
      if (!m) continue;
      var courseUrl = m[1];
      if (seen[courseUrl]) continue;
      seen[courseUrl] = true;
      var name = (a.innerText || '').trim().split('\n')[0];
      if (!name) continue;
      courses.push({ courseName: name, courseUrl: courseUrl });
    }
    Promise.all(courses.slice(0, 20).map(function(c) {
      return fetch(c.courseUrl, { credentials: 'include' })
        .then(function(r) { return r.text(); })
        .then(function(html) {
          var mm = html.match(/https:\/\/meet\.google\.com\/[a-z0-9-]+/i);
          if (mm) {
            return { courseName: c.courseName, courseUrl: c.courseUrl, meetUrl: mm[0] };
          }
          return null;
        })
        .catch(function() { return null; });
    })).then(function(res) {
      window.__meetData = JSON.stringify(res.filter(Boolean));
      window.__meetDone = true;
    });
  } catch (e) {
    window.__meetDone = true;
  }
})();
"""

private const val MEET_POLL_JS = """
(function() {
  if (!window.__meetDone) return 'WAIT';
  return 'DONE:' + window.__meetData;
})();
"""
