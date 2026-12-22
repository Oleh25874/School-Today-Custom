package com.schooltoday.app.data.local

import android.content.Context
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.DaySchedule
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Сховище єдиного активного знімка на сесію.
 *
 * Файл лежить у `filesDir` (не в `cacheDir`), щоб система не прибрала
 * офлайн-дані сама. Запис атомарний: спочатку повний JSON пишеться в
 * тимчасовий файл, потім один раз підміняє основний. Якщо мережа зникне
 * посеред синхронізації, на диску залишиться попередній валідний знімок.
 */
class SnapshotStore(context: Context) {

    private val dir: File = context.filesDir

    fun read(key: String): StoredSnapshot? {
        val file = fileFor(key)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            val snapshot = root.optJSONObject("snapshot")?.let(SnapshotJson::decode)
                ?: return null
            StoredSnapshot(
                snapshot = snapshot,
                savedAt = root.optLong("savedAt", file.lastModified()),
            )
        }.getOrNull()
    }

    /** Повертає збережений знімок або кидає [IOException], якщо записати не вдалося. */
    fun write(key: String, snapshot: SchoolSnapshot): StoredSnapshot {
        val savedAt = System.currentTimeMillis()
        val body = JSONObject()
            .put("version", 1)
            .put("savedAt", savedAt)
            .put("snapshot", SnapshotJson.encode(snapshot))
            .toString()

        val target = fileFor(key)
        val temp = File.createTempFile("snapshot", ".tmp", dir)
        try {
            FileOutputStream(temp).use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
                output.flush()
            }
            moveAtomically(temp, target)
        } finally {
            temp.delete()
        }
        return StoredSnapshot(snapshot = snapshot, savedAt = savedAt)
    }

    fun clear(key: String) {
        runCatching { fileFor(key).delete() }
        val hash = sha1(key)
        val weekPrefix = "school_week_${hash}_"
        val chatPrefix = "school_chat_${hash}_"
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith(weekPrefix) || file.name.startsWith(chatPrefix)) {
                    file.delete()
                }
            }
        }
    }

    fun readWeek(key: String, weekStart: LocalDate): List<DaySchedule>? {
        val file = weekFileFor(key, weekStart)
        if (!file.exists()) return null
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(SnapshotJson::decodeDaySchedule)
            }
        }.getOrNull()
    }

    fun writeWeek(key: String, weekStart: LocalDate, days: List<DaySchedule>) {
        runCatching {
            val array = JSONArray().apply {
                days.forEach { put(SnapshotJson.encodeDaySchedule(it)) }
            }
            val target = weekFileFor(key, weekStart)
            val temp = File.createTempFile("week", ".tmp", dir)
            try {
                FileOutputStream(temp).use { output ->
                    output.write(array.toString().toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                moveAtomically(temp, target)
            } finally {
                temp.delete()
            }
        }
    }

    private fun weekFileFor(key: String, weekStart: LocalDate): File =
        File(dir, "school_week_${sha1(key)}_${weekStart}.json")

    fun readChatMessages(key: String, chatId: Int): List<ChatMessage>? {
        val file = chatFileFor(key, chatId)
        if (!file.exists()) return null
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(SnapshotJson::decodeChatMessage)
            }
        }.getOrNull()
    }

    fun writeChatMessages(key: String, chatId: Int, messages: List<ChatMessage>) {
        runCatching {
            val array = JSONArray().apply {
                messages.forEach { put(SnapshotJson.encodeChatMessage(it)) }
            }
            val target = chatFileFor(key, chatId)
            val temp = File.createTempFile("chat", ".tmp", dir)
            try {
                FileOutputStream(temp).use { output ->
                    output.write(array.toString().toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                moveAtomically(temp, target)
            } finally {
                temp.delete()
            }
        }
    }

    private fun chatFileFor(key: String, chatId: Int): File =
        File(dir, "school_chat_${sha1(key)}_${chatId}.json")

    private fun moveAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun fileFor(key: String): File = File(dir, "school_snapshot_${sha1(key)}.json")

    private fun sha1(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MAIN_PREFIX = "main"
        const val NASTYA_PREFIX = "nastya"

        /** Ключ сесії: основний акаунт і акаунт Насті ніколи не перетинаються. */
        fun key(prefix: String, userId: String?): String = "$prefix:${userId.orEmpty()}"
    }
}
