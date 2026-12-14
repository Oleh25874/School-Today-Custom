package com.schooltoday.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import android.webkit.CookieManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.schooltoday.app.data.local.CookieJar
import com.schooltoday.app.data.remote.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private object RemoteImageCache {
    private val cache = LruCache<String, ImageBitmap>(48)

    fun get(url: String): ImageBitmap? = cache.get(url)

    fun put(url: String, bitmap: ImageBitmap) {
        cache.put(url, bitmap)
    }

    fun readDisk(context: Context, url: String): ImageBitmap? {
        val file = diskFile(context, url)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    fun writeDisk(context: Context, url: String, bytes: ByteArray) {
        runCatching {
            val file = diskFile(context, url)
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
        }
    }

    private fun diskFile(context: Context, url: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, "remote_images"), digest)
    }
}

/**
 * Завантажує та кешує зображення з мережі або `data:image/...;base64,...`.
 * Для URL-ів `school-today.com` підставляє cookie поточної сесії.
 */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current.applicationContext
    var bitmap by remember(url) { mutableStateOf(RemoteImageCache.get(url)) }
    var loading by remember(url) { mutableStateOf(bitmap == null) }

    LaunchedEffect(url) {
        if (bitmap != null) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val loaded = loadBitmap(context, url)
        if (loaded != null) {
            RemoteImageCache.put(url, loaded)
        }
        bitmap = loaded
        loading = false
    }

    val current = bitmap
    when {
        current != null -> {
            Image(
                bitmap = current,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier,
            )
        }
        loading -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
        else -> Unit
    }
}

private suspend fun loadBitmap(context: Context, url: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            if (url.startsWith("data:image/", ignoreCase = true)) {
                val base64Part = url.substringAfter("base64,", "")
                if (base64Part.isBlank()) return@runCatching null
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                return@runCatching BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }

            RemoteImageCache.readDisk(context, url)?.let { return@runCatching it }

            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", ApiClient.USER_AGENT)
                setRequestProperty("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                val host = runCatching { URL(url).host.orEmpty() }.getOrDefault("")
                if (host.endsWith("school-today.com", ignoreCase = true)) {
                    CookieJar(context).header()?.let { setRequestProperty("Cookie", it) }
                } else if (
                    host.endsWith("google.com", ignoreCase = true) ||
                    host.endsWith("googleusercontent.com", ignoreCase = true) ||
                    host.endsWith("ggpht.com", ignoreCase = true)
                ) {
                    runCatching { CookieManager.getInstance().getCookie(url) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { setRequestProperty("Cookie", it) }
                }
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@runCatching null
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                if (decoded != null) {
                    RemoteImageCache.writeDisk(context, url, bytes)
                }
                decoded
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
