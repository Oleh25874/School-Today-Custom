package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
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
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppRadius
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
        val needsFetch = current.description.isBlank() && current.attachments.isEmpty()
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
                            ClassroomTab.ASSIGNED -> stringResource(R.string.classroom_tab_assigned) to ChipTone.Info
                            ClassroomTab.MISSING -> stringResource(R.string.classroom_tab_missing) to ChipTone.Danger
                            ClassroomTab.DONE -> stringResource(R.string.classroom_tab_done) to ChipTone.Success
                            ClassroomTab.ANNOUNCEMENTS -> stringResource(R.string.classroom_tab_announcements) to ChipTone.Info
                        }
                        StatusChip(text = statusLabel, tone = tone)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Text(
                            text = assignment.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (assignment.publishedDate.isNotBlank()) {
                            Text(
                                text = assignment.publishedDate,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (assignment.dueText.isNotBlank() && assignment.dueText != assignment.publishedDate) {
                            Text(
                                text = assignment.dueText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                onExtracted = { json -> viewModel.onDetailExtracted(assignment.id, json) },
                onAuthRequired = { viewModel.onDetailAuthRequired() },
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HiddenDetailExtractor(
    url: String,
    onExtracted: (String) -> Unit,
    onAuthRequired: () -> Unit,
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    val lastUrl = remember { arrayOf<String?>(null) }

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
            if (lastUrl[0] == url) return@AndroidView
            lastUrl[0] = url
            handler.removeCallbacksAndMessages(null)
            var finished = false

            fun finishWith(json: String) {
                if (finished) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                onExtracted(json)
            }

            fun finishAuthRequired() {
                if (finished) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                onAuthRequired()
            }

            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    v: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val target = request?.url?.toString().orEmpty()
                    if ("accounts.google.com" in target) {
                        finishAuthRequired()
                        return true
                    }
                    return false
                }

                override fun onReceivedError(
                    v: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        finishWith("{}")
                    }
                }

                override fun onPageFinished(v: WebView?, loadedUrl: String?) {
                    if (finished) return
                    val currentUrl = loadedUrl.orEmpty()
                    if ("accounts.google.com" in currentUrl) {
                        finishAuthRequired()
                        return
                    }
                    if ("classroom.google.com" !in currentUrl) return

                    handler.removeCallbacksAndMessages(null)
                    fun attemptExtract(attempt: Int) {
                        if (finished) return
                        v?.evaluateJavascript(DETAIL_EXTRACTOR_JS) { json ->
                            val raw = json ?: "{}"
                            if (ClassroomViewModel.hasDetailContent(raw) || attempt >= 4) {
                                finishWith(raw)
                            } else {
                                handler.postDelayed({ attemptExtract(attempt + 1) }, 1200L)
                            }
                        }
                    }
                    handler.postDelayed({ attemptExtract(1) }, 1400L)
                }
            }
            handler.postDelayed({ finishWith("{}") }, 15_000L)
            view.loadUrl(url)
        },
    )
}

