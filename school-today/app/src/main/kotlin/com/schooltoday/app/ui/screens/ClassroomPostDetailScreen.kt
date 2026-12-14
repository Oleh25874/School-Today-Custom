package com.schooltoday.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Нативний екран деталей звичайного допису / оголошення зі стрічки курсу Google Classroom:
 * - DetailTopBar + кнопка відкриття курсу у веб-версії
 * - Автор (аватар з ініціалами + ім'я) та відформатована дата
 * - Повний необрізаний текст допису з клікабельними посиланнями
 * - Галерея прикріплених зображень (відкриваються на весь екран)
 * - Список прикріплених файлів/документів/посилань (відкриваються у переглядачі або Meet)
 */
@Composable
fun ClassroomPostDetailScreen(
    courseId: String,
    postId: String,
    onBack: () -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassroomViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val course = state.courseById(courseId)
    val post = state.postById(courseId, postId)
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val openLink: (url: String, title: String) -> Unit = { url, title ->
        if (ClassroomUrlUtils.isMeetUrl(url) || ClassroomUrlUtils.isIntentScheme(url)) {
            ClassroomUrlUtils.launchExternalUrl(context, url)
        } else {
            onOpenWeb(url, title)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = course?.title ?: stringResource(R.string.classroom_post_title),
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            if (course != null && course.courseUrl.isNotBlank()) {
                IconButton(onClick = { onOpenWeb(course.courseUrl, course.title) }) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = stringResource(R.string.classroom_open_web),
                    )
                }
            }
        }

        if (post == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(Spacing.screenHorizontal),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.classroom_post_not_found),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = streamInitialsOf(post.author),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        if (post.author.isNotBlank()) {
                            Text(
                                text = post.author,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (post.dateText.isNotBlank()) {
                            Text(
                                text = post.dateText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (post.title.isNotBlank()) {
                    Text(
                        text = post.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (post.text.isNotBlank()) {
                    val linkColor = MaterialTheme.colorScheme.primary
                    val postTitleFallback = course?.title ?: stringResource(R.string.classroom_post_title)
                    val annotatedBody = remember(post.text, linkColor) {
                        buildLinkifiedText(
                            text = post.text,
                            linkColor = linkColor,
                            onLinkClick = { url -> openLink(url, postTitleFallback) },
                        )
                    }
                    AppCard(
                        contentPadding = PaddingValues(AppSpacing.lg),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = annotatedBody,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                if (post.imageUrls.isNotEmpty()) {
                    StreamImagesGallery(
                        imageUrls = post.imageUrls,
                        onOpenImage = { url -> previewImageUrl = url },
                    )
                }

                if (post.attachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Text(
                            text = stringResource(R.string.classroom_attachments_header),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        post.attachments.forEach { attachment ->
                            AttachmentCard(
                                attachment = attachment,
                                onClick = { openLink(attachment.url, attachment.title) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.xl))
            }
        }
    }

    val activeImage = previewImageUrl
    if (activeImage != null) {
        FullScreenImageDialog(
            imageUrl = activeImage,
            onDismiss = { previewImageUrl = null },
            onOpenInBrowser = {
                previewImageUrl = null
                openLink(activeImage, course?.title.orEmpty())
            },
        )
    }
}

private val URL_REGEX = Regex("""https?://[^\s<>"')\]}]+""", RegexOption.IGNORE_CASE)

private fun buildLinkifiedText(
    text: String,
    linkColor: androidx.compose.ui.graphics.Color,
    onLinkClick: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in URL_REGEX.findAll(text)) {
        val start = match.range.first
        val end = match.range.last + 1
        if (start > cursor) {
            append(text.substring(cursor, start))
        }
        val rawUrl = match.value.trimEnd('.', ',', ';', '!', '?')
        val trailingCount = match.value.length - rawUrl.length
        pushLink(
            LinkAnnotation.Clickable(
                tag = rawUrl,
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                    ),
                ),
                linkInteractionListener = { onLinkClick(rawUrl) },
            ),
        )
        append(rawUrl)
        pop()
        if (trailingCount > 0) {
            append(match.value.takeLast(trailingCount))
        }
        cursor = end
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
