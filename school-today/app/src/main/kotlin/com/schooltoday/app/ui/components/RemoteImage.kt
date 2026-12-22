package com.schooltoday.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import android.webkit.CookieManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.data.local.CookieJar
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.HttpClients
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

private object RemoteImageCache {
    private const val MAX_DECODE_DIMENSION = 1600
    private const val MAX_DISK_CACHE_BYTES = 50L * 1024L * 1024L // 50 МБ

    /** RAM-кеш обмежений за реальним обсягом у КБ (до 15% heap, макс. 24 МБ), а не кількістю картинок. */
    private val maxCacheKb: Int = run {
        val maxMemKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxMemKb / 7).coerceIn(4 * 1024, 24 * 1024)
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

    /** Дедуплікація одночасних завантажень однакового URL. */
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    fun cacheKey(url: String): String =
        if (url.length > 160 || url.startsWith("data:", ignoreCase = true)) sha256(url) else url

    fun get(url: String): ImageBitmap? = cache.get(cacheKey(url))

    fun put(url: String, bitmap: ImageBitmap) {
        cache.put(cacheKey(url), bitmap)
    }

    suspend fun getOrLoad(context: Context, url: String, loader: suspend () -> ImageBitmap?): ImageBitmap? {
        val key = cacheKey(url)
        cache.get(key)?.let { return it }

        val newDeferred = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(key, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val loaded = loader()
            if (loaded != null) {
                cache.put(key, loaded)
            }
            newDeferred.complete(loaded)
            loaded
        } catch (error: Throwable) {
            newDeferred.complete(null)
            null
        } finally {
            inFlight.remove(key, newDeferred)
        }
    }

    fun readDisk(context: Context, url: String): ImageBitmap? {
        val file = diskFile(context, url)
        if (!file.exists()) return null
        file.setLastModified(System.currentTimeMillis())
        return runCatching {
            decodeSampledFile(file.absolutePath, MAX_DECODE_DIMENSION)?.asImageBitmap()
        }.getOrNull()
    }

    fun writeDisk(context: Context, url: String, bytes: ByteArray) {
        runCatching {
            val file = diskFile(context, url)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
            pruneDiskCacheIfNeeded(file.parentFile)
        }
    }

    fun decodeSampledBytes(bytes: ByteArray, maxDim: Int = MAX_DECODE_DIMENSION): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
    }

    private fun decodeSampledFile(path: String, maxDim: Int): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        var w = width
        var h = height
        while (w > maxDim || h > maxDim) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }

    private fun pruneDiskCacheIfNeeded(dir: File?) {
        if (dir == null || !dir.isDirectory) return
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_CACHE_BYTES) return
        val target = (MAX_DISK_CACHE_BYTES * 80L) / 100L
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= target) return
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    private fun diskFile(context: Context, url: String): File =
        File(File(context.cacheDir, "remote_images"), sha256(url))

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
}

/**
 * Завантажує та кешує зображення з мережі або `data:image/...;base64,...`.
 *
 * Використовує спільний [HttpClients.imageClient] (HTTP/2), downsampling для захисту
 * від OOM, байтовий RAM-кеш, 50 МБ LRU-дисковий кеш, дедуплікацію запитів і
 * плавний crossfade із плейсхолдером помилки й повтором по тапу.
 */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current.applicationContext
    var retryTick by remember(url) { mutableIntStateOf(0) }
    var bitmap by remember(url) { mutableStateOf(RemoteImageCache.get(url)) }
    var loading by remember(url) { mutableStateOf(bitmap == null) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url, retryTick) {
        if (bitmap != null) {
            loading = false
            failed = false
            return@LaunchedEffect
        }
        loading = true
        failed = false
        val loaded = RemoteImageCache.getOrLoad(context, url) {
            loadBitmap(context, url)
        }
        bitmap = loaded
        loading = false
        failed = loaded == null
    }

    val current = bitmap
    val imageAlpha by animateFloatAsState(
        targetValue = if (current != null) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "remote_image_fade",
    )

    when {
        current != null -> {
            Image(
                bitmap = current,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier.alpha(imageAlpha),
            )
        }

        loading -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        failed -> {
            Box(
                modifier = modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { retryTick++ },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = stringResource(R.string.action_retry),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private suspend fun loadBitmap(context: Context, url: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            if (url.startsWith("data:image/", ignoreCase = true)) {
                val base64Part = url.substringAfter("base64,", "")
                if (base64Part.isBlank()) return@runCatching null
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                return@runCatching RemoteImageCache.decodeSampledBytes(bytes)
            }

            RemoteImageCache.readDisk(context, url)?.let { return@runCatching it }

            val bytes = fetchImageBytesWithRedirects(context, url) ?: return@runCatching null
            val decoded = RemoteImageCache.decodeSampledBytes(bytes)
            if (decoded != null) {
                RemoteImageCache.writeDisk(context, url, bytes)
            }
            decoded
        }.getOrNull()
    }

private fun isGoogleImageHost(host: String): Boolean =
    host.endsWith("google.com", ignoreCase = true) ||
        host.endsWith("googleusercontent.com", ignoreCase = true) ||
        host.endsWith("ggpht.com", ignoreCase = true)

private fun buildGoogleCookieHeader(url: String): String? {
    val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
    val merged = LinkedHashMap<String, String>()
    val sources = listOf(
        "https://google.com",
        "https://drive.google.com",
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
            if (name.isNotEmpty()) {
                merged[name] = value
            }
        }
    }
    if (merged.isEmpty()) return null
    return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

private fun fetchImageBytesWithRedirects(
    context: Context,
    startUrl: String,
    maxRedirects: Int = 5,
): ByteArray? {
    var currentUrl = startUrl
    val cookieJar by lazy { CookieJar(context) }
    for (hop in 0..maxRedirects) {
        val parsed = runCatching { URL(currentUrl) }.getOrNull() ?: return null
        val host = parsed.host.orEmpty()
        val requestBuilder = Request.Builder()
            .url(currentUrl)
            .header("User-Agent", ApiClient.USER_AGENT)
            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")

        if (host.endsWith("school-today.com", ignoreCase = true)) {
            cookieJar.header()?.let { requestBuilder.header("Cookie", it) }
        } else if (isGoogleImageHost(host)) {
            buildGoogleCookieHeader(currentUrl)?.let { requestBuilder.header("Cookie", it) }
        }

        HttpClients.imageClient.newCall(requestBuilder.build()).execute().use { response ->
            val code = response.code
            if (code in 300..399) {
                val location = response.header("Location")?.trim().orEmpty()
                if (location.isBlank()) return null
                currentUrl = URL(parsed, location).toString()
                return@use
            }
            if (code !in 200..299) {
                return null
            }
            return response.body?.bytes()
        }
    }
    return null
}
