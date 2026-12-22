package com.schooltoday.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomCourse
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.model.CourseSectionTab
import com.schooltoday.app.model.StreamPost
import com.schooltoday.app.model.StreamPostType
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.EmptyState
import com.schooltoday.app.ui.components.RemoteImage
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.components.liquidGlassSurface
import com.schooltoday.app.ui.theme.AppDesignStyle
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Екран конкретного курсу Google Classroom:
 * - Верхня панель з кнопкою «←», Meet (якщо є), оновленням та відкриттям у веб-версії
 * - Вкладка «Потік»: банер курсу + хронологічна стрічка оголошень (текст, inline-фото, файли) і постів-завдань
 * - Вкладка «Завдання»: відфільтровані завдання курсу зі статусами (Призначено / Здано / Пропущено) та дедлайнами
 * - Нижній перемикач вкладок (Потік / Завдання) у зоні великого пальця
 */
@Composable
fun ClassroomCourseScreen(
    courseId: String,
    onBack: () -> Unit,
    onOpenAssignment: (ClassroomAssignment) -> Unit,
    onOpenPost: (courseId: String, post: StreamPost) -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val course = remember(state.courses, courseId) { state.courseById(courseId) }
    val streamPosts = remember(state.streamsByCourse, courseId) { state.streamForCourse(courseId) }
    val courseAssignments = remember(state.assignments, state.streamsByCourse, courseId) {
        state.assignmentsForCourse(courseId)
    }

    var selectedSection by rememberSaveable(courseId) { mutableStateOf(CourseSectionTab.STREAM) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(courseId) {
        viewModel.openCourse(courseId)
    }

    LaunchedEffect(courseId, selectedSection) {
        if (selectedSection == CourseSectionTab.CLASSWORK) {
            viewModel.refreshCourseClasswork()
        }
    }

    val isSyncing = when (selectedSection) {
        CourseSectionTab.STREAM -> state.isSyncingStream
        CourseSectionTab.CLASSWORK -> state.isSyncingClasswork
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailTopBar(
                    title = course?.title ?: stringResource(R.string.tab_classroom),
                    onBack = onBack,
                    modifier = Modifier.weight(1f),
                )
                if (course != null) {
                    IconButton(
                        onClick = {
                            when (selectedSection) {
                                CourseSectionTab.STREAM -> viewModel.refreshCourseStream()
                                CourseSectionTab.CLASSWORK -> viewModel.refreshCourseClasswork()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.classroom_refresh),
                        )
                    }
                    IconButton(
                        onClick = { onOpenWeb(course.courseUrl, course.title) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = stringResource(R.string.classroom_open_web),
                        )
                    }
                }
            }

            if (isSyncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (state.needsLogin) {
                ClassroomLoginPrompt(
                    onLogin = {
                        onOpenWeb(
                            course?.courseUrl ?: "https://classroom.google.com/u/0/h",
                            course?.title ?: "",
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.lg),
                )
            } else if (course == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(Spacing.screenHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.classroom_course_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Crossfade(
                    targetState = selectedSection,
                    animationSpec = tween(durationMillis = 180),
                    label = "course_section_crossfade",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { section ->
                    when (section) {
                        CourseSectionTab.STREAM -> {
                            val assignmentStatusByUrl = remember(courseAssignments) {
                                courseAssignments.associate {
                                    ClassroomViewModel.normalizeAssignmentKey(it.url) to it.tab
                                }
                            }
                            CourseStreamList(
                                course = course,
                                posts = streamPosts,
                                assignmentStatusByUrl = assignmentStatusByUrl,
                                isSyncing = state.isSyncingStream,
                                onOpenMeet = { ClassroomUrlUtils.launchExternalUrl(context, course.meetUrl) },
                                onOpenPost = { post -> onOpenPost(course.id, post) },
                                onOpenImage = { url -> previewImageUrl = url },
                                onOpenAttachment = { att ->
                                    if (ClassroomUrlUtils.isMeetUrl(att.url) ||
                                        ClassroomUrlUtils.isIntentScheme(att.url)
                                    ) {
                                        ClassroomUrlUtils.launchExternalUrl(context, att.url)
                                    } else {
                                        onOpenWeb(att.url, att.title)
                                    }
                                },
                                onOpenStreamAssignment = { post ->
                                    if (post.assignmentUrl.isNotBlank()) {
                                        val assignment = viewModel.ensureAssignmentForStreamPost(post, course.title)
                                        onOpenAssignment(assignment)
                                    } else {
                                        onOpenPost(course.id, post)
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        CourseSectionTab.CLASSWORK -> {
                            CourseClassworkList(
                                assignments = courseAssignments,
                                isSyncing = state.isSyncingClasswork,
                                onOpenAssignment = onOpenAssignment,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                CourseBottomSwitcher(
                    selected = selectedSection,
                    onSelect = { selectedSection = it },
                )
            }
        }

        if (course != null) {
            val scrapeMode = when (selectedSection) {
                CourseSectionTab.STREAM -> ClassroomScrapeMode.CourseStream(
                    courseId = course.id,
                    courseUrl = course.courseUrl,
                )
                CourseSectionTab.CLASSWORK -> ClassroomScrapeMode.CourseClasswork(
                    courseId = course.id,
                    classworkUrl = buildClassworkUrl(course.courseUrl),
                )
            }
            val trigger = when (selectedSection) {
                CourseSectionTab.STREAM -> state.streamSyncTrigger
                CourseSectionTab.CLASSWORK -> state.classworkSyncTrigger
            }
            HiddenClassroomScraper(
                mode = scrapeMode,
                syncTrigger = trigger,
                onLoginRequired = { viewModel.onLoginRequired() },
                onExtracted = { json ->
                    when (selectedSection) {
                        CourseSectionTab.STREAM -> viewModel.onCourseStreamExtracted(course.id, json)
                        CourseSectionTab.CLASSWORK -> viewModel.onCourseClassworkExtracted(course.id, json)
                    }
                },
                onTimeout = {
                    when (selectedSection) {
                        CourseSectionTab.STREAM -> viewModel.onStreamTimeout()
                        CourseSectionTab.CLASSWORK -> viewModel.onClassworkTimeout()
                    }
                },
            )
        }
    }

    val activeImage = previewImageUrl
    if (activeImage != null) {
        FullScreenImageDialog(
            imageUrl = activeImage,
            onDismiss = { previewImageUrl = null },
            onOpenInBrowser = {
                previewImageUrl = null
                onOpenWeb(activeImage, course?.title.orEmpty())
            },
        )
    }
}

private fun buildClassworkUrl(courseUrl: String): String {
    val clean = courseUrl.trimEnd('/')
    return if ("/c/" in clean) {
        "${clean.replace("/c/", "/w/")}/t/all"
    } else {
        clean
    }
}

@Composable
private fun CourseStreamList(
    course: ClassroomCourse,
    posts: List<StreamPost>,
    assignmentStatusByUrl: Map<String, ClassroomTab>,
    isSyncing: Boolean,
    onOpenMeet: () -> Unit,
    onOpenPost: (StreamPost) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenAttachment: (ClassroomAttachment) -> Unit,
    onOpenStreamAssignment: (StreamPost) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = AppSpacing.sm,
            bottom = AppSpacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        item(key = "course_header_banner") {
            CourseDetailBanner(
                course = course,
                onOpenMeet = onOpenMeet,
            )
        }

        if (posts.isEmpty() && !isSyncing) {
            item(key = "stream_empty") {
                EmptyState(
                    icon = Icons.Outlined.Forum,
                    title = stringResource(R.string.classroom_stream_empty_title),
                    body = stringResource(R.string.classroom_stream_empty_body),
                    modifier = Modifier.padding(top = AppSpacing.xl),
                )
            }
        } else {
            items(
                items = posts,
                key = { it.id },
            ) { post ->
                when (post.type) {
                    StreamPostType.ASSIGNMENT -> {
                        val resolvedStatus = assignmentStatusByUrl[
                            ClassroomViewModel.normalizeAssignmentKey(post.assignmentUrl),
                        ] ?: post.status ?: ClassroomTab.ASSIGNED
                        StreamAssignmentCard(
                            post = post,
                            status = resolvedStatus,
                            onClick = { onOpenStreamAssignment(post) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    StreamPostType.ANNOUNCEMENT -> {
                        StreamAnnouncementCard(
                            post = post,
                            onClick = { onOpenPost(post) },
                            onOpenImage = onOpenImage,
                            onOpenAttachment = onOpenAttachment,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseDetailBanner(
    course: ClassroomCourse,
    onOpenMeet: () -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    val shape = RoundedCornerShape(spec.cardRadius)
    val palette = courseBannerColors(course.bannerColorIndex)

    val borderMod = if (spec.borderBrush != null) {
        Modifier.border(spec.borderWidth, spec.borderBrush, shape)
    } else {
        Modifier.border(spec.borderWidth, Color.White.copy(alpha = 0.14f), shape)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(colors = listOf(palette.first, palette.second)))
            .liquidGlassSurface(
                enabled = spec.style == AppDesignStyle.LIQUID_GLASS,
                cornerRadius = spec.cardRadius,
                isDark = true,
            )
            .then(borderMod),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.height * 0.9f,
                center = Offset(size.width * 0.92f, size.height * 0.15f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (course.subtitle.isNotBlank()) {
                    Text(
                        text = course.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (course.teacherName.isNotBlank()) {
                    Text(
                        text = course.teacherName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (course.meetUrl.isNotBlank()) {
                Surface(
                    onClick = onOpenMeet,
                    shape = RoundedCornerShape(spec.badgeRadius),
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = AppSpacing.md,
                            vertical = AppSpacing.sm,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.classroom_meet_join),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamAssignmentCard(
    post: StreamPost,
    status: ClassroomTab,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (statusLabel, tone) = when (status) {
        ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_status_assigned) to ChipTone.Info
        ClassroomTab.MISSING -> stringResource(R.string.classroom_status_missing) to ChipTone.Danger
        ClassroomTab.DONE -> stringResource(R.string.classroom_status_done) to ChipTone.Success
    }

    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Assignment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.classroom_new_assignment_prefix),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    StatusChip(text = statusLabel, tone = tone)
                }
                Text(
                    text = post.title.ifBlank { post.text },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOf(post.author, post.dateText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamAnnouncementCard(
    post: StreamPost,
    onClick: () -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenAttachment: (ClassroomAttachment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLongText = post.text.length > 260 || post.text.count { it == '\n' } >= 5
    val initials = streamInitialsOf(post.author)

    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (post.author.isNotBlank()) {
                        Text(
                            text = post.author,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (post.dateText.isNotBlank()) {
                        Text(
                            text = post.dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (post.text.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(
                        text = post.text,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (!isLongText) Int.MAX_VALUE else 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isLongText) {
                        Text(
                            text = stringResource(R.string.classroom_read_more),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (post.imageUrls.isNotEmpty()) {
                StreamImagesGallery(
                    imageUrls = post.imageUrls,
                    onOpenImage = onOpenImage,
                )
            }

            if (post.attachments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    post.attachments.forEach { att ->
                        StreamAttachmentChip(
                            attachment = att,
                            onClick = { onOpenAttachment(att) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StreamImagesGallery(
    imageUrls: List<String>,
    onOpenImage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (imageUrls.isEmpty()) return
    val spec = LocalAppDesignSpec.current
    val imgShape = RoundedCornerShape(spec.controlRadius)

    if (imageUrls.size == 1) {
        val imgUrl = ClassroomUrlUtils.upgradeClassroomImageUrl(imageUrls[0])
        RemoteImage(
            url = imgUrl,
            contentDescription = stringResource(R.string.classroom_image_preview),
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .height(184.dp)
                .clip(imgShape)
                .border(spec.borderWidth, spec.borderColor, imgShape)
                .clickable { onOpenImage(imgUrl) },
        )
    } else {
        val listState = rememberLazyListState()
        val currentPage by remember(imageUrls.size) {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                val idx = if (firstVisible != null && firstVisible.offset < -firstVisible.size / 2) {
                    firstVisible.index + 1
                } else {
                    listState.firstVisibleItemIndex
                }
                idx.coerceIn(0, imageUrls.lastIndex) + 1
            }
        }

        Box(modifier = modifier.fillMaxWidth()) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                itemsIndexed(
                    items = imageUrls,
                    key = { index, url -> "${index}_$url" },
                ) { _, rawImgUrl ->
                    val imgUrl = ClassroomUrlUtils.upgradeClassroomImageUrl(rawImgUrl)
                    RemoteImage(
                        url = imgUrl,
                        contentDescription = stringResource(R.string.classroom_image_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillParentMaxWidth(0.88f)
                            .height(184.dp)
                            .clip(imgShape)
                            .border(spec.borderWidth, spec.borderColor, imgShape)
                            .clickable { onOpenImage(imgUrl) },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(spec.badgeRadius),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(AppSpacing.sm),
            ) {
                Text(
                    text = "$currentPage / ${imageUrls.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.padding(
                        horizontal = AppSpacing.sm,
                        vertical = AppSpacing.xs,
                    ),
                )
            }
        }
    }
}

@Composable
private fun StreamAttachmentChip(
    attachment: ClassroomAttachment,
    onClick: () -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(spec.badgeRadius),
        color = spec.surfaceNestedColor,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Icon(
                imageVector = streamAttachmentIcon(attachment.type),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = attachment.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun streamAttachmentIcon(type: ClassroomAttachmentType): ImageVector = when (type) {
    ClassroomAttachmentType.SLIDES -> Icons.Outlined.Slideshow
    ClassroomAttachmentType.DOCS -> Icons.Outlined.Description
    ClassroomAttachmentType.PDF -> Icons.Outlined.PictureAsPdf
    ClassroomAttachmentType.FORM -> Icons.Outlined.Quiz
    ClassroomAttachmentType.VIDEO -> Icons.Outlined.PlayCircleOutline
    ClassroomAttachmentType.IMAGE -> Icons.Outlined.Image
    ClassroomAttachmentType.LINK -> Icons.Outlined.Link
}

@Composable
private fun CourseClassworkList(
    assignments: List<ClassroomAssignment>,
    isSyncing: Boolean,
    onOpenAssignment: (ClassroomAssignment) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (assignments.isEmpty() && !isSyncing) {
        Box(
            modifier = modifier.padding(horizontal = Spacing.screenHorizontal),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.AutoMirrored.Outlined.Assignment,
                title = stringResource(R.string.classroom_classwork_empty_title),
                body = stringResource(R.string.classroom_classwork_empty_body),
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = AppSpacing.sm,
            bottom = AppSpacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        items(
            items = assignments,
            key = { it.id },
        ) { assignment ->
            CourseAssignmentCard(
                assignment = assignment,
                onClick = { onOpenAssignment(assignment) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun CourseAssignmentCard(
    assignment: ClassroomAssignment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(
        onClick = onClick,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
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
                val (statusLabel, tone) = when (assignment.tab) {
                    ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_status_assigned) to ChipTone.Info
                    ClassroomTab.MISSING -> stringResource(R.string.classroom_status_missing) to ChipTone.Danger
                    ClassroomTab.DONE -> stringResource(R.string.classroom_status_done) to ChipTone.Success
                }
                StatusChip(text = statusLabel, tone = tone)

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
private fun CourseBottomSwitcher(
    selected: CourseSectionTab,
    onSelect: (CourseSectionTab) -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    if (spec.floatingNavBar) {
        val capsuleShape = RoundedCornerShape(28.dp)
        val borderMod = if (spec.borderBrush != null) {
            Modifier.border(spec.borderWidth, spec.borderBrush, capsuleShape)
        } else {
            Modifier.border(spec.borderWidth, spec.borderColor, capsuleShape)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
        ) {
            Surface(
                color = spec.surfaceColor,
                contentColor = spec.textPrimary,
                shape = capsuleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(capsuleShape)
                    .liquidGlassSurface(
                        enabled = true,
                        cornerRadius = 28.dp,
                        isDark = spec.isDark,
                    )
                    .then(borderMod),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xs),
                ) {
                    CourseSwitcherItems(selected = selected, onSelect = onSelect)
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (spec.style == AppDesignStyle.EDITORIAL) {
                HorizontalDivider(thickness = spec.borderWidth, color = spec.borderColor)
            }
            NavigationBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = if (spec.style == AppDesignStyle.EDITORIAL) {
                    spec.surfaceColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            ) {
                CourseSwitcherItems(selected = selected, onSelect = onSelect)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CourseSwitcherItems(
    selected: CourseSectionTab,
    onSelect: (CourseSectionTab) -> Unit,
) {
    NavigationBarItem(
        selected = selected == CourseSectionTab.STREAM,
        onClick = { onSelect(CourseSectionTab.STREAM) },
        icon = {
            Icon(
                imageVector = if (selected == CourseSectionTab.STREAM) {
                    Icons.Filled.Forum
                } else {
                    Icons.Outlined.Forum
                },
                contentDescription = null,
            )
        },
        label = {
            Text(
                text = stringResource(R.string.classroom_section_stream),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
    NavigationBarItem(
        selected = selected == CourseSectionTab.CLASSWORK,
        onClick = { onSelect(CourseSectionTab.CLASSWORK) },
        icon = {
            Icon(
                imageVector = if (selected == CourseSectionTab.CLASSWORK) {
                    Icons.AutoMirrored.Filled.Assignment
                } else {
                    Icons.AutoMirrored.Outlined.Assignment
                },
                contentDescription = null,
            )
        },
        label = {
            Text(
                text = stringResource(R.string.classroom_section_classwork),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

internal fun streamInitialsOf(name: String): String = name
    .trim()
    .split(Regex("\\s+"))
    .filter { it.isNotEmpty() }
    .take(2)
    .map { it.first().uppercaseChar() }
    .joinToString("")
    .ifBlank { "C" }

@Composable
internal fun FullScreenImageDialog(
    imageUrl: String,
    onDismiss: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    val highResUrl = remember(imageUrl) {
        ClassroomUrlUtils.upgradeClassroomImageUrl(imageUrl)
    }
    var scale by remember(highResUrl) { mutableFloatStateOf(1f) }
    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = tween(durationMillis = 160),
        label = "fullscreen_image_zoom",
    )
    var offset by remember(highResUrl) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(highResUrl) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(highResUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            val maxX = size.width * (nextScale - 1f) / 2f
                            val maxY = size.height * (nextScale - 1f) / 2f
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
        ) {
            RemoteImage(
                url = highResUrl,
                contentDescription = stringResource(R.string.classroom_image_preview),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.lg)
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(AppSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White,
                    )
                }
                IconButton(onClick = onOpenInBrowser) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = stringResource(R.string.classroom_open_in_browser),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}
