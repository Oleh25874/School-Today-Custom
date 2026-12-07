package com.schooltoday.app.data.local

import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.UserProfile
import java.time.LocalDate

/**
 * Один повний знімок даних сесії. Усі поля, крім `weekStart`, є nullable,
 * щоб той самий формат обслуговував і основний акаунт, і ізольований
 * акаунт Насті (там зберігається лише розклад).
 *
 * На диску завжди живе рівно один такий знімок на сесію — новий повністю
 * перезаписує попередній (див. [SnapshotStore]).
 */
data class SchoolSnapshot(
    val weekStart: LocalDate? = null,
    val profile: UserProfile? = null,
    val schedule: List<DaySchedule>? = null,
    val diary: DiarySnapshot? = null,
    val homeworks: List<HomeworkItem>? = null,
    val reports: ReportsSnapshot? = null,
    val evaluations: EvaluationSnapshot? = null,
    val attendance: AttendanceSnapshot? = null,
    val rewards: RewardsSnapshot? = null,
    val calendarEvents: List<CalendarEvent>? = null,
    val news: List<NewsItem>? = null,
    /** true, якщо секцію класу взагалі вдалося завантажити (навіть якщо клас null). */
    val schoolClassLoaded: Boolean = false,
    val schoolClass: SchoolClass? = null,
    val classMessages: List<ClassMessage>? = null,
    val chatList: List<ChatSummary>? = null,
    val connectUsers: List<RemotePupil>? = null,
    val parentNotifications: List<String>? = null,
)

/** Знімок разом із часом останнього успішного оновлення. */
data class StoredSnapshot(
    val snapshot: SchoolSnapshot,
    val savedAt: Long,
)

/**
 * Поточний стан джерела даних для UI.
 * [isOffline] = true лише тоді, коли показуємо кеш через відсутність мережі.
 */
data class SnapshotStatus(
    val isOffline: Boolean = false,
    val hasData: Boolean = false,
    val savedAt: Long? = null,
)
