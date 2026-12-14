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

    /**
     * Запускає Google Meet (або інший зовнішній URL) через системний `ACTION_VIEW`.
     * Якщо Meet не встановлено, Android відкриє чистий `https://meet.google.com/...` у браузері.
     */
    fun launchExternalUrl(context: Context, rawUrl: String): Boolean {
        val cleanUrl = normalizeMeetUrl(rawUrl)
        if (cleanUrl.isBlank()) return false

        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedClean = runCatching {
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
        if (launchedClean) return true

        if (isIntentScheme(rawUrl)) {
            return runCatching {
                val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(parsed)
                true
            }.getOrDefault(false)
        }
        return false
    }
}
