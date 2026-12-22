package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.ui.viewmodel.ClassroomViewModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

private const val POLL_INTERVAL_MS = 75L
private const val POST_FINISH_MAX_ATTEMPTS = 60
private const val POST_FINISH_TIMEOUT_MS = 4_500L
private const val OVERALL_LOAD_TIMEOUT_MS = 10_000L

/**
 * Спільний прогрітий offscreen WebView для швидкого скрейпінгу Classroom без cold-start затримки.
 * Блокує зображення, шрифти, CSS та аналітику, щоб виконувались лише HTML і core JS.
 */
internal object SharedClassroomScraperWebView {
    private val BLOCKED_EXTENSIONS = listOf(
        ".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg",
        ".woff", ".woff2", ".ttf", ".otf", ".css",
    )
    private val BLOCKED_DOMAINS = listOf(
        "google-analytics.com",
        "doubleclick.net",
        "play.google.com/log",
    )

    private var cachedWebView: WebView? = null
    private val requestSeq = AtomicInteger(0)

    fun nextRequestToken(): Int = requestSeq.incrementAndGet()

    fun isCurrentToken(token: Int): Boolean = requestSeq.get() == token

    @SuppressLint("SetJavaScriptEnabled")
    fun acquire(context: Context): WebView {
        val wv = cachedWebView ?: WebView(context.applicationContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.loadsImagesAutomatically = false
            settings.blockNetworkImage = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }.also { cachedWebView = it }

        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.stopLoading()
        return wv
    }

    fun release(webView: WebView, ownerToken: Int) {
        if (requestSeq.get() != ownerToken) return
        requestSeq.incrementAndGet()
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        CookieManager.getInstance().flush()
    }

    fun shouldInterceptRequest(request: WebResourceRequest?): WebResourceResponse? {
        if (request == null || request.isForMainFrame) return null
        val urlStr = request.url?.toString()?.lowercase().orEmpty()
        if (BLOCKED_DOMAINS.any { it in urlStr }) {
            return emptyResponse()
        }
        val path = request.url?.path?.lowercase().orEmpty()
        if (BLOCKED_EXTENSIONS.any { path.endsWith(it) }) {
            return emptyResponse()
        }
        return null
    }

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
}

@Immutable
sealed interface ClassroomScrapeMode {
    data object Courses : ClassroomScrapeMode

    data class CourseStream(
        val courseId: String,
        val courseUrl: String,
    ) : ClassroomScrapeMode

    data class CourseClasswork(
        val courseId: String,
        val classworkUrl: String,
    ) : ClassroomScrapeMode

    data class GlobalAssignments(
        val tab: ClassroomTab,
    ) : ClassroomScrapeMode
}

