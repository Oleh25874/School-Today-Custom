package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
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

private const val DETAIL_POLL_INTERVAL_MS = 75L
private const val DETAIL_MAX_ATTEMPTS = 60
private const val DETAIL_POST_FINISH_TIMEOUT_MS = 4_500L
private const val DETAIL_OVERALL_TIMEOUT_MS = 10_000L

/**
 * Прихований WebView-екстрактор деталей окремого завдання Google Classroom.
 * Повністю ізольований від шкільного щоденника, використовує спільний прогрітий WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenDetailExtractor(
    url: String,
    syncTrigger: Int = 0,
    onExtracted: (String) -> Unit,
    onAuthRequired: () -> Unit,
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    val lastKey = remember { arrayOf<String?>(null) }
    val activeToken = remember { intArrayOf(0) }

    val webView = remember { SharedClassroomScraperWebView.acquire(context) }

    DisposableEffect(Unit) {
        onDispose {
            handler.removeCallbacksAndMessages(null)
            SharedClassroomScraperWebView.release(webView, activeToken[0])
        }
    }

    val requestKey = "$url#$syncTrigger"

    AndroidView(
        factory = { webView },
        modifier = Modifier
            .size(1.dp)
            .alpha(0f),
        update = { view ->
            if (lastKey[0] == requestKey) return@AndroidView
            lastKey[0] = requestKey
            handler.removeCallbacksAndMessages(null)
            view.stopLoading()
            val token = SharedClassroomScraperWebView.nextRequestToken()
            activeToken[0] = token
            var finished = false

            fun isStale(): Boolean = finished || !SharedClassroomScraperWebView.isCurrentToken(token)

            fun finishWith(json: String) {
                if (isStale()) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                onExtracted(json)
            }

            fun finishAuthRequired() {
                if (isStale()) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                onAuthRequired()
            }

            view.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    v: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? = SharedClassroomScraperWebView.shouldInterceptRequest(request)

                override fun shouldOverrideUrlLoading(
                    v: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    if (isStale()) return true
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
                    if (isStale()) return
                    val currentUrl = loadedUrl.orEmpty()
                    if ("accounts.google.com" in currentUrl) {
                        finishAuthRequired()
                        return
                    }
                    if ("classroom.google.com" !in currentUrl) return

                    handler.removeCallbacksAndMessages(null)
                    fun attemptExtract(attempt: Int) {
                        if (isStale()) return
                        v?.evaluateJavascript(DETAIL_EXTRACTOR_JS) { json ->
                            if (isStale()) return@evaluateJavascript
                            val raw = json ?: "{}"
                            if (ClassroomViewModel.hasDetailContent(raw) || attempt >= DETAIL_MAX_ATTEMPTS) {
                                finishWith(raw)
                            } else {
                                handler.postDelayed({ attemptExtract(attempt + 1) }, DETAIL_POLL_INTERVAL_MS)
                            }
                        }
                    }
                    attemptExtract(1)
                    handler.postDelayed({ finishWith("{}") }, DETAIL_POST_FINISH_TIMEOUT_MS)
                }
            }
            handler.postDelayed({ finishWith("{}") }, DETAIL_OVERALL_TIMEOUT_MS)
            view.loadUrl(url)
        },
    )
}

private const val DETAIL_EXTRACTOR_JS = """
(function() {
  try {
    var main = document.querySelector('main, [role="main"]') || document.body;
    var iconRegex = /^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder|help_outline|info|more_vert|close|arrow_back|person|attach_file|send|add|check)$/i;
    var postedRegex = /^(опубліковано|posted|оновлено|edited|створено|created)\b/i;
    var dueRegex = /^(дата здачі|строк|термін|без строку|no due date|due|здати до)\b/i;
    var pointsRegex = /^(\d+(?:\/\d+)?\s*(балів|бал|бали|points|pts)|без оцінки|ungraded)$/i;
    var statusTitleNoise = /^(виконано|здано|призначено|пропущено|оцінено|ваша робота|turned in|done|assigned|missing|graded|your work|деталі завдання|assignment details|classroom)$/i;
    var assignmentActionLine = /(публікує|опублікува[вл]?|posted|дода[вл]?)\s+(нове\s+|новий\s+)?(завдання|матеріал|запитання|assignment|material|question)/i;
    var uiNoiseRegex = /^(ваша робота|your work|призначено|assigned|здано|turned in|виконано|done|оцінено|graded|пропущено|missing|видалені|deleted|додати або створити|add or create|позначити як виконане|mark as done|здати|turn in|коментарі курсу|class comments|немає коментарів(\s+до\s+курсу)?|no class comments|додати коментар(\s+курсу)?|add class comment|приватні коментарі|private comments|додати приватний коментар|add private comment|деталі завдання|assignment details|завантаження відомостей|estigfend|поділитися|share|копіювати посилання|copy link|інші дії|more options|головне меню|main menu|додатки google|google apps|google форми|google forms|google документи|google docs|google презентації|google slides|google таблиці|google sheets|google диск|google drive|pdf|зображення|image|відео|video|–|—|-)$/i;

    var titleEl = null;
    var title = '';
    var headingCandidates = main.querySelectorAll('h1, [role="heading"][aria-level="1"], h2, [role="heading"][aria-level="2"]');
    for (var hi = 0; hi < headingCandidates.length; hi++) {
      var candEl = headingCandidates[hi];
      var candText = (candEl.innerText || '').trim().split('\n')[0].trim();
      if (!candText || statusTitleNoise.test(candText) || uiNoiseRegex.test(candText)) continue;
      titleEl = candEl;
      title = candText;
      break;
    }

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
      var imgEl = a.querySelector('img[alt], img[src], img[srcset], img[data-src]');
      var imgAlt = imgEl ? (imgEl.getAttribute('alt') || '') : '';
      var thumbUrl = '';
      if (imgEl) {
        var srcset = imgEl.getAttribute('srcset') || imgEl.srcset || '';
        if (srcset) {
          var sParts = srcset.split(',');
          var bestScore = -1;
          for (var si = 0; si < sParts.length; si++) {
            var seg = sParts[si].trim();
            if (!seg) continue;
            var toks = seg.split(/\s+/);
            var cand = toks[0] || '';
            if (!cand || cand.indexOf('http') !== 0) continue;
            var sc = 1;
            if (toks[1]) {
              var wm = toks[1].match(/^(\d+)w$/i);
              var xm = toks[1].match(/^(\d+(?:\.\d+)?)x$/i);
              if (wm) sc = parseInt(wm[1], 10);
              else if (xm) sc = Math.round(parseFloat(xm[1]) * 1000);
            }
            if (sc >= bestScore) { bestScore = sc; thumbUrl = cand; }
          }
        }
        if (!thumbUrl) {
          thumbUrl = imgEl.currentSrc || imgEl.src || imgEl.getAttribute('data-src') || '';
        }
      }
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
    var pointsText = '';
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

        if (pointsRegex.test(t)) {
          if (!pointsText) pointsText = t;
          continue;
        }
        if (uiNoiseRegex.test(t) || assignmentActionLine.test(t)) continue;

        if (postedRegex.test(t)) {
          if (!publishedDate) publishedDate = t;
          if (lastShortMetaCandidate && descParts.length > 0 && descParts[descParts.length - 1] === lastShortMetaCandidate) {
            descParts.pop();
          }
          lastShortMetaCandidate = '';
          continue;
        }
        if (/^•\s*(опубліковано|posted|оновлено|edited|створено|created)/i.test(t)) {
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
      pointsText: pointsText,
      description: descParts.join('\n').trim(),
      attachments: attachments
    });
  } catch (e) {
    return '{"title":"","courseName":"","publishedDate":"","dueText":"","pointsText":"","description":"","attachments":[]}';
  }
})();
"""
