package com.schooltoday.app.data.remote

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Безпечний інспектор структури відповідей API (збирає лише назви ключів і типи значень,
 * без персональних даних, ПІБ чи текстів) та HTTP-статусів завантаження зображень.
 */
object ApiDiagnostics {

    private val entries = CopyOnWriteArrayList<String>()

    fun recordJsonStructure(endpoint: String, body: String) {
        val summary = runCatching {
            val trimmed = body.trim()
            when {
                trimmed.startsWith("{") -> {
                    val root = JSONObject(trimmed)
                    describeObject(root, depth = 0)
                }
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    describeArray(arr, depth = 0)
                }
                else -> "raw(len=${trimmed.length})"
            }
        }.getOrElse { "parseError(${it.javaClass.simpleName})" }

        addEntry("[$endpoint]\n$summary")
    }

    fun recordImageAttempt(url: String, status: String) {
        val safeUrl = url.take(120)
        addEntry("[RemoteImage] $status -> $safeUrl")
    }

    fun snapshot(): String = entries.joinToString("\n\n")

    fun clear() {
        entries.clear()
    }

    private fun addEntry(text: String) {
        if (entries.size >= 15) {
            runCatching { entries.removeAt(0) }
        }
        entries.add(text)
    }

    private fun describeObject(obj: JSONObject, depth: Int): String {
        if (depth > 4) return "{...}"
        val parts = mutableListOf<String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            val desc = when (value) {
                null, JSONObject.NULL -> "null"
                is JSONObject -> describeObject(value, depth + 1)
                is JSONArray -> describeArray(value, depth + 1)
                is String -> describeStringShape(value)
                is Number -> "num"
                is Boolean -> "bool"
                else -> value.javaClass.simpleName
            }
            parts.add("$key: $desc")
        }
        return "{ ${parts.joinToString(", ")} }"
    }

    private fun describeArray(arr: JSONArray, depth: Int): String {
        if (arr.length() == 0) return "[]"
        if (depth > 4) return "array[${arr.length()}]"
        // Якщо перші елементи не мають фото-масивів, перевіряємо до 3 елементів, щоб знайти багатший приклад
        var best = arr.opt(0)
        var bestScore = -1
        val checkLimit = minOf(arr.length(), 5)
        for (i in 0 until checkLimit) {
            val candidate = arr.opt(i)
            if (candidate is JSONObject) {
                val score = candidate.toString().length
                if (score > bestScore) {
                    bestScore = score
                    best = candidate
                }
            }
        }
        val elemDesc = when (best) {
            is JSONObject -> describeObject(best, depth + 1)
            is JSONArray -> describeArray(best, depth + 1)
            is String -> describeStringShape(best)
            is Number -> "num"
            is Boolean -> "bool"
            else -> "any"
        }
        return "array[${arr.length()}]($elemDesc)"
    }

    private fun describeStringShape(value: String): String = when {
        value.isBlank() -> "str(empty)"
        value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ->
            "url(${value.substringBefore('?').take(45)})"
        value.startsWith("data:image/", ignoreCase = true) -> "data:image(len=${value.length})"
        value.startsWith("/") -> "path(${value.take(35)})"
        else -> "str(len=${value.length})"
    }
}