/**
 * Прихований WebView-скрейпер для Google Classroom.
 * Використовує спільні cookies із [CookieManager] (не змішується зі шкільним щоденником).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenClassroomScraper(
    mode: ClassroomScrapeMode,
    syncTrigger: Int,
    onLoginRequired: () -> Unit,
    onExtracted: (String) -> Unit,
    onTimeout: () -> Unit,
    accountIndex: Int = 0,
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

    val targetUrl = when (mode) {
        ClassroomScrapeMode.Courses -> "https://classroom.google.com/u/$accountIndex/h"
        is ClassroomScrapeMode.CourseStream -> mode.courseUrl
        is ClassroomScrapeMode.CourseClasswork -> mode.classworkUrl
        is ClassroomScrapeMode.GlobalAssignments -> mode.tab.urlPath
    }

    val script = when (mode) {
        ClassroomScrapeMode.Courses -> COURSES_EXTRACTOR_JS
        is ClassroomScrapeMode.CourseStream -> COURSE_STREAM_EXTRACTOR_JS
        is ClassroomScrapeMode.CourseClasswork -> COURSE_CLASSWORK_EXTRACTOR_JS
        is ClassroomScrapeMode.GlobalAssignments -> ASSIGNMENTS_EXTRACTOR_JS
    }

    val currentOnExtracted by rememberUpdatedState(onExtracted)
    val currentOnLoginRequired by rememberUpdatedState(onLoginRequired)
    val currentOnTimeout by rememberUpdatedState(onTimeout)

    val requestKey = "$targetUrl#$syncTrigger"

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
                currentOnExtracted(json)
            }

            fun finishLogin() {
                if (isStale()) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                currentOnLoginRequired()
            }

            fun finishTimeout() {
                if (isStale()) return
                finished = true
                handler.removeCallbacksAndMessages(null)
                currentOnTimeout()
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
                        finishLogin()
                        return true
                    }
                    if (ClassroomUrlUtils.isIntentScheme(target)) {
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
                        finishTimeout()
                    }
                }

                override fun onPageFinished(v: WebView?, loadedUrl: String?) {
                    if (isStale()) return
                    val currentUrl = loadedUrl.orEmpty()
                    if ("accounts.google.com" in currentUrl) {
                        finishLogin()
                        return
                    }
                    if ("classroom.google.com" !in currentUrl) return

                    handler.removeCallbacksAndMessages(null)

                    fun attemptExtract(attempt: Int) {
                        if (isStale()) return
                        v?.evaluateJavascript(script) { result ->
                            if (isStale()) return@evaluateJavascript
                            val hasContent = hasNonEmptyPayload(mode, result)
                            if (hasContent) {
                                finishWith(result.orEmpty())
                            } else if (attempt >= POST_FINISH_MAX_ATTEMPTS) {
                                if (result != null && result != "null") {
                                    finishWith(result)
                                } else {
                                    finishTimeout()
                                }
                            } else {
                                handler.postDelayed({ attemptExtract(attempt + 1) }, POLL_INTERVAL_MS)
                            }
                        }
                    }

                    attemptExtract(1)
                    handler.postDelayed({ finishTimeout() }, POST_FINISH_TIMEOUT_MS)
                }
            }

            handler.postDelayed({ finishTimeout() }, OVERALL_LOAD_TIMEOUT_MS)
            view.loadUrl(targetUrl)
        },
    )
}

internal fun hasNonEmptyPayload(mode: ClassroomScrapeMode, raw: String?): Boolean {
    if (raw.isNullOrBlank() || raw == "null") return false
    val clean = ClassroomViewModel.unwrapJsString(raw)
    if (clean.isBlank() || clean == "null") return false
    return when (mode) {
        is ClassroomScrapeMode.CourseStream -> runCatching {
            (JSONObject(clean).optJSONArray("posts")?.length() ?: 0) > 0
        }.getOrDefault(false)
        else -> runCatching {
            JSONArray(clean).length() > 0
        }.getOrDefault(false)
    }
}

private const val COURSES_EXTRACTOR_JS = """
(function() {
  try {
    var iconNoise = /^(more_vert|folder_open|assignment_ind|trending_up|open_in_new|menu|home|calendar_today|archive|settings|help_outline|person)$/i;
    var actionNoise = /^(інші дії|more options|відкрити завдання|open your work|відкрити папку|open folder|переглянути всі|view all|головне меню|main menu|календар|calendar|список завдань|to-do|архів курсів|archived classes|налаштування|settings|курси|classes|головна|home)$/i;

    function collectLines(root) {
      var lines = [];
      if (!root) return lines;
      var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null, false);
      var node;
      while ((node = walker.nextNode())) {
        var el = node.parentElement;
        if (!el) continue;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'script' || tag === 'style' || tag === 'noscript') continue;
        if (el.closest('[aria-hidden="true"], .material-icons, .google-material-icons, button, [role="button"]')) continue;
        var parts = (node.nodeValue || '').split('\n');
        for (var i = 0; i < parts.length; i++) {
          var s = parts[i].trim();
          if (!s || iconNoise.test(s) || actionNoise.test(s)) continue;
          if (lines.length === 0 || lines[lines.length - 1] !== s) {
            lines.push(s);
          }
        }
      }
      return lines;
    }

    var courses = [];
    var seen = {};
    var main = document.querySelector('main, [role="main"]') || document.body;
    var cards = main.querySelectorAll('li[data-course-id], ol > li');
    if (!cards || cards.length === 0) {
      cards = main.querySelectorAll('a[href*="/c/"]');
    }

    for (var i = 0; i < cards.length; i++) {
      var card = cards[i];
      if (card.closest('nav, [role="navigation"]')) continue;
      var link = card.tagName && card.tagName.toLowerCase() === 'a'
        ? card
        : (card.querySelector('h2 a[href*="/c/"]') || card.querySelector('a[href*="/c/"]'));
      if (!link) continue;
      var href = link.href || '';
      var m = href.match(/(https:\/\/classroom\.google\.com(?:\/u\/\d+)?\/c\/([^\/?#]+))/);
      if (!m) continue;
      var courseUrl = m[1];
      var courseId = card.getAttribute('data-course-id') || m[2];
      if (!courseId || seen[courseId]) continue;

      var h2 = card.querySelector('h2');
      var h2Lines = h2 ? collectLines(h2) : [];
      var linkLines = collectLines(link);
      var cardLines = collectLines(card);
      if (h2Lines.length === 0 && linkLines.length === 0 && cardLines.length === 0) continue;

      var title = h2Lines[0] || linkLines[0] || cardLines[0] || '';
      var subtitle = '';
      var teacherName = '';

      if (h2Lines.length >= 2) {
        subtitle = h2Lines[1];
        if (h2Lines.length >= 3) {
          teacherName = h2Lines[2];
        }
      } else if (h2Lines.length === 1 && linkLines.length >= 2 && linkLines[0] === h2Lines[0]) {
        teacherName = linkLines[1];
      } else if (linkLines.length >= 2) {
        subtitle = linkLines[1];
        if (linkLines.length >= 3) {
          teacherName = linkLines[2];
        }
      }

      if (!teacherName) {
        var dueOrUpcomingNoise = /^(термін здачі|дата здачі|строк|due |завтра|сьогодні|понеділок|вівторок|середа|четвер|п'ятниця|субота|неділя|найближчі|наступні|upcoming|немає завдань|woohoo|\d{1,2}:\d{2})/i;
        for (var j = 0; j < cardLines.length; j++) {
          var line = cardLines[j];
          if (line === title || line === subtitle) continue;
          if (dueOrUpcomingNoise.test(line)) {
            break;
          }
          teacherName = line;
          break;
        }
      }

      if (!title) continue;
      seen[courseId] = true;
      courses.push({
        id: courseId,
        title: title,
        subtitle: subtitle,
        teacherName: teacherName,
        courseUrl: courseUrl
      });
    }

    if (courses.length === 0) {
      var allLinks = document.querySelectorAll('a[href*="/c/"]');
      for (var k = 0; k < allLinks.length; k++) {
        var a = allLinks[k];
        var ah = a.href || '';
        var mm = ah.match(/(https:\/\/classroom\.google\.com(?:\/u\/\d+)?\/c\/([^\/?#]+))/);
        if (!mm) continue;
        var cid = mm[2];
        if (seen[cid]) continue;
        var lines = collectLines(a);
        if (lines.length === 0) continue;
        seen[cid] = true;
        courses.push({
          id: cid,
          title: lines[0],
          subtitle: lines.length > 1 ? lines[1] : '',
          teacherName: '',
          courseUrl: mm[1]
        });
      }
    }

    return JSON.stringify(courses);
  } catch (e) {
    return '[]';
  }
})();
"""

private const val COURSE_STREAM_EXTRACTOR_JS = """
(function() {
  try {
    var blockedHosts = ['accounts.google.com', 'workspace.google.com', 'myaccount.google.com', 'support.google.com', 'policies.google.com', 'about.google', 'play.google.com'];
    var iconNoise = /^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder|help_outline|info|more_vert|close|arrow_back|person|attach_file|send|add|check|videocam|content_copy|share|comment|chat_bubble_outline)$/i;
    var uiNoise = /^(додати коментар(\s+курсу)?|add class comment|коментарі курсу|class comments|немає коментарів(\s+до\s+курсу)?|no class comments|інші дії|more options|копіювати посилання|copy link|оголосіть щось своєму класу|announce something to your class|приєднатися|join|посилання на зустріч|meet link|створено|created|видалені|deleted|–|—|-)$/i;
    var authorLabelPrefix = /^(автор допису|posted by|author)\s*:\s*/i;
    var assignmentActionRegex = /(публікує|опублікува[вл]?|posted|дода[вл]?)\s+(нове\s+|новий\s+)?(завдання|матеріал|запитання|assignment|material|question)/i;
    var doneStatusRegex = /^(здано|turned in|оцінено|graded|виконано|done)$/i;
    var missingStatusRegex = /^(пропущено|missing|не здано)$/i;
    var assignedStatusRegex = /^(призначено|assigned)$/i;

    function normalizeMeetHref(raw) {
      if (!raw) return '';
      var href = raw.trim();
      if (href.indexOf('intent://') === 0 || href.indexOf('meet.app.goo.gl') !== -1) {
        var lm = href.match(/[?&]link=([^&#]+)/i);
        if (lm && lm[1]) {
          try { return decodeURIComponent(lm[1]); } catch (e) { return lm[1]; }
        }
      }
      return href;
    }

    function pickBestSrcsetUrl(srcset) {
      if (!srcset) return '';
      var parts = srcset.split(',');
      var bestUrl = '';
      var bestScore = -1;
      for (var i = 0; i < parts.length; i++) {
        var seg = parts[i].trim();
        if (!seg) continue;
        var tokens = seg.split(/\s+/);
        var url = tokens[0] || '';
        if (!url || url.indexOf('http') !== 0) continue;
        var score = 1;
        if (tokens[1]) {
          var wm = tokens[1].match(/^(\d+)w$/i);
          var xm = tokens[1].match(/^(\d+(?:\.\d+)?)x$/i);
          if (wm) score = parseInt(wm[1], 10);
          else if (xm) score = Math.round(parseFloat(xm[1]) * 1000);
        }
        if (score >= bestScore) {
          bestScore = score;
          bestUrl = url;
        }
      }
      return bestUrl;
    }

    function pickBestImgUrl(img) {
      if (!img) return '';
      var parentLink = img.closest ? img.closest('a[href]') : null;
      if (parentLink && parentLink.href) {
        var ph = parentLink.href;
        if (ph.indexOf('lh3.googleusercontent.com') !== -1 ||
            (ph.indexOf('drive.google.com') !== -1 &&
             (ph.indexOf('/thumbnail') !== -1 || ph.indexOf('/uc') !== -1 ||
              ph.indexOf('export=view') !== -1 || ph.indexOf('export=download') !== -1))) {
          return ph;
        }
      }
      var srcsetUrl = pickBestSrcsetUrl(img.getAttribute('srcset') || img.srcset || '');
      if (srcsetUrl) return srcsetUrl;
      return img.currentSrc || img.src || img.getAttribute('data-src') || '';
    }

    var meetUrl = '';
    var meetLink = document.querySelector('a[href*="meet.google.com"], a[href*="meet.app.goo.gl"], a[href*="classroom.google.com/lookup/"]');
    if (meetLink && meetLink.href) {
      meetUrl = normalizeMeetHref(meetLink.href);
    }

    function collectPostLines(root) {
      var lines = [];
      if (!root) return lines;
      var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null, false);
      var node;
      while ((node = walker.nextNode())) {
        var el = node.parentElement;
        if (!el) continue;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'script' || tag === 'style' || tag === 'noscript') continue;
        if (el.closest('[aria-hidden="true"], .material-icons, .google-material-icons, button, [role="button"], [role="textbox"], input, textarea, [contenteditable="true"]')) continue;
        var parts = (node.nodeValue || '').split('\n');
        for (var i = 0; i < parts.length; i++) {
          var s = parts[i].trim().replace(authorLabelPrefix, '').trim();
          if (!s || iconNoise.test(s) || uiNoise.test(s)) continue;
          if (/^\d+\s+(коментар|comment)/i.test(s)) continue;
          if (lines.length === 0 || lines[lines.length - 1] !== s) {
            lines.push(s);
          }
        }
      }
      return lines;
    }

    var main = document.querySelector('main, [role="main"]') || document.body;
    var postNodes = main.querySelectorAll('[data-stream-item-id], [role="article"]');
    var posts = [];
    var seenIds = {};

    for (var p = 0; p < Math.min(postNodes.length, 30); p++) {
      var post = postNodes[p];
      var streamId = post.getAttribute('data-stream-item-id') || '';
      if (streamId && seenIds[streamId]) continue;

      var assignmentLink = post.querySelector('a[href*="/c/"][href*="/a/"], a[href*="/c/"][href*="/sa/"], a[href*="/c/"][href*="/m/"], a[href*="/c/"][href*="/p/"]');
      var assignmentUrl = assignmentLink ? (assignmentLink.href || '') : '';

      var lines = collectPostLines(post);
      if (lines.length === 0) continue;

      var hasAssignmentHeader = false;
      for (var hl = 0; hl < Math.min(lines.length, 3); hl++) {
        if (assignmentActionRegex.test(lines[hl])) {
          hasAssignmentHeader = true;
          break;
        }
      }
      var isAssignment = !!assignmentLink || hasAssignmentHeader;

      var atts = [];
      var seenAtt = {};
      var attTitles = {};
      var imageUrls = [];
      var seenImgs = {};

      var aTags = post.querySelectorAll('a[href]');
      for (var k = 0; k < aTags.length; k++) {
        var aTag = aTags[k];
        var ah = aTag.href || '';
        if (!ah || seenAtt[ah] || ah.indexOf('http') !== 0) continue;
        if (ah === assignmentUrl) continue;
        if (ah.indexOf('classroom.google.com') !== -1 && ah.indexOf('/drive') === -1 && ah.indexOf('/g/tg/') === -1) continue;
        var skip = false;
        for (var b = 0; b < blockedHosts.length; b++) {
          if (ah.indexOf(blockedHosts[b]) !== -1) { skip = true; break; }
        }
        if (skip) continue;
        seenAtt[ah] = true;
        var imgInLink = aTag.querySelector('img[src], img[srcset], img[data-src]');
        var thumbSrc = pickBestImgUrl(imgInLink);
        var imgAlt = imgInLink ? (imgInLink.getAttribute('alt') || '') : '';
        var at = (aTag.getAttribute('aria-label') || aTag.getAttribute('title') || aTag.innerText || imgAlt || '').trim().split('\n')[0].trim();
        if (at) attTitles[at] = true;
        var innerFirst = (aTag.innerText || '').trim().split('\n')[0].trim();
        if (innerFirst) attTitles[innerFirst] = true;
        atts.push({ title: at, url: ah, thumbnailUrl: thumbSrc });

        if (thumbSrc && thumbSrc.indexOf('http') === 0 && thumbSrc.indexOf('/a/') === -1 && !seenImgs[thumbSrc]) {
          var isImgAtt = /(зображення|image|\.png|\.jpg|\.jpeg|\.webp|\.gif)/i.test(at + ' ' + ah);
          if (isImgAtt) {
            seenImgs[thumbSrc] = true;
            imageUrls.push(thumbSrc);
          }
        }
      }

      // Додатковий прохід для мобільного SPA Google Classroom, де вкладення Drive/Word/PDF
      // часто рендеряться як [data-drive-id] / [role="button"] / [jsdata] без тега <a href>.
      var extraAttNodes = post.querySelectorAll('[data-drive-id], [data-resource-id], [data-url], [data-target-url], [aria-label*="Вкладен"], [aria-label*="Attachment"], [aria-label*="Word"], [aria-label*="PDF"], [aria-label*="Документ"], [aria-label*="Презентац"], [role="link"]');
      for (var ea = 0; ea < extraAttNodes.length; ea++) {
        var el = extraAttNodes[ea];
        if (el.tagName && el.tagName.toLowerCase() === 'a' && el.href) continue;
        var driveId = el.getAttribute('data-drive-id') || el.getAttribute('data-resource-id') || '';
        var resolvedUrl = el.getAttribute('data-url') || el.getAttribute('data-target-url') || '';
        if (!resolvedUrl && driveId) {
          resolvedUrl = 'https://drive.google.com/file/d/' + driveId + '/view';
        }
        if (!resolvedUrl) {
          var jsd = el.getAttribute('jsdata') || (el.parentElement ? (el.parentElement.getAttribute('jsdata') || '') : '');
          var urlInJsd = jsd.match(/https?:\/\/(?:drive|docs)\.google\.com\/[^\s"'\]\)]+/i);
          if (urlInJsd && urlInJsd[0]) {
            resolvedUrl = urlInJsd[0];
          } else {
            var idInJsd = jsd.match(/\b(1[A-Za-z0-9_-]{24,44})\b/);
            if (idInJsd && idInJsd[1]) {
              resolvedUrl = 'https://drive.google.com/file/d/' + idInJsd[1] + '/view';
            }
          }
        }
        if (!resolvedUrl) {
          var nestedA = el.querySelector('a[href]');
          if (nestedA && nestedA.href && nestedA.href.indexOf('http') === 0) {
            resolvedUrl = nestedA.href;
          }
        }
        if (!resolvedUrl || resolvedUrl.indexOf('http') !== 0 || seenAtt[resolvedUrl] || resolvedUrl === assignmentUrl) continue;
        if (resolvedUrl.indexOf('classroom.google.com') !== -1 && resolvedUrl.indexOf('/drive') === -1 && resolvedUrl.indexOf('/g/tg/') === -1) continue;
        seenAtt[resolvedUrl] = true;
        var extraImg = el.querySelector('img[src], img[srcset], img[data-src]');
        var extraThumb = pickBestImgUrl(extraImg);
        var extraTitle = (el.getAttribute('aria-label') || el.getAttribute('title') || el.innerText || '').trim().split('\n')[0].trim();
        if (extraTitle) attTitles[extraTitle] = true;
        var extraInner = (el.innerText || '').trim().split('\n')[0].trim();
        if (extraInner) attTitles[extraInner] = true;
        atts.push({ title: extraTitle, url: resolvedUrl, thumbnailUrl: extraThumb });
      }

      var imgs = post.querySelectorAll('img[src], img[srcset], img[data-src]');
      for (var m = 0; m < imgs.length; m++) {
        var img = imgs[m];
        var src = pickBestImgUrl(img);
        if (!src || seenImgs[src]) continue;
        if (src.indexOf('http') !== 0) continue;
        if (src.indexOf('googleusercontent.com/a/') !== -1 || src.indexOf('lh3.googleusercontent.com/a-') !== -1) continue;
        if (src.indexOf('ssl.gstatic.com/classroom') !== -1 || src.indexOf('fonts.gstatic.com') !== -1) continue;
        var w = img.naturalWidth || img.width || 0;
        var h = img.naturalHeight || img.height || 0;
        if ((w > 0 && w <= 48) || (h > 0 && h <= 48)) continue;
        seenImgs[src] = true;
        imageUrls.push(src);
      }

      var cleanLines = [];
      for (var c = 0; c < lines.length; c++) {
        if (!attTitles[lines[c]]) cleanLines.push(lines[c]);
      }
      if (cleanLines.length === 0) cleanLines = lines;

      var author = '';
      var dateText = '';
      var title = '';
      var body = '';
      var status = '';

      if (isAssignment) {
        var headerLineIdx = 0;
        for (var ai = 0; ai < Math.min(cleanLines.length, 3); ai++) {
          if (assignmentActionRegex.test(cleanLines[ai])) {
            headerLineIdx = ai;
            break;
          }
        }
        var first = cleanLines[headerLineIdx] || '';
        var colonIdx = first.indexOf(':');
        if (colonIdx !== -1 && /(завдання|assignment|матеріал|material|запитання|question)/i.test(first.substring(0, colonIdx))) {
          var prefix = first.substring(0, colonIdx).trim();
          var pubIdx = prefix.search(/\s+(публікує|опублікува|posted|дода)/i);
          author = pubIdx > 0 ? prefix.substring(0, pubIdx).trim() : '';
          title = first.substring(colonIdx + 1).trim();
        } else if (assignmentActionRegex.test(first)) {
          var pubIdx2 = first.search(/\s+(публікує|опублікува|posted|дода)/i);
          author = pubIdx2 > 0 ? first.substring(0, pubIdx2).trim() : '';
          title = first.replace(assignmentActionRegex, '').replace(/^[:\s–—-]+/, '').trim();
        } else {
          title = first;
        }
        var restLines = [];
        for (var r = headerLineIdx + 1; r < cleanLines.length; r++) {
          var rl = cleanLines[r];
          if (rl === author || rl === title) continue;
          if (!status && doneStatusRegex.test(rl)) { status = 'DONE'; continue; }
          if (!status && missingStatusRegex.test(rl)) { status = 'MISSING'; continue; }
          if (!status && assignedStatusRegex.test(rl)) { status = 'ASSIGNED'; continue; }
          if (!dateText) {
            dateText = rl;
            continue;
          }
          if (rl === dateText) continue;
          restLines.push(rl);
        }
        if (!title && restLines.length > 0) {
          title = restLines.shift();
        }
        body = restLines.join('\n');
      } else {
        author = cleanLines[0] || '';
        var idx = 1;
        while (idx < cleanLines.length && cleanLines[idx] === author) {
          idx++;
        }
        dateText = idx < cleanLines.length ? cleanLines[idx] : '';
        idx++;
        var bodyLines = [];
        for (var bi = idx; bi < cleanLines.length; bi++) {
          var bl = cleanLines[bi];
          if (bl === author || bl === dateText) continue;
          bodyLines.push(bl);
        }
        body = bodyLines.join('\n');
        if (!body && atts.length === 0 && imageUrls.length === 0) continue;
      }

      if (streamId) seenIds[streamId] = true;
      posts.push({
        id: streamId,
        type: isAssignment ? 'ASSIGNMENT' : 'ANNOUNCEMENT',
        author: author,
        dateText: dateText,
        title: title,
        text: body,
        assignmentUrl: assignmentUrl,
        status: status,
        imageUrls: imageUrls,
        attachments: atts
      });
    }

    return JSON.stringify({ meetUrl: meetUrl, posts: posts });
  } catch (e) {
    return '{"meetUrl":"","posts":[]}';
  }
})();
"""

private const val COURSE_CLASSWORK_EXTRACTOR_JS = """
(function() {
  try {
    var iconPrefix = /^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder|help_outline|info|more_vert)\s*/i;
    var junkExact = /^(Estigfend|Завантаження відомостей|More options|Інші дії|Додаткові дії)$/i;
    var postedRegex = /^(опубліковано|posted|оновлено|edited)\b/i;
    var dueRegex = /(строк|термін|без строку|no due date|due|здати до|завтра|сьогодні|\d{1,2}:\d{2})/i;
    var doneRegex = /^(здано|turned in|оцінено|graded|виконано|done)/i;
    var missingRegex = /^(пропущено|missing|не здано)/i;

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
          var s = raw[r].trim().replace(iconPrefix, '').trim();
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
    var links = document.querySelectorAll('a[href*="/c/"][href*="/a/"], a[href*="/c/"][href*="/sa/"]');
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
      var status = 'ASSIGNED';

      for (var j = 0; j < lines.length; j++) {
        var line = lines[j];
        if (line === title) continue;
        if (doneRegex.test(line)) {
          status = 'DONE';
        } else if (missingRegex.test(line)) {
          status = 'MISSING';
        } else if (!publishedDate && postedRegex.test(line)) {
          publishedDate = line;
        } else if (!due && dueRegex.test(line)) {
          due = line;
        }
      }

      items.push({
        title: title,
        publishedDate: publishedDate,
        due: due,
        status: status,
        url: href
      });
    }
    return JSON.stringify(items);
  } catch (e) {
    return '[]';
  }
})();
"""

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
