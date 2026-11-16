package com.schooltoday.app.data.repository

import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.data.remote.UkrainianWeekdays
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Справжні дані зі school-today.com. Дитина (pupilID) береться з сесії,
 * бо батько може мати кількох дітей.
 *
 * Тиждень розкладу й домашні завдання складаються з денних запитів
 * `GetPupilDaybook` — паралельно, по одному на день.
 */
class RemoteSchoolRepository(
    private val api: SchoolApi,
    private val auth: AuthRepository,
) : SchoolRepository {

    /** Локальні позначки «виконано» до появи запису на сервер. */
    private val localCompleted = mutableMapOf<String, Boolean>()

    override suspend fun profile(): UserProfile {
        val session = requireSession()
        val selected = session.selectedPupil
        return UserProfile(
            id = session.userId,
            name = session.name,
            email = session.email,
            roleName = session.roleName,
            schoolName = "",
            className = selected?.className.orEmpty(),
            children = session.pupils.map { pupil ->
                com.schooltoday.app.model.ChildInfo(
                    id = pupil.id.toString(),
                    name = pupil.name,
                    className = pupil.className,
                    schoolName = "",
                )
            },
            selectedChildId = selected?.id?.toString(),
        )
    }

    override suspend fun weekSchedule(): List<DaySchedule> = coroutineScope {
        val pupilId = requirePupilId()
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val results = (0..6).map { offset ->
            val date = monday.plusDays(offset.toLong())
            async {
                date to runCatching { api.daybook(pupilId, date) }
            }
        }.awaitAll()

        // Якщо не вдалось жодного дня — це помилка, а не порожній тиждень.
        if (results.all { it.second.isFailure }) {
            throw results.first().second.exceptionOrNull() ?: IllegalStateException()
        }

        results.map { (date, result) ->
            DaySchedule(
                date = date,
                dayOfWeekName = UkrainianWeekdays[date.dayOfWeek.value - 1],
                lessons = result.getOrDefault(emptyList()),
            )
        }
    }

    override suspend fun diaries(): DiarySnapshot {
        val pupilId = requirePupilId()
        return api.progress(pupilId)
    }

    override suspend fun rewards(): RewardsSnapshot = api.rewards(requirePupilId())

    override suspend fun attendance(): AttendanceSnapshot = api.attendance(requirePupilId())

    override suspend fun calendarEvents(): List<CalendarEvent> = api.calendarEvents(requirePupilId())

    override suspend fun chatList(): List<ChatSummary> {
        requireSession()
        return api.chatList()
    }

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> {
        requireSession()
        return api.chatMessages(chatId)
    }

    override suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int?): Int {
        requireSession()
        return api.sendChatMessage(chatId, text, replyToId)
    }

    override suspend fun updateUser(email: String?, password: String?): Boolean {
        val session = requireSession()
        return api.updateUser(session.userId, email, password)
    }

    override suspend fun connectUser(code: String): Boolean {
        requireSession()
        return api.connectUser(code)
    }

    override suspend fun connectUsers(): List<RemotePupil> {
        requireSession()
        return api.connectUsers()
    }

    override suspend fun parentNotifications(): List<String> {
        requireSession()
        return api.parentNotifications()
    }

    override suspend fun reports(): ReportsSnapshot = api.reports(requirePupilId())

    override suspend fun classMessages(): List<ClassMessage> {
        val session = requireSession()
        val classId = api.schoolClass(session.selectedPupil?.id)?.id ?: return emptyList()
        return api.classMessages(classId)
    }

    override suspend fun news(limit: Int): List<NewsItem> {
        requireSession()
        return api.news(limit)
    }

    override suspend fun schoolClass(): SchoolClass? {
        val session = requireSession()
        val schoolClass = api.schoolClass(session.selectedPupil?.id)
            ?: return null
        val ownPupilIds = session.pupils.mapTo(HashSet()) { it.id }
        return schoolClass.copy(
            pupils = schoolClass.pupils.map { pupil ->
                pupil.copy(isMine = pupil.id in ownPupilIds)
            },
        )
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        val pupilId = requirePupilId()
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        return api.homework(pupilId, monday)
            .map { it.copy(isCompleted = localCompleted[it.id] ?: it.isCompleted) }
            .sortedBy { it.dueDate }
    }

    /**
     * Позначку «виконано» сервер поки не отримує — для цього потрібен
     * `TimetableItem/SaveTimetableHomework` з ID уроку й статусом. Тримаємо
     * позначку локально в межах сесії.
     */
    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) {
        localCompleted[id] = completed
    }

    private fun requireSession() = auth.session.value
        ?: throw DataException(DataError.Unauthorized)

    private fun requirePupilId(): Int = requireSession().selectedPupil?.id
        ?: throw DataException(DataError.Unauthorized)
}
