package com.schooltoday.app.data.repository

import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile

/**
 * Джерело даних для користувача без сесії (release-збірка).
 *
 * Замість того щоб у кожному екрані робити мережевий запит, який однаково
 * отримає 401, репозиторій одразу повертає [DataError.Unauthorized] —
 * екран показує картку «Потрібен вхід» без зайвого трафіку.
 */
class GuestSchoolRepository : SchoolRepository {

    private fun notSignedIn(): Nothing = throw DataException(DataError.Unauthorized)

    override suspend fun profile(): UserProfile = notSignedIn()

    override suspend fun weekSchedule(): List<DaySchedule> = notSignedIn()

    override suspend fun weekScheduleFor(weekStart: java.time.LocalDate): List<DaySchedule> = notSignedIn()

    override suspend fun calendarEvents(): List<CalendarEvent> = notSignedIn()

    override suspend fun chatList(): List<ChatSummary> = notSignedIn()

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> = notSignedIn()

    override suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int?): Int =
        notSignedIn()

    override suspend fun updateUser(email: String?, password: String?): Boolean = notSignedIn()

    override suspend fun connectUser(code: String): Boolean = notSignedIn()

    override suspend fun connectUsers(): List<RemotePupil> = notSignedIn()

    override suspend fun parentNotifications(): List<String> = notSignedIn()

    override suspend fun diaries(): DiarySnapshot = notSignedIn()

    override suspend fun daybook(pupilId: Int, date: java.time.LocalDate): List<Lesson> = notSignedIn()

    override suspend fun homeworks(): List<HomeworkItem> = notSignedIn()

    override suspend fun news(limit: Int): List<NewsItem> = notSignedIn()

    override suspend fun schoolClass(): SchoolClass? = notSignedIn()

    override suspend fun rewards(): RewardsSnapshot = notSignedIn()

    override suspend fun classMessages(): List<ClassMessage> = notSignedIn()

    override suspend fun attendance(): AttendanceSnapshot = notSignedIn()

    override suspend fun reports(): ReportsSnapshot = notSignedIn()

    override suspend fun evaluations(): EvaluationSnapshot = notSignedIn()

    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) = notSignedIn()
}
