package com.schooltoday.app.data.repository

import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.local.NetworkStatus
import com.schooltoday.app.data.local.SchoolSnapshot
import com.schooltoday.app.data.local.SnapshotStatus
import com.schooltoday.app.data.local.SnapshotStore
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Єдина точка читання даних для екранів: один повний знімок сесії,
 * який оновлюється на старті застосунку.
 *
 * Логіка:
 * 1. На старті (або після входу) [sync] паралельно завантажує всі секції.
 * 2. Якщо все вдалося — знімок атомарно перезаписує попередній файл.
 * 3. Якщо мережа зникла/запит упав — файл не чіпаємо, а екрани читають
 *    останній валідний знімок.
 *
 * Один екземпляр обслуговує одну сесію; ключ сесії передається лямбдою,
 * тому основний акаунт і «Розклад Насті» фізично не перетинаються.
 */
class SnapshotSchoolRepository(
    private val remote: SchoolRepository,
    private val store: SnapshotStore,
    private val network: NetworkStatus,
    private val scope: Scope,
    private val sessionKey: () -> String?,
    private val startupGate: suspend () -> Unit = {},
) : SchoolRepository {

    enum class Scope { Main, Nastya }

    private val syncMutex = Mutex()

    /** Сесії, для яких синхронізація вже була спробана в цьому процесі. */
    private val attempted = mutableSetOf<String>()

    @Volatile
    private var snapshot: SchoolSnapshot? = null

    @Volatile
    private var loadedKey: String? = null

    @Volatile
    private var savedAt: Long? = null

    private val _status = MutableStateFlow(SnapshotStatus())
    val status: StateFlow<SnapshotStatus> = _status.asStateFlow()

    /**
     * Завантажує свіжий знімок. Повертає true, якщо новий знімок збережено.
     * Повторні виклики в межах одного процесу нічого не роблять, доки
     * не зміниться ключ сесії або не викличуть [reset].
     */
    suspend fun sync(force: Boolean = false): Boolean {
        val key = sessionKey() ?: return false
        ensureLoaded(key)

        // Без мережі не витрачаємо час на таймаути й не фіксуємо спробу:
        // щойно інтернет з'явиться, наступний виклик одразу оновить знімок.
        if (!force && !network.isOnline()) {
            publishOffline()
            return false
        }

        return syncMutex.withLock {
            if (!force && attempted.contains(key)) {
                return@withLock snapshot != null
            }
            attempted.add(key)
            val success = fetchAndStore(key)
            if (!success) publishOffline()
            success
        }
    }

    /** Скидає пам'ять після виходу з акаунта (файл видаляє [SnapshotStore]). */
    fun reset() {
        snapshot = null
        loadedKey = null
        savedAt = null
        attempted.clear()
        _status.value = SnapshotStatus()
    }

    @Synchronized
    private fun ensureLoaded(key: String) {
        if (loadedKey == key) return
        val stored = store.read(key)
        snapshot = stored?.snapshot
        savedAt = stored?.savedAt
        loadedKey = key
        _status.value = SnapshotStatus(
            isOffline = false,
            hasData = stored != null,
            savedAt = stored?.savedAt,
        )
    }

    private suspend fun fetchAndStore(key: String): Boolean {
        if (!network.isOnline()) return false

        (remote as? RefreshableRepository)?.clearMemoryCache()
        val fresh = runCatching { fetchSnapshot() }.getOrNull() ?: return false
        val stored = runCatching { store.write(key, fresh) }.getOrNull() ?: return false

        snapshot = fresh
        loadedKey = key
        savedAt = stored.savedAt
        _status.value = SnapshotStatus(isOffline = false, hasData = true, savedAt = stored.savedAt)
        return true
    }

    private fun publishOffline() {
        val data = snapshot
        _status.value = SnapshotStatus(
            isOffline = data != null,
            hasData = data != null,
            savedAt = savedAt,
        )
    }

    private suspend fun fetchSnapshot(): SchoolSnapshot = coroutineScope {
        val weekStart = LocalDate.now()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        // Для Насті існує лише розклад — решта методів у її репозиторії не підтримується.
        if (scope == Scope.Nastya) {
            val schedule = remote.weekScheduleFor(weekStart)
            return@coroutineScope SchoolSnapshot(weekStart = weekStart, schedule = schedule)
        }

        val profile = async { remote.profile() }
        val schedule = async { remote.weekScheduleFor(weekStart) }
        val diary = async { remote.diaries() }
        val homeworks = async { remote.homeworks() }
        val reports = async { remote.reports() }
        // Табелі не критичні для знімка: помилка ендпоінта не ламає інші секції.
        val evaluations = async { runCatching { remote.evaluations() }.getOrNull() }
        val attendance = async { remote.attendance() }
        val rewards = async { remote.rewards() }
        val calendarEvents = async { remote.calendarEvents() }
        val news = async { remote.news(3) }
        val schoolClass = async { remote.schoolClass() }
        val classMessages = async { remote.classMessages() }
        val chatList = async { remote.chatList() }
        val connectUsers = async { remote.connectUsers() }
        val parentNotifications = async { remote.parentNotifications() }

        SchoolSnapshot(
            weekStart = weekStart,
            profile = profile.await(),
            schedule = schedule.await(),
            diary = diary.await(),
            homeworks = homeworks.await(),
            reports = reports.await(),
            evaluations = evaluations.await(),
            attendance = attendance.await(),
            rewards = rewards.await(),
            calendarEvents = calendarEvents.await(),
            news = news.await(),
            schoolClassLoaded = true,
            schoolClass = schoolClass.await(),
            classMessages = classMessages.await(),
            chatList = chatList.await(),
            connectUsers = connectUsers.await(),
            parentNotifications = parentNotifications.await(),
        )
    }

    /** Чекає завершення стартової синхронізації й повертає актуальний знімок. */
    private suspend fun currentSnapshot(): SchoolSnapshot? {
        startupGate()
        val key = sessionKey() ?: throw DataException(DataError.Unauthorized)
        ensureLoaded(key)
        sync()
        return if (loadedKey == key) snapshot else null
    }

    // ===== Профіль =====

    override suspend fun profile(): UserProfile {
        val data = currentSnapshot()
        if (data?.profile != null) return data.profile
        return remote.profile()
    }

    // ===== Розклад =====

    override suspend fun weekSchedule(): List<DaySchedule> = weekScheduleFor(currentMonday())

    override suspend fun weekScheduleFor(weekStart: LocalDate): List<DaySchedule> {
        val data = currentSnapshot()
        if (data?.weekStart == weekStart && data.schedule != null) return data.schedule
        return remote.weekScheduleFor(weekStart)
    }

    override suspend fun daybook(pupilId: Int, date: LocalDate): List<Lesson> {
        val data = currentSnapshot()
        val cachedDay = data?.schedule?.firstOrNull { it.date == date }
        if (cachedDay != null) return cachedDay.lessons
        return remote.daybook(pupilId, date)
    }

    override suspend fun calendarEvents(): List<CalendarEvent> {
        val data = currentSnapshot()
        if (data?.calendarEvents != null) return data.calendarEvents
        return remote.calendarEvents()
    }

    // ===== Оцінки / щоденник =====

    override suspend fun diaries(): DiarySnapshot {
        val data = currentSnapshot()
        if (data?.diary != null) return data.diary
        return remote.diaries()
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        val data = currentSnapshot()
        if (data?.homeworks != null) return data.homeworks
        return remote.homeworks()
    }

    override suspend fun reports(): ReportsSnapshot {
        val data = currentSnapshot()
        if (data?.reports != null) return data.reports
        return remote.reports()
    }

    /** Архів табелів — зі знімка, щоб відкривався й без інтернету. */
    override suspend fun evaluations(): EvaluationSnapshot {
        val data = currentSnapshot()
        if (data?.evaluations != null) return data.evaluations
        return remote.evaluations()
    }

    override suspend fun attendance(): AttendanceSnapshot {
        val data = currentSnapshot()
        if (data?.attendance != null) return data.attendance
        return remote.attendance()
    }

    override suspend fun rewards(): RewardsSnapshot {
        val data = currentSnapshot()
        if (data?.rewards != null) return data.rewards
        return remote.rewards()
    }

    // ===== Новини / клас / чат / діти =====

    override suspend fun news(limit: Int): List<NewsItem> {
        val data = currentSnapshot()
        if (data?.news != null) return data.news.take(limit)
        return remote.news(limit)
    }

    override suspend fun schoolClass(): SchoolClass? {
        val data = currentSnapshot()
        if (data?.schoolClassLoaded == true) return data.schoolClass
        return remote.schoolClass()
    }

    override suspend fun classMessages(): List<ClassMessage> {
        val data = currentSnapshot()
        if (data?.classMessages != null) return data.classMessages
        return remote.classMessages()
    }

    override suspend fun chatList(): List<ChatSummary> {
        val data = currentSnapshot()
        if (data?.chatList != null) return data.chatList
        return remote.chatList()
    }

    override suspend fun connectUsers(): List<RemotePupil> {
        val data = currentSnapshot()
        if (data?.connectUsers != null) return data.connectUsers
        return remote.connectUsers()
    }

    override suspend fun parentNotifications(): List<String> {
        val data = currentSnapshot()
        if (data?.parentNotifications != null) return data.parentNotifications
        return remote.parentNotifications()
    }

    // ===== Дії (не кешуються, завжди йдуть у мережу) =====

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> =
        remote.chatMessages(chatId)

    override suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int?): Int =
        remote.sendChatMessage(chatId, text, replyToId)

    override suspend fun updateUser(email: String?, password: String?): Boolean =
        remote.updateUser(email, password)

    override suspend fun connectUser(code: String): Boolean = remote.connectUser(code)

    override suspend fun setHomeworkCompleted(id: String, completed: Boolean) =
        remote.setHomeworkCompleted(id, completed)
}

private fun currentMonday(): LocalDate =
    LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
