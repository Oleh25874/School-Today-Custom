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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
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
            val success = fetchAndStore(key)
            if (success) {
                attempted.add(key)
            } else {
                publishOffline()
            }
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
        val timeoutMs = if (snapshot != null) 12_000L else 20_000L
        val fresh = withTimeoutOrNull(timeoutMs) {
            runCatching { fetchSnapshot() }.getOrNull()
        } ?: return false
        if (!hasAnyData(fresh)) return false

        val merged = mergeSnapshots(existing = snapshot, fresh = fresh)
        val stored = runCatching { store.write(key, merged) }.getOrNull() ?: return false
        merged.weekStart?.let { ws ->
            merged.schedule?.let { store.writeWeek(key, ws, it) }
        }

        snapshot = merged
        loadedKey = key
        savedAt = stored.savedAt
        _status.value = SnapshotStatus(isOffline = false, hasData = true, savedAt = stored.savedAt)
        return true
    }

    private fun publishOffline() {
        val data = snapshot
        _status.value = SnapshotStatus(
            isOffline = !network.isOnline() && data != null,
            hasData = data != null,
            savedAt = savedAt,
        )
    }

    private fun hasAnyData(s: SchoolSnapshot): Boolean =
        s.profile != null ||
            s.schedule != null ||
            s.diary != null ||
            s.homeworks != null ||
            s.reports != null ||
            s.evaluations != null ||
            s.attendance != null ||
            s.rewards != null ||
            s.calendarEvents != null ||
            s.news != null ||
            s.schoolClassLoaded ||
            s.classMessages != null ||
            s.chatList != null ||
            s.connectUsers != null ||
            s.parentNotifications != null

    private fun mergeSnapshots(existing: SchoolSnapshot?, fresh: SchoolSnapshot): SchoolSnapshot {
        if (existing == null) return fresh
        val preservedSchedule = if (fresh.schedule != null) {
            fresh.schedule
        } else if (existing.weekStart == fresh.weekStart) {
            existing.schedule
        } else {
            null
        }
        return SchoolSnapshot(
            weekStart = fresh.weekStart,
            profile = fresh.profile ?: existing.profile,
            schedule = preservedSchedule,
            diary = fresh.diary ?: existing.diary,
            homeworks = fresh.homeworks ?: existing.homeworks,
            reports = fresh.reports ?: existing.reports,
            evaluations = fresh.evaluations ?: existing.evaluations,
            attendance = fresh.attendance ?: existing.attendance,
            rewards = fresh.rewards ?: existing.rewards,
            calendarEvents = fresh.calendarEvents ?: existing.calendarEvents,
            news = fresh.news ?: existing.news,
            schoolClassLoaded = fresh.schoolClassLoaded || existing.schoolClassLoaded,
            schoolClass = if (fresh.schoolClassLoaded) fresh.schoolClass else existing.schoolClass,
            classMessages = fresh.classMessages ?: existing.classMessages,
            chatList = fresh.chatList ?: existing.chatList,
            connectUsers = fresh.connectUsers ?: existing.connectUsers,
            parentNotifications = fresh.parentNotifications ?: existing.parentNotifications,
        )
    }

    private suspend fun <T> safeFetch(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }

    private suspend fun fetchSnapshot(): SchoolSnapshot = coroutineScope {
        val weekStart = LocalDate.now()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        // Для Насті існує лише розклад — решта методів у її репозиторії не підтримується.
        if (scope == Scope.Nastya) {
            val schedule = safeFetch { remote.weekScheduleFor(weekStart) }
            return@coroutineScope SchoolSnapshot(weekStart = weekStart, schedule = schedule)
        }

        val profile = async { safeFetch { remote.profile() } }
        val schedule = async { safeFetch { remote.weekScheduleFor(weekStart) } }
        val diary = async { safeFetch { remote.diaries() } }
        val homeworks = async { safeFetch { remote.homeworks() } }
        val reports = async { safeFetch { remote.reports() } }
        val evaluations = async { safeFetch { remote.evaluations() } }
        val attendance = async { safeFetch { remote.attendance() } }
        val rewards = async { safeFetch { remote.rewards() } }
        val calendarEvents = async { safeFetch { remote.calendarEvents() } }
        val news = async { safeFetch { remote.news(20) } }
        val schoolClassDeferred = async {
            try {
                true to remote.schoolClass()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false to null
            }
        }
        val classMessages = async { safeFetch { remote.classMessages() } }
        val chatList = async { safeFetch { remote.chatList() } }
        val connectUsers = async { safeFetch { remote.connectUsers() } }
        val parentNotifications = async { safeFetch { remote.parentNotifications() } }

        val (classLoaded, schoolClassValue) = schoolClassDeferred.await()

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
            schoolClassLoaded = classLoaded,
            schoolClass = schoolClassValue,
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
        // Якщо знімок уже є на диску, а синхронізація вже триває — не блокуємо інші екрани.
        if (snapshot != null && syncMutex.isLocked) {
            return snapshot
        }
        sync()
        return if (loadedKey == key) snapshot else null
    }

    @Synchronized
    private fun updateSnapshotSection(transform: (SchoolSnapshot) -> SchoolSnapshot) {
        val key = sessionKey() ?: return
        ensureLoaded(key)
        val base = snapshot ?: SchoolSnapshot(weekStart = currentMonday())
        val updated = transform(base)
        val stored = runCatching { store.write(key, updated) }.getOrNull()
        snapshot = updated
        loadedKey = key
        if (stored != null) {
            savedAt = stored.savedAt
            _status.value = SnapshotStatus(isOffline = !network.isOnline(), hasData = true, savedAt = stored.savedAt)
        }
    }

    private suspend inline fun <T> fetchAndCache(
        crossinline merge: (SchoolSnapshot, T) -> SchoolSnapshot,
        crossinline remoteFetch: suspend () -> T,
    ): T {
        if (!network.isOnline()) {
            publishOffline()
            throw DataException(DataError.Network)
        }
        val result = remoteFetch()
        updateSnapshotSection { base -> merge(base, result) }
        return result
    }

    // ===== Профіль =====

    override suspend fun profile(): UserProfile {
        val data = currentSnapshot()
        if (data?.profile != null) return data.profile
        return fetchAndCache({ s, v -> s.copy(profile = v) }) { remote.profile() }
    }

    // ===== Розклад =====

    override suspend fun weekSchedule(): List<DaySchedule> = weekScheduleFor(currentMonday())

    override suspend fun weekScheduleFor(weekStart: LocalDate): List<DaySchedule> {
        val data = currentSnapshot()
        if (data?.weekStart == weekStart && data.schedule != null) return data.schedule

        val key = sessionKey()
        if (!network.isOnline() && key != null) {
            store.readWeek(key, weekStart)?.let { return it }
        }

        return try {
            val days = remote.weekScheduleFor(weekStart)
            if (key != null) {
                store.writeWeek(key, weekStart, days)
                if (weekStart == currentMonday()) {
                    updateSnapshotSection { it.copy(weekStart = weekStart, schedule = days) }
                }
            }
            days
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val fallback = key?.let { store.readWeek(it, weekStart) }
                ?: if (data?.weekStart == weekStart) data.schedule else null
            fallback ?: throw e
        }
    }

    override suspend fun daybook(pupilId: Int, date: LocalDate): List<Lesson> {
        val data = currentSnapshot()
        val cachedDay = data?.schedule?.firstOrNull { it.date == date }
        if (cachedDay != null) return cachedDay.lessons

        val key = sessionKey()
        if (key != null) {
            val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            store.readWeek(key, weekStart)?.firstOrNull { it.date == date }?.let { day ->
                return day.lessons
            }
        }
        if (!network.isOnline()) {
            publishOffline()
        }
        return remote.daybook(pupilId, date)
    }

    override suspend fun calendarEvents(): List<CalendarEvent> {
        val data = currentSnapshot()
        if (data?.calendarEvents != null) return data.calendarEvents
        return fetchAndCache({ s, v -> s.copy(calendarEvents = v) }) { remote.calendarEvents() }
    }

    // ===== Оцінки / щоденник =====

    override suspend fun diaries(): DiarySnapshot {
        val data = currentSnapshot()
        if (data?.diary != null) return data.diary
        return fetchAndCache({ s, v -> s.copy(diary = v) }) { remote.diaries() }
    }

    override suspend fun homeworks(): List<HomeworkItem> {
        val data = currentSnapshot()
        if (data?.homeworks != null) return data.homeworks
        return fetchAndCache({ s, v -> s.copy(homeworks = v) }) { remote.homeworks() }
    }

    override suspend fun reports(): ReportsSnapshot {
        val data = currentSnapshot()
        if (data?.reports != null) return data.reports
        return fetchAndCache({ s, v -> s.copy(reports = v) }) { remote.reports() }
    }

    /** Архів табелів — зі знімка, щоб відкривався й без інтернету. */
    override suspend fun evaluations(): EvaluationSnapshot {
        val data = currentSnapshot()
        if (data?.evaluations != null) return data.evaluations
        return fetchAndCache({ s, v -> s.copy(evaluations = v) }) { remote.evaluations() }
    }

    override suspend fun attendance(): AttendanceSnapshot {
        val data = currentSnapshot()
        if (data?.attendance != null) return data.attendance
        return fetchAndCache({ s, v -> s.copy(attendance = v) }) { remote.attendance() }
    }

    override suspend fun rewards(): RewardsSnapshot {
        val data = currentSnapshot()
        if (data?.rewards != null) return data.rewards
        return fetchAndCache({ s, v -> s.copy(rewards = v) }) { remote.rewards() }
    }

    // ===== Новини / клас / чат / діти =====

    override suspend fun news(limit: Int): List<NewsItem> {
        val data = currentSnapshot()
        if (data?.news != null) return data.news.take(limit)
        return fetchAndCache({ s, v -> s.copy(news = v) }) { remote.news(limit) }.take(limit)
    }

    override suspend fun schoolClass(): SchoolClass? {
        val data = currentSnapshot()
        if (data?.schoolClassLoaded == true) return data.schoolClass
        return fetchAndCache({ s, v -> s.copy(schoolClassLoaded = true, schoolClass = v) }) {
            remote.schoolClass()
        }
    }

    override suspend fun classMessages(): List<ClassMessage> {
        val data = currentSnapshot()
        if (data?.classMessages != null) return data.classMessages
        return fetchAndCache({ s, v -> s.copy(classMessages = v) }) { remote.classMessages() }
    }

    override suspend fun chatList(): List<ChatSummary> {
        val data = currentSnapshot()
        if (data?.chatList != null) return data.chatList
        return fetchAndCache({ s, v -> s.copy(chatList = v) }) { remote.chatList() }
    }

    override suspend fun connectUsers(): List<RemotePupil> {
        val data = currentSnapshot()
        if (data?.connectUsers != null) return data.connectUsers
        return fetchAndCache({ s, v -> s.copy(connectUsers = v) }) { remote.connectUsers() }
    }

    override suspend fun parentNotifications(): List<String> {
        val data = currentSnapshot()
        if (data?.parentNotifications != null) return data.parentNotifications
        return fetchAndCache({ s, v -> s.copy(parentNotifications = v) }) {
            remote.parentNotifications()
        }
    }

    // ===== Повідомлення чатів (кешуються локально) =====

    override suspend fun chatMessages(chatId: Int): List<ChatMessage> {
        val key = sessionKey()
        if (!network.isOnline() && key != null) {
            store.readChatMessages(key, chatId)?.let {
                publishOffline()
                return it
            }
            publishOffline()
            throw DataException(DataError.Network)
        }
        return try {
            val fresh = remote.chatMessages(chatId)
            if (key != null) {
                store.writeChatMessages(key, chatId, fresh)
            }
            fresh
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val fallback = key?.let { store.readChatMessages(it, chatId) }
            if (fallback != null) {
                publishOffline()
                fallback
            } else {
                throw e
            }
        }
    }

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
