package com.schooltoday.app.data.local

import android.content.Context
import com.schooltoday.app.model.Lesson
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Дисковий кеш денних уроків (`GetPupilDaybook`) для погляду в минуле.
 *
 * Щоденнику потрібні попередні уроки того самого предмета, щоб знайти
 * домашнє завдання, яке задали на `L_{i-1}` і здають на `L_i`. Тижневий
 * офлайн-знімок містить лише поточний тиждень, тому минулі дні тримаємо
 * окремим невеликим JSON-файлом. Він і є офлайн-фолбеком, коли мережа
 * недоступна.
 */
class DaybookCache(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    /** Повертає збережений день або null, якщо його немає/файл пошкоджено. */
    @Synchronized
    fun read(pupilId: Int, date: LocalDate): List<Lesson>? {
        val dayKey = key(pupilId, date)
        val array = readRoot().optJSONArray(dayKey) ?: return null
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let(SnapshotJson::decodeLesson)
        }
    }

    /** Записує день; старі записи (понад [MAX_AGE_DAYS]) прибираються. */
    @Synchronized
    fun write(pupilId: Int, date: LocalDate, lessons: List<Lesson>) {
        val root = readRoot()
        root.put(
            key(pupilId, date),
            JSONArray().apply {
                lessons.forEach { put(SnapshotJson.encodeLesson(it)) }
            },
        )
        prune(root)
        writeRoot(root)
    }

    /** Очищає дисковий кеш денних уроків (при явному виході з акаунта). */
    @Synchronized
    fun clear() {
        runCatching { file.delete() }
    }

    private fun readRoot(): JSONObject = runCatching {
        if (!file.exists()) return@runCatching JSONObject()
        JSONObject(file.readText())
    }.getOrElse { JSONObject() }

    private fun writeRoot(root: JSONObject) {
        runCatching {
            val temp = File.createTempFile("daybook", ".tmp", file.parentFile)
            try {
                temp.writeText(root.toString())
                if (!temp.renameTo(file)) {
                    file.delete()
                    temp.renameTo(file)
                }
            } finally {
                temp.delete()
            }
        }
    }

    /** Не тримаємо вічний архів: щоденнику вистачає кількох тижнів історії. */
    private fun prune(root: JSONObject) {
        val cutoff = LocalDate.now().minusDays(MAX_AGE_DAYS).toEpochDay()
        val keys = root.keys().asSequence().toList()
        keys.forEach { name ->
            val epochDay = name.substringAfterLast(':').toLongOrNull() ?: return@forEach
            if (epochDay < cutoff) root.remove(name)
        }
    }

    private fun key(pupilId: Int, date: LocalDate): String = "$pupilId:${date.toEpochDay()}"

    private companion object {
        const val FILE_NAME = "school_daybook_cache.json"
        const val MAX_AGE_DAYS = 60L
    }
}
