package com.schooltoday.app.data.repository

import com.schooltoday.app.data.demo.DemoData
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
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * Демо-реалізація для розробки без шкільного акаунта: ті самі екрани,
 * але дані з пам'яті. Вмикається лише в debug-збірці й лише доки немає сесії.
 *
 * Затримка імітує мережу, щоб стани завантаження перевірялись насправді.
 */
class DemoSchoolRepository(
    private val latencyMs: Long = 250L,
) : SchoolRepository {

    private val data = DemoData()
    private val homeworks = data.homeworks.toMutableList()

    /** Надіслані в демо повідомлення: зберігаються, поки живий репозиторій. */
    private val demoMessages: MutableMap<Int, MutableList<ChatMessage>> =
        data.chatMessages.mapValues { (_, value) -> value.toMutableList() }.toMutableMap()

    override suspend fun profile(): UserProfile {
        delay(latencyMs)
        return data.currentUser
    }

    override suspend fun weekSchedule(): List<DaySchedule> {
        delay(latencyMs)
        return data.weekSchedule
    }

    override suspend fun weekScheduleFor(weekStart: java.time.LocalDate): List<DaySchedule> {
        delay(latencyMs)
        return data.weekSchedule
    }

    override suspend fun diaries(): DiarySnapshot {
        delay(latencyMs)
        return DiarySnapshot(
            periods = data.periods,
            currentPeriodId = data.currentPeriodId,
            entries = data.diaries,
        )
    }

    override suspend fun daybook(pupilId: Int, date: java.time.LocalDate): List<Lesson> {
        delay(latencyMs)
        return data.weekSchedule
            .firstOrNull { it.date == date }?.lessons
            ?: emptyList()
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        delay(latencyMs)
        return homeworks.toList()
    }

    override suspend fun rewards(): RewardsSnapshot {
        delay(latencyMs)
        return data.rewards
    }

    override suspend fun classMessages(): List<ClassMessage> {
        delay(latencyMs)
        return data.classMessages
    }

    override suspend fun attendance(): AttendanceSnapshot {
        delay(latencyMs)
        return data.attendance
    }

    override suspend fun calendarEvents(): List<CalendarEvent> {
        delay(latencyMs)
        return data.calendarEvents
    }

    override suspend fun chatList(): List<ChatSummary> {
        delay(latencyMs)
        return data.chatList
    }

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> {
        delay(latencyMs)
        return demoMessages[chatId].orEmpty().toList()
    }

    override suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int?): Int {
        delay(latencyMs)
        val messages = demoMessages.getOrPut(chatId) { mutableListOf() }
        val id = (messages.maxOfOrNull { it.id } ?: 0) + 1
        messages += ChatMessage(
            id = id,
            author = data.currentUser.name,
            text = text,
            created = LocalDateTime.now(),
            isReceived = false,
        )
        return id
    }

    override suspend fun updateUser(email: String?, password: String?): Boolean {
        delay(latencyMs)
        return true
    }

    override suspend fun connectUser(code: String): Boolean {
        delay(latencyMs)
        return code == "DEMO123"
    }

    override suspend fun connectUsers(): List<RemotePupil> {
        delay(latencyMs)
        return data.chatList.mapNotNull { chat ->
            RemotePupil(id = chat.id, name = chat.name, className = "")
        }
    }

    override suspend fun parentNotifications(): List<String> {
        delay(latencyMs)
        return listOf(
            "У п’ятницю навчання закінчується о 12:00.",
            "Завтра батьківські зустрічі о 18:00.",
        )
    }

    override suspend fun reports(): ReportsSnapshot {
        delay(latencyMs)
        return data.reports
    }

    override suspend fun evaluations(): EvaluationSnapshot {
        delay(latencyMs)
        return data.evaluations
    }

    override suspend fun news(limit: Int): List<NewsItem> {
        delay(latencyMs)
        return data.news.take(limit)
    }

    override suspend fun schoolClass(): SchoolClass {
        delay(latencyMs)
        return data.schoolClass
    }

    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) {
        val index = homeworks.indexOfFirst { it.id == id }
        if (index >= 0) {
            homeworks[index] = homeworks[index].copy(isCompleted = completed)
        }
    }
}
