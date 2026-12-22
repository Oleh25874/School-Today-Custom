package com.schooltoday.app.data.repository

import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.remote.SchoolApi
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
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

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
    /** Дисковий кеш денних уроків — офлайн-фолбек для погляду в минуле. */
    private val daybookCache: com.schooltoday.app.data.local.DaybookCache? = null,
    /** Постійне сховище відміток виконаних домашніх завдань. */
    private val homeworkCompletionStore: com.schooltoday.app.data.local.HomeworkCompletionStore? = null,
) : SchoolRepository, RefreshableRepository {

    /**
     * Локальні позначки «виконано» до появи запису на сервер.
     * Кеші потокобезпечні: вкладки й дні можуть вантажитися одночасно.
     */
    private val localCompleted = ConcurrentHashMap<String, Boolean>()

    /** In-memory кеш для миттєвого перемикання днів і вкладок (TTL = 10 хв). */
    private val weekScheduleCache = ConcurrentHashMap<String, Cached<List<DaySchedule>>>()
    private val daybookCacheMemory = ConcurrentHashMap<String, Cached<List<Lesson>>>()
    private val inFlightDaybook = ConcurrentHashMap<String, CompletableDeferred<List<Lesson>>>()
    private val progressCache = ConcurrentHashMap<Int, Cached<DiarySnapshot>>()
    private val evaluationsCache = ConcurrentHashMap<Int, Cached<EvaluationSnapshot>>()

    private data class Cached<T>(val value: T, val ts: Long) {
        fun isFresh(ttlMs: Long): Boolean = System.currentTimeMillis() - ts < ttlMs
    }

    companion object {
        private const val CACHE_TTL_MS = 10 * 60 * 1000L
    }

    /** Перед повною синхронізацією скидаємо короткоживучий кеш пам'яті. */
    override fun clearMemoryCache() {
        weekScheduleCache.clear()
        daybookCacheMemory.clear()
        progressCache.clear()
        evaluationsCache.clear()
    }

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
        weekScheduleFor(LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)))
    }

    override suspend fun weekScheduleFor(weekStart: java.time.LocalDate): List<DaySchedule> = coroutineScope {
        val pupilId = requirePupilId()
        val cacheKey = "$pupilId-${weekStart.toEpochDay()}"
        val cached = weekScheduleCache[cacheKey]
        if (cached != null && cached.isFresh(CACHE_TTL_MS)) {
            return@coroutineScope cached.value
        }

        val results = (0..6).map { offset ->
            val date = weekStart.plusDays(offset.toLong())
            async {
                date to runCatching { daybook(pupilId, date) }
            }
        }.awaitAll()

        if (results.all { it.second.isFailure }) {
            throw results.first().second.exceptionOrNull() ?: IllegalStateException()
        }

        val schedules = results.map { (date, result) ->
            DaySchedule(
                date = date,
                dayOfWeekName = date.format(WeekdayFormat).replaceFirstChar { it.titlecase(UkLocale) },
                lessons = result.getOrDefault(emptyList()),
            )
        }
        weekScheduleCache[cacheKey] = Cached(schedules, System.currentTimeMillis())
        schedules
    }

    override suspend fun diaries(): DiarySnapshot {
        val pupilId = requirePupilId()
        val cached = progressCache[pupilId]
        if (cached != null && cached.isFresh(CACHE_TTL_MS)) {
            return cached.value
        }
        val snapshot = api.progress(pupilId)
        progressCache[pupilId] = Cached(snapshot, System.currentTimeMillis())
        return snapshot
    }

    /**
     * Денні уроки з мережі. Кожен успішний день осідає в [daybookCache],
     * щоб щоденник міг побудувати «домашнє з попереднього уроку» навіть
     * без інтернету; якщо запит упав — віддаємо останню копію з диска.
     */
    override suspend fun daybook(pupilId: Int, date: java.time.LocalDate): List<Lesson> {
        val cacheKey = "$pupilId-${date.toEpochDay()}"
        val memory = daybookCacheMemory[cacheKey]
        if (memory != null && memory.isFresh(CACHE_TTL_MS)) return memory.value

        // Дедуплікація одночасних запитів за ту саму дату (наприклад, weekSchedule + homeworks).
        val newDeferred = CompletableDeferred<List<Lesson>>()
        val existing = inFlightDaybook.putIfAbsent(cacheKey, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val lessons = api.daybook(pupilId, date)
            daybookCacheMemory[cacheKey] = Cached(lessons, System.currentTimeMillis())
            withContext(Dispatchers.IO) {
                runCatching { daybookCache?.write(pupilId, date, lessons) }
            }
            newDeferred.complete(lessons)
            lessons
        } catch (throwable: Throwable) {
            val fallback = withContext(Dispatchers.IO) { daybookCache?.read(pupilId, date) }
            if (fallback != null) {
                newDeferred.complete(fallback)
                fallback
            } else {
                newDeferred.completeExceptionally(throwable)
                throw throwable
            }
        } finally {
            inFlightDaybook.remove(cacheKey, newDeferred)
        }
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

    /** Архів табелів: один запит на сесію, у пам'яті на 10 хвилин. */
    override suspend fun evaluations(): EvaluationSnapshot {
        val pupilId = requirePupilId()
        val cached = evaluationsCache[pupilId]
        if (cached != null && cached.isFresh(CACHE_TTL_MS)) {
            return cached.value
        }
        val snapshot = api.evaluations(pupilId)
        evaluationsCache[pupilId] = Cached(snapshot, System.currentTimeMillis())
        return snapshot
    }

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
        val persisted = homeworkCompletionStore?.completedIds(pupilId).orEmpty()
        return api.homework(pupilId, monday) { date -> daybook(pupilId, date) }
            .map { item ->
                val done = localCompleted[item.id] ?: (item.id in persisted) || item.isCompleted
                item.copy(isCompleted = done)
            }
            .sortedBy { it.dueDate }
    }

    /**
     * Позначку «виконано» зберігаємо постійно в [HomeworkCompletionStore] (і в пам'яті),
     * щоб відмітки переживали перезапуск застосунку.
     */
    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) {
        localCompleted[id] = completed
        val pupilId = auth.session.value?.selectedPupil?.id ?: return
        homeworkCompletionStore?.setCompleted(pupilId, id, completed)
    }

    private fun requireSession() = auth.session.value
        ?: throw DataException(DataError.Unauthorized)

    private fun requirePupilId(): Int = requireSession().selectedPupil?.id
        ?: throw DataException(DataError.Unknown("Pupil not selected"))
}

private val UkLocale = Locale.forLanguageTag("uk")
private val WeekdayFormat = DateTimeFormatter.ofPattern("EEEE", UkLocale)
