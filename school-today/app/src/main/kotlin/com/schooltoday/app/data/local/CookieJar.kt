package com.schooltoday.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Інтерфейс для сховища cookie — дозволяє мати кілька незалежних реалізацій
 * (наприклад, для основного акаунту та для акаунту Насті).
 */
interface CookieStore {
    fun header(): String?
    fun store(setCookieHeaders: List<String>)
    fun clear()
}

/**
 * Власне сховище cookie замість системного `CookieManager`.
 *
 * Причина: `CookieManager` живе всередині WebView-провайдера, який на частині
 * пристроїв вимкнений або зламаний, а нам потрібна лише пара `name=value` для
 * одного хоста. Свій jar працює завжди, детерміновано зберігається на диску
 * й очищається разом із сесією.
 *
 * Зберігаємо лише name/value та термін дії: шлях, домен і прапорці `HttpOnly`
 * для одного хоста нічого не змінюють.
 */
class CookieJar(context: Context) : CookieStore {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("cookies", Context.MODE_PRIVATE)

    /**
     * Рядок для заголовка `Cookie` або null, якщо живих cookie немає.
     *
     * Методи синхронізовані: запити йдуть паралельно (тиждень розкладу — сім
     * одночасних), і без цього два одночасні `store()` могли затерти
     * `Set-Cookie` один одного.
     */
    @Synchronized
    override fun header(): String? {
        val alive = expiry().filterValues { it > System.currentTimeMillis() }
        if (alive.isEmpty()) return null
        val stored = values()
        return alive.keys
            .mapNotNull { name -> stored[name]?.let { "$name=$it" } }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("; ")
    }

    /** Розбирає всі `Set-Cookie` відповіді; прострочені cookie видаляє. */
    @Synchronized
    override fun store(setCookieHeaders: List<String>) {
        if (setCookieHeaders.isEmpty()) return

        val expiryMap = expiry().toMutableMap()
        val valueMap = values().toMutableMap()

        setCookieHeaders.forEach { raw ->
            val parts = raw.split(';')
            val pair = parts.firstOrNull()?.trim().orEmpty()
            val separator = pair.indexOf('=')
            if (separator <= 0) return@forEach

            val name = pair.substring(0, separator).trim()
            val value = pair.substring(separator + 1).trim()
            if (name.isEmpty()) return@forEach

            var maxAge: Long? = null
            var expires: Long? = null

            parts.drop(1).map { it.trim() }.forEach { attribute ->
                val lower = attribute.lowercase()
                when {
                    lower.startsWith("max-age=") -> {
                        val seconds = attribute.substringAfter('=').trim().toLongOrNull() ?: 0L
                        maxAge = if (seconds <= 0) 0L else System.currentTimeMillis() + seconds * 1000
                    }

                    lower.startsWith("expires=") -> {
                        expires = runCatching {
                            ZonedDateTime.parse(
                                attribute.substringAfter('=').trim(),
                                DateTimeFormatter.RFC_1123_DATE_TIME,
                            ).toInstant().toEpochMilli()
                        }.getOrNull()
                    }
                }
            }

            // За RFC 6265 Max-Age має приоритет над Expires.
            val deadline = maxAge ?: expires ?: Long.MAX_VALUE
            if (deadline <= System.currentTimeMillis()) {
                expiryMap.remove(name)
                valueMap.remove(name)
            } else {
                expiryMap[name] = deadline
                valueMap[name] = value
            }
        }

        persist(expiryMap, valueMap)
    }

    @Synchronized
    override fun clear() {
        prefs.edit { clear() }
    }

    private fun values(): Map<String, String> {
        val raw = prefs.getString(KEY_VALUES, null) ?: return emptyMap()
        val decoded = KeystoreCipher.decrypt(raw) ?: return emptyMap()
        if (!KeystoreCipher.isEncrypted(raw) && decoded.isNotEmpty()) {
            prefs.edit { putString(KEY_VALUES, KeystoreCipher.encrypt(decoded)) }
        }
        return decoded
            .split(RECORD_SEPARATOR)
            .mapNotNull { record ->
                val index = record.indexOf(FIELD_SEPARATOR)
                if (index <= 0) null else record.substring(0, index) to record.substring(index + 1)
            }
            .toMap()
    }

    private fun expiry(): Map<String, Long> =
        prefs.getString(KEY_EXPIRY, null)
            ?.split(RECORD_SEPARATOR)
            ?.mapNotNull { record ->
                val index = record.lastIndexOf(FIELD_SEPARATOR)
                if (index <= 0) return@mapNotNull null
                val name = record.substring(0, index)
                val time = record.substring(index + 1).toLongOrNull() ?: return@mapNotNull null
                name to time
            }
            ?.toMap()
            .orEmpty()

    private fun persist(expiryMap: Map<String, Long>, valueMap: Map<String, String>) {
        val alive = expiryMap.filterValues { it > System.currentTimeMillis() }
        prefs.edit {
            putString(
                KEY_EXPIRY,
                alive.entries.joinToString(RECORD_SEPARATOR) { (name, time) -> "$name$FIELD_SEPARATOR$time" },
            )
            putString(
                KEY_VALUES,
                KeystoreCipher.encrypt(
                    alive.keys
                        .mapNotNull { name -> valueMap[name]?.let { "$name$FIELD_SEPARATOR$it" } }
                        .joinToString(RECORD_SEPARATOR),
                ),
            )
        }
    }

    private companion object {
        const val KEY_EXPIRY = "expiry"
        const val KEY_VALUES = "values"
        const val RECORD_SEPARATOR = "\u001E"
        const val FIELD_SEPARATOR = "\u001F"
    }
}
