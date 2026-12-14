package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel

/**
 * Прихований WebView-екстрактор деталей окремого завдання Google Classroom.
 * Повністю ізольований від шкільного щоденника, використовує сесію WebView [CookieManager].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenDetailExtractor(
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
            CookieManager.getInstance().flush()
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
      var imgEl = a.querySelector('img[alt], img[src]');
      var imgAlt = imgEl ? (imgEl.getAttribute('alt') || '') : '';
      var thumbUrl = imgEl ? (imgEl.src || '') : '';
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
      attachments.push({ title: rawAttTitle, url: href, thumbnailUrl: thumbUrl });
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
