package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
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

    LaunchedEffect(assignmentId) {
        if (assignment != null && assignment.description.isBlank() && assignment.attachments.isEmpty()) {
            viewModel.setDetailLoading(true)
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
                                modifier = Modifier.padding(
                                    horizontal = AppSpacing.sm,
                                    vertical = AppSpacing.xs,
                                ),
                            )
                        }

                        val (statusLabel, tone) = when (assignment.tab) {
                            ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_tab_assigned) to ChipTone.Info
                            ClassroomTab.MISSING -> stringResource(R.string.classroom_tab_missing) to ChipTone.Danger
                            ClassroomTab.DONE -> stringResource(R.string.classroom_tab_done) to ChipTone.Success
                            ClassroomTab.ANNOUNCEMENTS -> stringResource(R.string.classroom_tab_announcements) to ChipTone.Info
                            ClassroomTab.MEET -> stringResource(R.string.classroom_tab_meet) to ChipTone.Info
                        }
                        StatusChip(text = statusLabel, tone = tone)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Text(
                            text = assignment.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (assignment.dueText.isNotBlank()) {
                            Text(
                                text = assignment.dueText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Card(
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

                    Button(
                        onClick = { onOpenWeb(assignment.url, assignment.title) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSize.primaryButtonHeight),
                        shape = RoundedCornerShape(AppRadius.control),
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
                onExtracted = { json -> viewModel.onDetailExtracted(assignment.id, json) },
            )
        }
    }
}

@Composable
private fun AttachmentCard(
    attachment: ClassroomAttachment,
    onClick: () -> Unit,
) {
    val (icon, typeLabel) = attachmentMeta(attachment.type)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(AppRadius.control),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.minTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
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
    ClassroomAttachmentType.LINK -> Icons.Outlined.Link to stringResource(R.string.classroom_type_link)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HiddenDetailExtractor(
    url: String,
    onExtracted: (String) -> Unit,
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }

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
            view.webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView?, loadedUrl: String?) {
                    handler.postDelayed({
                        v?.evaluateJavascript(DETAIL_EXTRACTOR_JS) { json ->
                            onExtracted(json ?: "{}")
                        }
                    }, 1600L)
                }
            }
            view.loadUrl(url)
        },
    )
}

private const val DETAIL_EXTRACTOR_JS = """
(function() {
  try {
    var main = document.querySelector('main') || document.body;
    var descNodes = main.querySelectorAll('[dir="auto"], [data-message-id], p');
    var bestDesc = '';
    for (var i = 0; i < descNodes.length; i++) {
      var t = (descNodes[i].innerText || '').trim();
      if (t.length > bestDesc.length && t.length < 4000) {
        bestDesc = t;
      }
    }
    var attachments = [];
    var seen = {};
    var blockedHosts = ['accounts.google.com', 'workspace.google.com', 'myaccount.google.com', 'support.google.com', 'policies.google.com', 'about.google', 'play.google.com'];
    var blockedTitles = ['додатки google', 'google apps', 'головне меню', 'main menu', 'classroom', 'надіслати відгук', 'довідка'];
    var links = main.querySelectorAll('a[href]');
    for (var j = 0; j < links.length; j++) {
      var a = links[j];
      var href = a.href || '';
      if (!href || seen[href]) continue;
      if (href.indexOf('http') !== 0) continue;
      if (href.indexOf('classroom.google.com') !== -1 && href.indexOf('/drive') === -1) continue;
      var skipHost = false;
      for (var h = 0; h < blockedHosts.length; h++) {
        if (href.indexOf(blockedHosts[h]) !== -1) { skipHost = true; break; }
      }
      if (skipHost) continue;
      var title = (a.getAttribute('aria-label') || a.innerText || '').trim().split('\n')[0];
      var low = title.toLowerCase();
      var skipTitle = false;
      for (var k = 0; k < blockedTitles.length; k++) {
        if (low === blockedTitles[k]) { skipTitle = true; break; }
      }
      if (skipTitle || !title) continue;
      seen[href] = true;
      attachments.push({ title: title, url: href });
    }
    return JSON.stringify({ description: bestDesc, attachments: attachments });
  } catch (e) {
    return '{"description":"","attachments":[]}';
  }
})();
"""
