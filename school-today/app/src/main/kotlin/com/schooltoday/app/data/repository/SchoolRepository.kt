package com.schooltoday.app.data.repository

import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile

/**
 * Єдине джерело даних для екранів. Реалізацій дві: мережева (справжній
 * school-today.com) і демо (лише debug). Екрани бачать тільки цей інтерфейс.
 *
 * Методи кидають [com.schooltoday.app.data.DataException] — ViewModel перетворює
 * її в стан помилки, тому сам репозиторій не знає нічого про Compose.
 */
interface SchoolRepository {

    /** Профіль поточного користувача (батько/мати або учень). */
    suspend fun profile(): UserProfile

    /** Розклад на поточний тиждень, понеділок першим. */
    suspend fun weekSchedule(): List<DaySchedule>

    /** Розклад на тиждень, що починається із заданого понеділка. */
    suspend fun weekScheduleFor(weekStart: java.time.LocalDate): List<DaySchedule>

    /** Події календаря школи: зустрічі, новини, дні народження. */
    suspend fun calendarEvents(): List<CalendarEvent>

    /** Список чатів, нові зверху. */
    suspend fun chatList(): List<ChatSummary>

    /** Повідомлення діалогу, від старих до нових. */
    suspend fun chatMessages(chatId: Int): List<ChatMessage>

    /** Надсилає повідомлення в чат; повертає ID створеного повідомлення. */
    suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int? = null): Int

    /** Зміна даних облікового запису (пошта / пароль). */
    suspend fun updateUser(email: String?, password: String?): Boolean

    /** Підключення дитини за кодом запросу. */
    suspend fun connectUser(code: String): Boolean

    /** Список підключених дітей. */
    suspend fun connectUsers(): List<RemotePupil>

    /** Сповіщення батьків. */
    suspend fun parentNotifications(): List<String>

    /** Щоденник: семестри й оцінки за кожен із них. */
    suspend fun diaries(): DiarySnapshot

    /** Уроки однієї дитини на одну дату (щоденник-день). */
    suspend fun daybook(pupilId: Int, date: java.time.LocalDate): List<Lesson>

    /** Домашні завдання на поточний тиждень. */
    suspend fun homeworks(): List<HomeworkItem>

    /** Останні оголошення школи для головної. */
    suspend fun news(limit: Int = 3): List<NewsItem>

    /** Клас обраної дитини з однокласниками; null — якщо школа не має списку. */
    suspend fun schoolClass(): SchoolClass?

    /** Заохочення обраної дитини: бали за уроки й активності. */
    suspend fun rewards(): RewardsSnapshot

    /** Повідомлення класної стіни, найновіші першими. */
    suspend fun classMessages(): List<ClassMessage>

    /** Відвідуваність обраної дитини за весь період. */
    suspend fun attendance(): AttendanceSnapshot

    /** Табелі, довідки й зауваження школи. */
    suspend fun reports(): ReportsSnapshot

    /** Архів табелів і свідоцтв за поточний і минулі навчальні роки. */
    suspend fun evaluations(): EvaluationSnapshot

    /** Позначка «виконано» (поки що локальна — запису на сервер ще немає). */
    suspend fun setHomeworkCompleted(id: String, completed: Boolean)
}
