package com.schooltoday.app.data.local

import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import androidx.core.content.FileProvider
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.security.MessageDigest

/** Результат завантаження або читання офлайн-PDF із Classroom / Google Drive. */
sealed interface PdfLoadResult {
    data class Ready(val file: File, val fromCache: Boolean) : PdfLoadResult
    data object NotPdf : PdfLoadResult
    data class Error(val reason: String? = null) : PdfLoadResult
}

/**
 * Офлайн-кеш та автентифікований завантажувач PDF/Docs/Slides із Google Classroom.
 *
 * Зберігає файли у `filesDir/classroom_files/` (до 150 МБ із LRU-витісненням),
 * тому вже відкриті конспекти, презентації та PDF працюють миттєво навіть без інтернету.
 */
object ClassroomFileCache {

    private const val DIR_NAME = "classroom_files"
    private const val MAX_CACHE_BYTES = 150L * 1024L * 1024L
    private const val MAX_PDF_BYTES = 45L * 1024L * 1024L

    fun cachedFile(context: Context, keyUrl: String): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        return File(dir, "${sha256(keyUrl)}.pdf")
    }

    fun isCached(context: Context, keyUrl: String): Boolean {
        val file = cachedFile(context, keyUrl)
        return file.exists() && file.length() > 8L
    }

    suspend fun downloadOrGetPdf(
        context: Context,
        originalUrl: String,
        downloadUrl: String,
        forceRefresh: Boolean = false,
    ): PdfLoadResult = withContext(Dispatchers.IO) {
        val target = cachedFile(context, originalUrl)
        if (!forceRefresh && target.exists() && isValidPdfFile(target)) {
            target.setLastModified(System.currentTimeMillis())
            return@withContext PdfLoadResult.Ready(target, fromCache = true)
        }

        runCatching {
            val bytes = fetchWithGoogleCookies(downloadUrl)
                ?: return@runCatching PdfLoadResult.Error("HTTP")

            if (!hasPdfMagicHeader(bytes)) {
                return@runCatching PdfLoadResult.NotPdf
            }

            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.tmp")
            try {
                FileOutputStream(temp).use { out ->
                    out.write(bytes)
                    out.flush()
                }
                if (!temp.renameTo(target)) {
                    target.delete()
                    temp.renameTo(target)
                }
            } finally {
                temp.delete()
            }
            pruneLruIfNeeded(target.parentFile)
            PdfLoadResult.Ready(target, fromCache = false)
        }.getOrElse { error ->
            if (target.exists() && isValidPdfFile(target)) {
                PdfLoadResult.Ready(target, fromCache = true)
            } else {
                PdfLoadResult.Error(error.message)
            }
        }
    }

    fun sharePdf(context: Context, file: File, title: String): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    private fun fetchWithGoogleCookies(startUrl: String, maxRedirects: Int = 6): ByteArray? {
        var currentUrl = startUrl
        for (hop in 0..maxRedirects) {
            val parsed = runCatching { URL(currentUrl) }.getOrNull() ?: return null
            val requestBuilder = Request.Builder()
                .url(currentUrl)
                .header("User-Agent", ApiClient.USER_AGENT)
                .header("Accept", "application/pdf,application/octet-stream,*/*;q=0.8")

            buildGoogleCookieHeader(currentUrl)?.let { cookie ->
                requestBuilder.header("Cookie", cookie)
            }

            HttpClients.imageClient.newCall(requestBuilder.build()).execute().use { response ->
                val code = response.code
                if (code in 300..399) {
                    val location = response.header("Location")?.trim().orEmpty()
                    if (location.isBlank()) return null
                    currentUrl = URL(parsed, location).toString()
                    return@use
                }
                if (code !in 200..299) return null
                val contentLength = response.body?.contentLength() ?: -1L
                if (contentLength > MAX_PDF_BYTES) return null
                return response.body?.bytes()
            }
        }
        return null
    }

    private fun buildGoogleCookieHeader(url: String): String? {
        val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
        val merged = LinkedHashMap<String, String>()
        val sources = listOf(
            "https://google.com",
            "https://drive.google.com",
            "https://docs.google.com",
            "https://classroom.google.com",
            url,
        )
        for (source in sources) {
            val raw = runCatching { cookieManager.getCookie(source) }.getOrNull().orEmpty()
            if (raw.isBlank()) continue
            for (pair in raw.split(';')) {
                val idx = pair.indexOf('=')
                if (idx <= 0) continue
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotEmpty()) merged[name] = value
            }
        }
        if (merged.isEmpty()) return null
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun hasPdfMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 5) return false
        return bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()
    }

    private fun isValidPdfFile(file: File): Boolean = runCatching {
        if (file.length() < 8L) return false
        file.inputStream().use { input ->
            val header = ByteArray(5)
            val read = input.read(header)
            read == 5 && hasPdfMagicHeader(header)
        }
    }.getOrDefault(false)

    private fun pruneLruIfNeeded(dir: File?) {
        if (dir == null || !dir.isDirectory) return
        val files = dir.listFiles()?.filter { it.name.endsWith(".pdf") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        val target = (MAX_CACHE_BYTES * 80L) / 100L
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= target) return
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
