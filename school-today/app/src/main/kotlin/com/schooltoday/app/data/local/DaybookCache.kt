package com.schooltoday.app.data.local

import android.content.Context
import com.schooltoday.app.model.Lesson
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/**
 * Дисковий і RAM-кеш денних уроків (`GetPupilDaybook`) для погляду в минуле.
 *
 * Тримає `JSONObject` у пам'яті після першого читання, тому повторні `read()`
 * працюють за O(1) без дискового I/O, а `write()` не перечитує файл з диска
 * і виконує атомарний запис через `Files.move`.
 */
class DaybookCache(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private var memoryRoot: JSONObject? = null
    private var writesSincePrune = 0

    /** Повертає збережений день або null, якщо його немає/файл пошкоджено. */
    @Synchronized
    fun read(pupilId: Int, date: LocalDate): List<Lesson>? {
        val dayKey = key(pupilId, date)
        val array = loadRoot().optJSONArray(dayKey) ?: return null
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let(SnapshotJson::decodeLesson)
        }
    }

    /** Записує день; старі записи (понад [MAX_AGE_DAYS]) періодично прибираються. */
    @Synchronized
    fun write(pupilId: Int, date: LocalDate, lessons: List<Lesson>) {
        val root = loadRoot()
        root.put(
            key(pupilId, date),
            JSONArray().apply {
                lessons.forEach { put(SnapshotJson.encodeLesson(it)) }
            },
        )
        writesSincePrune++
        if (writesSincePrune >= PRUNE_INTERVAL) {
            prune(root)
            writesSincePrune = 0
        }
        writeRoot(root)
    }

    /** Очищає дисковий і RAM-кеш денних уроків (при явному виході з акаунта). */
    @Synchronized
    fun clear() {
        memoryRoot = JSONObject()
        writesSincePrune = 0
        runCatching { file.delete() }
    }

    private fun loadRoot(): JSONObject {
        memoryRoot?.let { return it }
        val loaded = runCatching {
            if (!file.exists()) return@runCatching JSONObject()
            JSONObject(file.readText())
        }.getOrElse { JSONObject() }
        memoryRoot = loaded
        return loaded
    }

    private fun writeRoot(root: JSONObject) {
        runCatching {
            val parent = file.parentFile ?: return
            val temp = File.createTempFile("daybook", ".tmp", parent)
            try {
                FileOutputStream(temp).use { output ->
                    output.write(root.toString().toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                try {
                    Files.move(
                        temp.toPath(),
                        file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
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
        const val PRUNE_INTERVAL = 12
    }
}
