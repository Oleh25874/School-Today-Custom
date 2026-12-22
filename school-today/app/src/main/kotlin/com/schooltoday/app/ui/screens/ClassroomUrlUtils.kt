package com.schooltoday.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLDecoder

/**
 * Утиліти для нормалізації та безпечного відкриття посилань Google Meet і `intent://` URI.
 * Запобігає падінню WebView з помилкою `net::ERR_UNKNOWN_URL_SCHEME`.
 */
object ClassroomUrlUtils {

    private val MEET_HOSTS = listOf(
        "meet.google.com",
        "meet.app.goo.gl",
    )

    fun isIntentScheme(url: String): Boolean =
        url.trim().startsWith("intent://", ignoreCase = true)

    fun isMeetUrl(url: String): Boolean {
        val normalized = normalizeMeetUrl(url).lowercase()
        val raw = url.trim().lowercase()
        return MEET_HOSTS.any { it in normalized || it in raw } ||
            "classroom.google.com/lookup/" in normalized ||
            "classroom.google.com/lookup/" in raw
    }

    /**
     * Витягує чистий `https://meet.google.com/...` URL із `intent://meet.app.goo.gl/?link=...`
     * або з `https://meet.app.goo.gl/?link=...`.
     */
    fun normalizeMeetUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        var current = trimmed
        if (current.startsWith("intent://", ignoreCase = true)) {
            current = extractUrlFromIntentUri(current)
        }

        if ("meet.app.goo.gl" in current.lowercase()) {
            val unwrapped = extractLinkQueryParam(current)
            if (unwrapped.isNotBlank()) {
                current = unwrapped
            }
        }

