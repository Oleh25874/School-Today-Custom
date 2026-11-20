package com.schooltoday.app.data.local

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * Кеш сирих відповідей API на диску: файл = тіло відповіді, час зміни файла = час
 * отримання. Живе в `cacheDir`, тож система може прибрати його сама.
 *
 * Навіщо: екран показує дані одразу після холодного старту й працює без мережі,
 * а свіжі дані приїжджають фоном.
 */
class JsonCache(context: Context, subdir: String = "api") {

    private val dir = File(context.cacheDir, subdir).apply { mkdirs() }

    /** Повертає тіло й вік у мілісекундах або null, якщо кешу немає. */
    fun read(key: String): CachedResponse? {
        val file = fileFor(key)
        if (!file.exists()) return null
        return runCatching {
            CachedResponse(
                body = file.readText(),
                ageMs = System.currentTimeMillis() - file.lastModified(),
            )
        }.getOrNull()
    }

    /**
     * Пишемо через тимчасовий файл і атомарний rename: якщо процес загине
     * посеред запису, на диску лишиться або старий, або новий повний кеш,
     * а не обрізаний JSON.
     */
    fun write(key: String, body: String) {
        runCatching {
            val file = fileFor(key)
            val tmp = File.createTempFile("api", ".tmp", dir)
            try {
                tmp.writeText(body)
                if (!tmp.renameTo(file)) {
                    file.delete()
                    if (!tmp.renameTo(file)) tmp.delete()
                }
            } catch (error: Throwable) {
                tmp.delete()
                throw error
            }
        }
    }

    fun clear() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    private fun fileFor(key: String): File = File(dir, sha1(key) + ".json")

    private fun sha1(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

data class CachedResponse(val body: String, val ageMs: Long)
