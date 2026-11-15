package com.schooltoday.app.data.repository

import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.UserProfile

/**
 * Єдине джерело даних для екранів. Реалізацій може бути кілька
 * (демо зараз, мережа й кеш на етапі 5), але екрани бачать лише цей інтерфейс.
 *
 * Методи кидають [com.schooltoday.app.data.DataException] — ViewModel перетворює
 * її в стан помилки, тому сам репозиторій не знає нічого про Compose.
 */
interface SchoolRepository {

    /** Профіль поточного користувача (батько/мати або учень). */
    suspend fun profile(): UserProfile

    /** Розклад на поточний тиждень, понеділок першим. */
    suspend fun weekSchedule(): List<DaySchedule>

    /** Щоденник з оцінками за весь навчальний рік. */
    suspend fun diaries(): List<DisciplineDiary>

    /** Усі домашні завдання, найближчі першими. */
    suspend fun homeworks(): List<HomeworkItem>

    /** Локальна позначка «виконано» — поки що лише в пам'яті. */
    suspend fun setHomeworkCompleted(id: String, completed: Boolean)
}
