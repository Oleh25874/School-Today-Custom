package com.schooltoday.app.data.local

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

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
                output.fd.sync()
            }
            moveAtomically(temp, target)
        } finally {
            temp.delete()
        }
        return StoredSnapshot(snapshot = snapshot, savedAt = savedAt)
    }

    fun clear(key: String) {
        runCatching { fileFor(key).delete() }
    }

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
