package com.schooltoday.app.data.repository

import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.auth.NastyaAuthRepository
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.ClassReaction
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.PeriodRange
import com.schooltoday.app.model.RewardEntry
import com.schooltoday.app.model.RewardGroup
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.SchoolReport
import com.schooltoday.app.model.ReportTypeOption
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Репозиторій для акаунта Насті — використовує Настині ApiClient, SchoolApi, AuthRepository.
 * Лише `weekSchedule`/`weekScheduleFor` — інші методи кидають UnsupportedOperationException,
 * оскільки екран «Розклад Насті» показує виключно розклад.
 * Якщо сесії немає — кидає DataError.Unauthorized, щоб UI показав екран входу.
 */
class NastyaRemoteSchoolRepository(
    private val api: SchoolApi,
    private val auth: NastyaAuthRepository,
) : SchoolRepository {

    private fun requirePupilId(): Int {
        val pupilId = auth.session.value?.selectedPupilId
        if (pupilId == null) {
            throw DataException(DataError.Unauthorized)
        }
        return pupilId
    }

    override suspend fun profile(): UserProfile {
        throw UnsupportedOperationException("Nastya: profile не підтримується")
    }

    override suspend fun weekSchedule(): List<DaySchedule> = coroutineScope {
        weekScheduleFor(LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)))
    }

    override suspend fun weekScheduleFor(weekStart: LocalDate): List<DaySchedule> = coroutineScope {
        val pupilId = requirePupilId()
        val results = (0..6).map { offset ->
            val date = weekStart.plusDays(offset.toLong())
            async {
                date to runCatching { api.daybook(pupilId, date) }
            }
        }.awaitAll()

        if (results.all { it.second.isFailure }) {
            throw results.first().second.exceptionOrNull() ?: DataException(DataError.Unauthorized)
        }

        results.map { (date, result) ->
            DaySchedule(
                date = date,
                dayOfWeekName = date.format(java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.forLanguageTag("uk")))
                    .replaceFirstChar { it.titlecase(java.util.Locale.forLanguageTag("uk")) },
                lessons = result.getOrDefault(emptyList()),
            )
        }
    }

    override suspend fun calendarEvents(): List<CalendarEvent> {
        throw UnsupportedOperationException("Nastya: calendarEvents не підтримується")
    }

    override suspend fun chatList(): List<ChatSummary> {
        throw UnsupportedOperationException("Nastya: chatList не підтримується")
    }

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> {
        throw UnsupportedOperationException("Nastya: chatMessages не підтримується")
    }

    override suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int?): Int {
        throw UnsupportedOperationException("Nastya: sendChatMessage не підтримується")
    }

    override suspend fun updateUser(email: String?, password: String?): Boolean {
        throw UnsupportedOperationException("Nastya: updateUser не підтримується")
    }

    override suspend fun connectUser(code: String): Boolean {
        throw UnsupportedOperationException("Nastya: connectUser не підтримується")
    }

    override suspend fun connectUsers(): List<RemotePupil> {
        throw UnsupportedOperationException("Nastya: connectUsers не підтримується")
    }

    override suspend fun parentNotifications(): List<String> {
        throw UnsupportedOperationException("Nastya: parentNotifications не підтримується")
    }

    override suspend fun diaries(): DiarySnapshot {
        throw UnsupportedOperationException("Nastya: diaries не підтримується")
    }

    override suspend fun daybook(pupilId: Int, date: LocalDate): List<Lesson> {
        return api.daybook(pupilId, date)
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        throw UnsupportedOperationException("Nastya: homeworks не підтримується")
    }

    override suspend fun news(limit: Int): List<NewsItem> {
        throw UnsupportedOperationException("Nastya: news не підтримується")
    }

    override suspend fun schoolClass(): SchoolClass? {
        throw UnsupportedOperationException("Nastya: schoolClass не підтримується")
    }

    override suspend fun rewards(): RewardsSnapshot {
        throw UnsupportedOperationException("Nastya: rewards не підтримується")
    }

    override suspend fun classMessages(): List<ClassMessage> {
        throw UnsupportedOperationException("Nastya: classMessages не підтримується")
    }

    override suspend fun attendance(): AttendanceSnapshot {
        throw UnsupportedOperationException("Nastya: attendance не підтримується")
    }

    override suspend fun reports(): ReportsSnapshot {
        throw UnsupportedOperationException("Nastya: reports не підтримується")
    }

    override suspend fun evaluations(): EvaluationSnapshot {
        throw UnsupportedOperationException("Nastya: evaluations не підтримується")
    }

    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) {
        throw UnsupportedOperationException("Nastya: setHomeworkCompleted не підтримується")
    }
}