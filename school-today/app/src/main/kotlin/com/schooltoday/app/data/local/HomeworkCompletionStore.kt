package com.schooltoday.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Постійне локальне сховище відміток виконання домашніх завдань.
 *
 * Зберігає множину виконаних ID завдань окремо для кожного `pupilId`,
 * щоб відмітки переживали перезапуск застосунку та не змішувалися між дітьми.
 */
class HomeworkCompletionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun completedIds(pupilId: Int): Set<String> =
        prefs.getStringSet(keyFor(pupilId), emptySet())?.toSet().orEmpty()

    @Synchronized
    fun isCompleted(pupilId: Int, homeworkId: String): Boolean =
        homeworkId in completedIds(pupilId)

    @Synchronized
    fun setCompleted(pupilId: Int, homeworkId: String, completed: Boolean) {
        val updated = completedIds(pupilId).toMutableSet()
        if (completed) updated.add(homeworkId) else updated.remove(homeworkId)
        prefs.edit { putStringSet(keyFor(pupilId), updated) }
    }

    @Synchronized
    fun clearAll() {
        prefs.edit { clear() }
    }

    private fun keyFor(pupilId: Int): String = "completed_$pupilId"

    private companion object {
        const val FILE_NAME = "homework_completion"
    }
}