private const val DETAIL_EXTRACTOR_JS = """
(function() {
  try {
    var main = document.querySelector('main, [role="main"]') || document.body;
    var iconRegex = /^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder|help_outline|info|more_vert|close|arrow_back|person|attach_file|send|add|check)$/i;
    var postedRegex = /^(опубліковано|posted|оновлено|edited)\b/i;
    var dueRegex = /^(строк|термін|без строку|no due date|due|здати до)\b/i;
    var pointsRegex = /^\d+\s*(балів|бал|бали|points|pts)$/i;
    var uiNoiseRegex = /^(ваша робота|your work|призначено|assigned|здано|turned in|пропущено|missing|додати або створити|add or create|позначити як виконане|mark as done|здати|turn in|коментарі курсу|class comments|додати коментар(\s+курсу)?|add class comment|приватні коментарі|private comments|додати приватний коментар|add private comment|деталі завдання|assignment details|завантаження відомостей|estigfend|поділитися|share|копіювати посилання|copy link|без оцінки|ungraded|інші дії|more options|головне меню|main menu|додатки google|google apps)$/i;

    var titleEl = main.querySelector('h1, [role="heading"][aria-level="1"]');
    var title = titleEl ? (titleEl.innerText || '').trim().split('\n')[0].trim() : '';

    var courseName = '';
    var courseLinks = document.querySelectorAll('a[href*="/c/"]');
    for (var c = 0; c < courseLinks.length; c++) {
      var chref = courseLinks[c].href || '';
      if (chref.indexOf('/a/') !== -1) continue;
      var cname = (courseLinks[c].innerText || '').trim().split('\n')[0].trim();
      if (cname && !/^(classroom|головна|home|календар|calendar)$/i.test(cname)) {
        courseName = cname;
        break;
      }
    }

    var attachments = [];
    var seen = {};
    var attTitles = {};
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
      var imgEl = a.querySelector('img[alt]');
      var imgAlt = imgEl ? (imgEl.getAttribute('alt') || '') : '';
      var rawAttTitle = (a.getAttribute('aria-label') || a.getAttribute('title') || a.innerText || imgAlt || '').trim().split('\n')[0].trim();
      var low = rawAttTitle.toLowerCase();
      var skipTitle = false;
      for (var k = 0; k < blockedTitles.length; k++) {
        if (low === blockedTitles[k]) { skipTitle = true; break; }
      }
      if (skipTitle || !rawAttTitle) continue;
      seen[href] = true;
      attTitles[rawAttTitle] = true;
      var innerFirst = (a.innerText || '').trim().split('\n')[0].trim();
      if (innerFirst) attTitles[innerFirst] = true;
      attachments.push({ title: rawAttTitle, url: href });
    }

    var publishedDate = '';
    var dueText = '';
    var descParts = [];
    var seenDesc = {};
    var hitCommentsOrWork = false;
    var lastShortMetaCandidate = '';

    var walker = document.createTreeWalker(main, NodeFilter.SHOW_TEXT, null, false);
    var node;
    while ((node = walker.nextNode())) {
      var el = node.parentElement;
      if (!el) continue;
      var tag = (el.tagName || '').toLowerCase();
      if (tag === 'script' || tag === 'style' || tag === 'noscript') continue;
      if (el.closest('[aria-hidden="true"], .material-icons, .google-material-icons')) continue;
      if (el.closest('nav, header, footer, [role="navigation"], [role="banner"], button, [role="button"], [role="textbox"], input, textarea, [contenteditable="true"]')) continue;
      if (titleEl && titleEl.contains(el)) continue;
      if (el.closest('a[href]')) continue;

      var lines = (node.nodeValue || '').split('\n');
      for (var l = 0; l < lines.length; l++) {
        var t = lines[l].trim();
        if (!t || t.length < 2) continue;
        if (iconRegex.test(t)) continue;
        if (t === title || t === courseName || attTitles[t]) continue;

        if (/^(ваша робота|your work|коментарі курсу|class comments|приватні коментарі|private comments)/i.test(t)) {
          hitCommentsOrWork = true;
          continue;
        }
        if (hitCommentsOrWork) continue;

        if (uiNoiseRegex.test(t) || pointsRegex.test(t)) continue;

        if (postedRegex.test(t)) {
          if (!publishedDate) publishedDate = t;
          if (lastShortMetaCandidate && descParts.length > 0 && descParts[descParts.length - 1] === lastShortMetaCandidate) {
            descParts.pop();
          }
          lastShortMetaCandidate = '';
          continue;
        }
        if (/^•\s*(опубліковано|posted)/i.test(t)) {
          var cleanPub = t.replace(/^•\s*/, '').trim();
          if (!publishedDate) publishedDate = cleanPub;
          if (lastShortMetaCandidate && descParts.length > 0 && descParts[descParts.length - 1] === lastShortMetaCandidate) {
            descParts.pop();
          }
          lastShortMetaCandidate = '';
          continue;
        }
        if (dueRegex.test(t)) {
          if (!dueText) dueText = t;
          continue;
        }

        if (!seenDesc[t]) {
          seenDesc[t] = true;
          descParts.push(t);
          lastShortMetaCandidate = (t.length < 60 && !/[.!?:]/.test(t)) ? t : '';
        }
      }
    }

    return JSON.stringify({
      title: title,
      courseName: courseName,
      publishedDate: publishedDate,
      dueText: dueText,
      description: descParts.join('\n').trim(),
      attachments: attachments
    });
  } catch (e) {
    return '{"title":"","courseName":"","publishedDate":"","dueText":"","description":"","attachments":[]}';
  }
})();
"""
