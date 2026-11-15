package com.schooltoday.app.data.repository

import com.schooltoday.app.data.demo.DemoData
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.delay

/**
 * Тимчасова реалізація на демо-даних: дозволяє довести екрани й навігацію
 * до появи мережі. На етапі 5 її замінить [com.schooltoday.app.data.remote.RemoteSchoolRepository].
 *
 * Затримка імітує мережу, щоб стани завантаження й помилок були справжніми,
 * а не декоративними.
 */
class DemoSchoolRepository(
    private val latencyMs: Long = 250L,
) : SchoolRepository {

    private val data = DemoData()
    private val homeworks = data.homeworks.toMutableList()

    override suspend fun profile(): UserProfile {
        delay(latencyMs)
        return data.currentUser
    }

    override suspend fun weekSchedule(): List<DaySchedule> {
        delay(latencyMs)
        return data.weekSchedule
    }

    override suspend fun diaries(): List<DisciplineDiary> {
        delay(latencyMs)
        return data.diaries
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        delay(latencyMs)
        return homeworks.toList()
    }

    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) {
        val index = homeworks.indexOfFirst { it.id == id }
        if (index >= 0) {
            homeworks[index] = homeworks[index].copy(isCompleted = completed)
        }
    }
}
