package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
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
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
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
                        val emptySpec = LocalAppDesignSpec.current
                        OutlinedButton(
                            onClick = { onOpenWeb(state.selectedTab.urlPath, classroomTitle) },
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
                    ClassroomTab.ANNOUNCEMENTS -> viewModel.onAnnouncementsExtracted(json)
                    else -> viewModel.onAssignmentsExtracted(state.selectedTab, json)
                }
            },
            onCourseAnnouncements = { courseName, json, isLast ->
                viewModel.onCourseAnnouncementsExtracted(courseName, json, isLast)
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
    val spec = LocalAppDesignSpec.current
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
                shape = RoundedCornerShape(spec.controlRadius),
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
    val spec = LocalAppDesignSpec.current
    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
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
    val spec = LocalAppDesignSpec.current
    AppCard(
        onClick = { onOpenWeb(announcement.courseUrl, announcement.courseName) },
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(spec.badgeRadius),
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
                            shape = RoundedCornerShape(spec.badgeRadius),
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HiddenClassroomScraper(
    tab: ClassroomTab,
    url: String,
    syncTrigger: Int,
    onLoginRequired: () -> Unit,
    onExtracted: (String) -> Unit,
    onCourseAnnouncements: (courseName: String, json: String, isLast: Boolean) -> Unit,
    onTimeout: () -> Unit,
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    val lastTrigger = remember { intArrayOf(-1) }
    val pendingCourses = remember { ArrayList<Pair<String, String>>() }
    val currentCourseIndex = remember { intArrayOf(-1) }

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
            pendingCourses.clear()
            currentCourseIndex[0] = -1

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
                        ClassroomTab.ANNOUNCEMENTS -> {
                            val idx = currentCourseIndex[0]
                            if (idx < 0) {
                                // Крок 1: збираємо список курсів на головній Classroom
                                fun tryGetCourses(attempt: Int) {
                                    v?.evaluateJavascript(COURSES_LIST_JS) { raw ->
                                        val clean = raw?.trim().orEmpty()
                                        val parsed = parseCoursePairs(clean)
                                        if (parsed.isNotEmpty()) {
                                            pendingCourses.clear()
                                            pendingCourses.addAll(parsed.take(10))
                                            currentCourseIndex[0] = 0
                                            v.loadUrl(pendingCourses[0].second)
                                        } else if (attempt >= 3) {
                                            onTimeout()
                                        } else {
                                            handler.postDelayed({ tryGetCourses(attempt + 1) }, 1400L)
                                        }
                                    }
                                }
                                handler.postDelayed({ tryGetCourses(1) }, 1500L)
                            } else if (idx < pendingCourses.size) {
                                // Крок 2: витягуємо вже відрендерені пости з живого DOM курсу
                                val (courseName, courseUrl) = pendingCourses[idx]
                                fun tryGetPosts(attempt: Int) {
                                    v?.evaluateJavascript(
                                        buildCoursePostsJs(courseName, courseUrl),
                                    ) { json ->
                                        val hasPosts = json != null && json != "null" && json.length > 6
                                        if (hasPosts || attempt >= 2) {
                                            val nextIdx = idx + 1
                                            val isLast = nextIdx >= pendingCourses.size
                                            if (hasPosts) {
                                                onCourseAnnouncements(courseName, json, isLast)
                                            } else if (isLast) {
                                                onTimeout()
                                            }
                                            if (!isLast) {
                                                currentCourseIndex[0] = nextIdx
                                                v.loadUrl(pendingCourses[nextIdx].second)
                                            }
                                        } else {
                                            handler.postDelayed({ tryGetPosts(attempt + 1) }, 1200L)
                                        }
                                    }
                                }
                                handler.postDelayed({ tryGetPosts(1) }, 1500L)
                            }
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

private fun parseCoursePairs(raw: String): List<Pair<String, String>> {
    if (raw.isBlank() || raw == "null") return emptyList()
    val clean = if (raw.startsWith("\"") && raw.endsWith("\"")) {
        runCatching { org.json.JSONObject("{\"v\":$raw}").getString("v") }.getOrDefault(raw)
    } else {
        raw
    }
    return runCatching {
        val arr = org.json.JSONArray(clean)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("courseName").trim()
                val url = o.optString("courseUrl").trim()
                if (name.isNotEmpty() && url.isNotEmpty()) add(name to url)
            }
        }
    }.getOrDefault(emptyList())
}

private fun buildCoursePostsJs(courseName: String, courseUrl: String): String {
    val safeName = org.json.JSONObject.quote(courseName)
    val safeUrl = org.json.JSONObject.quote(courseUrl)
    return """
(function() {
  try {
    var blockedHosts = ['accounts.google.com', 'workspace.google.com', 'myaccount.google.com', 'support.google.com', 'policies.google.com', 'about.google', 'play.google.com'];
    var posts = document.querySelectorAll('[data-stream-item-id], [role="article"]');
    var out = [];
    for (var p = 0; p < Math.min(posts.length, 8); p++) {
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
      out.push({ courseName: $safeName, courseUrl: $safeUrl, author: author, date: date, text: body, attachments: atts });
    }
    return JSON.stringify(out);
  } catch (e) {
    return '[]';
  }
})();
"""
}

private const val ASSIGNMENTS_EXTRACTOR_JS = """
(function() {
  try {
    var iconPrefix = /^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder|help_outline|info|more_vert)\s*/i;
    var junkExact = /^(Estigfend|Завантаження відомостей|More options|Інші дії|Додаткові дії)$/i;
    var junkTail = /(Estigfend|Завантаження відомостей).*$/i;
    var postedRegex = /^(опубліковано|posted|оновлено|edited)\b/i;
    var dateRegex = /(\d{1,2}:\d{2}|завтра|сьогодні|строк|термін|без строку|no due date|due|опубліковано|posted|січ|лют|бер|квіт|трав|черв|лип|серп|вер|жовт|лист|груд)/i;

    function collectParts(root) {
      var parts = [];
      if (!root) return parts;
      var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null, false);
      var node;
      while ((node = walker.nextNode())) {
        var el = node.parentElement;
        if (!el) continue;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'script' || tag === 'style' || tag === 'noscript') continue;
        if (el.closest('[aria-hidden="true"], .material-icons, .google-material-icons')) continue;
        var raw = (node.nodeValue || '').split('\n');
        for (var r = 0; r < raw.length; r++) {
          var s = raw[r].trim().replace(iconPrefix, '').replace(junkTail, '').trim();
          if (s.length > 0 && !junkExact.test(s)) {
            if (parts.length === 0 || parts[parts.length - 1] !== s) {
              parts.push(s);
            }
          }
        }
      }
      return parts;
    }

    var items = [];
    var seen = {};
    var links = document.querySelectorAll('a[href*="/c/"][href*="/a/"]');
    for (var i = 0; i < links.length; i++) {
      var a = links[i];
      var href = a.href || '';
      if (!href || seen[href]) continue;
      seen[href] = true;
      var card = a.closest('[role="listitem"]') || a.closest('li') || a.parentElement;
      var aParts = collectParts(a);
      var cardParts = collectParts(card);
      var lines = cardParts.length > 0 ? cardParts : aParts;
      if (lines.length === 0) continue;

      var title = aParts[0] || lines[0];
      var publishedDate = '';
      var due = '';
      var course = '';

      for (var j = 0; j < lines.length; j++) {
        var line = lines[j];
        if (line === title) continue;
        if (!publishedDate && postedRegex.test(line)) {
          publishedDate = line;
        } else if (!due && dateRegex.test(line)) {
          due = line;
        } else if (!course && !dateRegex.test(line)) {
          course = line;
        }
      }

      items.push({
        title: title,
        course: course || 'Google Classroom',
        publishedDate: publishedDate,
        due: due,
        url: href
      });
    }
    return JSON.stringify(items);
  } catch (e) {
    return '[]';
  }
})();
"""

private const val COURSES_LIST_JS = """
(function() {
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
    return JSON.stringify(courses);
  } catch (e) {
    return '[]';
  }
})();
"""