        return current
    }

    internal fun extractUrlFromIntentUri(intentUrl: String): String {
        val directLink = extractLinkQueryParam(intentUrl)
        if (directLink.startsWith("http://", ignoreCase = true) ||
            directLink.startsWith("https://", ignoreCase = true)
        ) {
            return directLink
        }

        val fallbackRegex = Regex("""S\.browser_fallback_url=([^;]+)""")
        val fallbackEncoded = fallbackRegex.find(intentUrl)?.groupValues?.getOrNull(1)
        if (!fallbackEncoded.isNullOrBlank()) {
            val decoded = decodeUrlSafe(fallbackEncoded)
            if (decoded.startsWith("http://", ignoreCase = true) ||
                decoded.startsWith("https://", ignoreCase = true)
            ) {
                return decoded
            }
        }

        val parsedFromIntent = runCatching {
            val parsed = Intent.parseUri(intentUrl, Intent.URI_INTENT_SCHEME)
            parsed.getStringExtra("browser_fallback_url")
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: parsed.dataString?.takeIf { it.startsWith("http", ignoreCase = true) }
        }.getOrNull()
        if (!parsedFromIntent.isNullOrBlank()) {
            val innerLink = extractLinkQueryParam(parsedFromIntent)
            return innerLink.ifBlank { parsedFromIntent }
        }

        val withoutFragment = intentUrl.substringBefore("#Intent")
        return "https://" + withoutFragment.removePrefix("intent://").removePrefix("INTENT://")
    }

    private fun extractLinkQueryParam(url: String): String {
        val withoutFragment = url.substringBefore("#")
        val query = withoutFragment.substringAfter("?", missingDelimiterValue = "")
        if (query.isBlank()) return ""
        for (pair in query.split("&")) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val key = pair.substring(0, eqIdx)
            if (key.equals("link", ignoreCase = true)) {
                val value = pair.substring(eqIdx + 1)
                val decoded = decodeUrlSafe(value)
                if (decoded.isNotBlank()) return decoded
            }
        }
        return ""
    }

    private fun decodeUrlSafe(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)

    private val GOOGLE_IMAGE_SIZE_SUFFIX_REGEX =
        Regex("""=([swh]\d+(?:-[a-zA-Z0-9]+)*)(?=[?#]|$)""")
    private val GOOGLE_IMAGE_PATH_SIZE_REGEX =
        Regex("""/([swh]\d+(?:-[a-zA-Z0-9]+)*)(?=/)""")
    private val DRIVE_SZ_PARAM_REGEX =
        Regex("""([?&])sz=[ws]\d+(?:-[a-zA-Z0-9]+)*""", RegexOption.IGNORE_CASE)

    /**
     * Підвищує якість URL-ів зображень Google Classroom / Drive / GoogleUserContent
     * до високої роздільної здатності (`=s1600` або `sz=w1600`).
     */
    fun upgradeClassroomImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("data:", ignoreCase = true)) {
            return trimmed
        }

        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()

        if (host.endsWith("googleusercontent.com") || host.endsWith("ggpht.com")) {
            var upgraded = GOOGLE_IMAGE_SIZE_SUFFIX_REGEX.replace(trimmed, "=s1600")
            if (upgraded == trimmed) {
                upgraded = GOOGLE_IMAGE_PATH_SIZE_REGEX.replace(upgraded, "/s1600")
            }
            if (DRIVE_SZ_PARAM_REGEX.containsMatchIn(upgraded)) {
                upgraded = DRIVE_SZ_PARAM_REGEX.replace(upgraded, "$1sz=w1600")
            }
            return upgraded
        }

        if (host == "drive.google.com" || host.endsWith(".drive.google.com")) {
            if (DRIVE_SZ_PARAM_REGEX.containsMatchIn(trimmed)) {
                return DRIVE_SZ_PARAM_REGEX.replace(trimmed, "$1sz=w1600")
            }
            if (path.startsWith("/thumbnail")) {
                val sep = if ('?' in trimmed) "&" else "?"
                return "${trimmed}${sep}sz=w1600"
            }
        }

        return trimmed
    }

    private val DRIVE_FILE_D_REGEX = Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val DRIVE_OPEN_ID_REGEX = Regex("""drive\.google\.com/(?:open|uc)\?[^#]*\bid=([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val DOCS_DOC_REGEX = Regex("""docs\.google\.com/document/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val DOCS_SLIDES_REGEX = Regex("""docs\.google\.com/presentation/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val DOCS_SHEETS_REGEX = Regex("""docs\.google\.com/spreadsheets/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val DIRECT_PDF_REGEX = Regex("""^https?://[^?#]+\.pdf(?:[?#].*)?$""", RegexOption.IGNORE_CASE)

    /**
     * Перетворює посилання на PDF, Google Drive, Google Docs/Slides/Sheets
     * у прямий URL завантаження PDF для нативного [android.graphics.pdf.PdfRenderer].
     * Повертає `null`, якщо URL не є документом/презентацією/PDF.
     */
    fun resolvePdfDownloadUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null

        DOCS_SLIDES_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://docs.google.com/presentation/d/$id/export/pdf"
        }
        DOCS_DOC_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://docs.google.com/document/d/$id/export?format=pdf"
        }
        DOCS_SHEETS_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://docs.google.com/spreadsheets/d/$id/export?format=pdf"
        }
        DRIVE_FILE_D_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://drive.google.com/uc?export=download&id=$id"
        }
        DRIVE_OPEN_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            return "https://drive.google.com/uc?export=download&id=$id"
        }
        if (DIRECT_PDF_REGEX.matches(trimmed)) {
            return trimmed
        }
        return null
    }

    /** Перевіряє, чи належить URL безпечному Google-хосту (за `Uri.host`, а не підрядком). */
    fun isHost(rawUrl: String, expectedHost: String): Boolean {
        val host = runCatching { Uri.parse(rawUrl).host?.lowercase() }.getOrNull() ?: return false
        return host == expectedHost.lowercase()
    }

    /** Дозволені HTTPS-хости для внутрішнього WebView Classroom. */
    fun isAllowedWebViewUrl(rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "classroom.google.com" ||
            host == "accounts.google.com" ||
            host == "accounts.youtube.com" ||
            host == "drive.google.com" ||
            host == "docs.google.com" ||
            host == "forms.gle" ||
            host == "meet.google.com" ||
            host == "myaccount.google.com" ||
            host.endsWith(".google.com") ||
            host.endsWith(".googleusercontent.com") ||
            host.endsWith(".gstatic.com")
    }

    /**
     * Запускає Google Meet (або інший зовнішній URL) через системний `ACTION_VIEW`.
     * Якщо Meet не встановлено, Android відкриє чистий `https://meet.google.com/...` у браузері.
     */
    fun launchExternalUrl(context: Context, rawUrl: String): Boolean {
        val cleanUrl = normalizeMeetUrl(rawUrl)
        if (cleanUrl.isBlank()) return false

        val cleanUri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val scheme = cleanUri?.scheme?.lowercase()
        if (scheme == "https" || scheme == "http") {
            val viewIntent = Intent(Intent.ACTION_VIEW, cleanUri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launchedClean = runCatching {
                context.startActivity(viewIntent)
                true
            }.getOrDefault(false)
            if (launchedClean) return true
        }

        if (isIntentScheme(rawUrl)) {
            return runCatching {
                val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME).apply {
                    // Захист від Intent Redirection: забороняємо запуск довільних внутрішніх компонентів.
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(parsed)
                true
            }.getOrDefault(false)
        }
        return false
    }
}

fun upgradeClassroomImageUrl(rawUrl: String): String =
    ClassroomUrlUtils.upgradeClassroomImageUrl(rawUrl)
