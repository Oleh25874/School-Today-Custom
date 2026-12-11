package com.schooltoday.app.data.remote

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * Часова зона школи. Дати з сервера завжди трактуємо в ній, а не в зоні
 * пристрою: інакше у подорожі урок чи оцінка «переїжджає» на інший день.
 */
private val ApiZone: ZoneId = ZoneId.of("Europe/Kyiv")

/**
 * .NET серіалізує поля то в PascalCase, то в camelCase, тому дивимось на всі
 * варіанти без урахування регістру. Відсутнє поле — це null, а не виняток:
 * клієнт має пережити нову версію API.
 */
internal fun JSONObject?.raw(vararg names: String): Any? {
    val obj = this ?: return null
    val keys = obj.keys().asSequence().toList()
    for (name in names) {
        val key = keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: continue
        val value = obj.opt(key) ?: continue
        if (value == JSONObject.NULL) continue
        return value
    }
    return null
}

internal fun JSONObject?.string(vararg names: String): String? =
    raw(*names)?.let { value ->
        when (value) {
            is String -> value.takeIf { it.isNotBlank() }
            is Number -> value.toString()
            is Boolean -> value.toString()
            else -> null
        }
    }

internal fun JSONObject?.int(vararg names: String): Int? =
    when (val value = raw(*names)) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull() ?: value.trim().toDoubleOrNull()?.toInt()
        else -> null
    }

internal fun JSONObject?.double(vararg names: String): Double? =
    when (val value = raw(*names)) {
        is Number -> value.toDouble()
        is String -> value.trim().replace(',', '.').toDoubleOrNull()
        else -> null
    }

internal fun JSONObject?.bool(vararg names: String): Boolean? =
    when (val value = raw(*names)) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> value.equals("true", ignoreCase = true) || value == "1"
        else -> null
    }

internal fun JSONObject?.obj(vararg names: String): JSONObject? = raw(*names) as? JSONObject

internal fun JSONObject?.array(vararg names: String): JSONArray? = raw(*names) as? JSONArray

/** Ітерує масив об'єктів, пропускаючи все, що не є об'єктом. */
internal fun JSONArray?.objects(): List<JSONObject> {
    val array = this ?: return emptyList()
    return (0 until array.length()).mapNotNull { index -> array.optJSONObject(index) }
}

/** Масив рядків (часи входу, назви тощо) — кожен елемент як є. */
internal fun JSONArray?.strings(): List<String> {
    val array = this ?: return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        when (val value = array.opt(index)) {
            is String -> value.takeIf { it.isNotBlank() }
            is Number -> value.toString()
            else -> null
        }
    }
}

/**
 * Частина відповідей загорнута в `ApiResult<T>` — тоді дані лежать у `Result`.
 * Якщо `Result` немає, відповідь уже є самою моделлю.
 */
internal fun JSONObject?.unwrap(): JSONObject? {
    val obj = this ?: return null
    return obj.obj("Result") ?: obj
}

internal fun JSONObject?.unwrapArray(): List<JSONObject> {
    val obj = this ?: return emptyList()
    obj.array("Result")?.let { return it.objects() }
    return if (obj.has("Result")) emptyList() else listOf(obj)
}

/** `ApiResult.Message` або `ExecuteResult.Message` — текст помилки з сервера. */
internal fun JSONObject?.apiMessage(): String? = string("Message")

/** Відповідь може бути масивом або обʼєктом із `Result` — обидва варіанти в API. */
internal fun parseObjectList(body: String): List<JSONObject> = runCatching {
    when (val parsed = JSONTokener(body).nextValue()) {
        is JSONArray -> parsed.objects()
        is JSONObject -> parsed.unwrapArray()
        else -> emptyList()
    }
}.getOrDefault(emptyList())

/** .NET віддає дати як ISO, `/Date(...)/` або з мілісекундами. */
internal fun String?.toLocalDateOrNull(): LocalDate? {
    val text = this?.trim().orEmpty()
    if (text.isBlank()) return null
    return runCatching { LocalDate.parse(text.take(10)) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(text).toLocalDate() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(text).toLocalDate() }.getOrNull()
        ?: runCatching { Instant.parse(text).atZone(ApiZone).toLocalDate() }
            .getOrNull()
        ?: Regex("""/Date\((-?\d+)""")
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
            ?.let { millis -> Instant.ofEpochMilli(millis).atZone(ApiZone).toLocalDate() }
}

/** Дата й час повідомлення: .NET віддає ISO або `/Date(...)/`. */
internal fun String?.toLocalDateTimeOrNull(): LocalDateTime? {
    val text = this?.trim().orEmpty()
    if (text.isBlank()) return null
    return runCatching { LocalDateTime.parse(text.take(19)) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(text).toLocalDateTime() }.getOrNull()
        ?: runCatching { Instant.parse(text).atZone(ApiZone).toLocalDateTime() }
            .getOrNull()
        ?: Regex("""/Date\((-?\d+)""")
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
            ?.let { millis ->
                Instant.ofEpochMilli(millis).atZone(ApiZone).toLocalDateTime()
            }
}

private val HEX_HTML_ENTITY_REGEX = Regex("&#x([0-9a-fA-F]+);")
private val DEC_HTML_ENTITY_REGEX = Regex("&#(\\d+);")

internal fun String.decodeHtmlEntities(): String {
    val named = this
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&laquo;", "«")
        .replace("&raquo;", "»")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
    val withHex = HEX_HTML_ENTITY_REGEX.replace(named) { match ->
        match.groupValues[1].toIntOrNull(16)?.let { code ->
            String(Character.toChars(code))
        } ?: match.value
    }
    return DEC_HTML_ENTITY_REGEX.replace(withHex) { match ->
        match.groupValues[1].toIntOrNull()?.let { code ->
            String(Character.toChars(code))
        } ?: match.value
    }
}

/** Новинні тексти приходять HTML-ом; теги й entity прибираємо для звичайного тексту. */
internal fun String?.stripHtml(): String = this.orEmpty()
    .replace(Regex("<[^>]+>"), " ")
    .decodeHtmlEntities()
    .replace(Regex("\\s+"), " ")
    .trim()

/**
 * Перетворює HTML-текст новини у структурований текст із збереженням абзаців і списків.
 */
internal fun String?.htmlToStructuredText(): String {
    val raw = this.orEmpty()
    if (raw.isBlank()) return ""
    return raw
        .replace("\r\n", "\n")
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</(p|div|h[1-6]|tr|blockquote)>", RegexOption.IGNORE_CASE), "\n\n")
        .replace(Regex("<(p|div|h[1-6]|blockquote)[^>]*>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "\n• ")
        .replace(Regex("</li>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), " ")
        .decodeHtmlEntities()
        .lines()
        .map { it.replace(Regex("[ \\t]+"), " ").trim() }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

/** Витягує URL-и зображень з HTML-розмітки (`<img src="...">`). */
internal fun extractImageUrlsFromHtml(html: String?): List<String> {
    if (html.isNullOrBlank()) return emptyList()
    val imgRegex = Regex("""<img[^>]+(?:src|data-src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    return imgRegex.findAll(html)
        .mapNotNull {
            it.groupValues.getOrNull(1)
                ?.trim()
                ?.replace("&amp;", "&")
                ?.takeIf { url -> url.isNotBlank() }
        }
        .toList()
}
