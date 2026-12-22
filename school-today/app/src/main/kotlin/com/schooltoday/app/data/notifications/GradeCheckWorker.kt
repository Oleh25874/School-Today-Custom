package com.schooltoday.app.data.notifications

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.schooltoday.app.R
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.data.local.NetworkStatus
import com.schooltoday.app.data.settings.GradeNotificationStore
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.MarkEntry
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Фонова перевірка нових оцінок основного акаунта.
 *
 * Перший запуск лише запамʼятовує наявні оцінки (baseline) і нічого не
 * показує — інакше після ввімкнення прийшла б сотня сповіщень за семестр.
 * Далі кожна нова оцінка дає сповіщення з дельтою середнього бала.
 */
class GradeCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val store = GradeNotificationStore(context)
        if (!store.isEnabled()) return Result.success()

        val force = inputData.getBoolean(KEY_FORCE, false)
        if (!force && wasCheckedRecently(store)) {
            return Result.success()
        }

        val container = (context as? SchoolTodayApplication)?.container ?: return Result.success()
        // Чекаємо завершення стартового відновлення cookie-сесії (інакше при запуску
        // у фоні session.value ще null і перевірка одразу виходила б).
        container.awaitStartup()
        if (container.auth.session.value == null) return Result.success()
        if (!NetworkStatus(context).isOnline()) return retryOrFail()

        val refreshed = runCatching { container.refreshGradesLightweight() }
            .getOrElse { return retryOrFail() }
        if (!refreshed) return retryOrFail()

        val diary = runCatching { container.repository.value.diaries() }
            .getOrElse { return Result.success() }

        val pupilId = container.auth.session.value?.selectedPupilId ?: 0
        val today = LocalDate.now()
        val recentLessons = if (pupilId > 0) {
            listOf(today, today.minusDays(1)).flatMap { date ->
                runCatching { container.repository.value.daybook(pupilId, date) }.getOrDefault(emptyList())
            }
        } else {
            emptyList()
        }
        val remarkReports = runCatching { container.repository.value.reports().reports }
            .getOrDefault(emptyList())
            .filter { it.typeName.contains("зауваж", ignoreCase = true) && it.message.isNotBlank() }

        GradeNotifications.ensureChannel(context)
        processGrades(context, diary, store, pupilId)
        processRemarks(context, diary, recentLessons, remarkReports, store, pupilId)
        store.setLastCheckAtMs(System.currentTimeMillis())
        return Result.success()
    }

    private fun retryOrFail(): Result =
        if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

    override suspend fun getForegroundInfo(): ForegroundInfo {
        GradeNotifications.ensureChannel(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, GradeNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(applicationContext.getString(R.string.grade_notifications_checking_title))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    private fun wasCheckedRecently(store: GradeNotificationStore): Boolean {
        val lastCheckAt = store.lastCheckAtMs()
        if (lastCheckAt <= 0L) return false
        val minGapMs = TimeUnit.MINUTES.toMillis((store.intervalMinutes() / 2L).coerceAtLeast(5L))
        return System.currentTimeMillis() - lastCheckAt < minGapMs
    }

    private fun processGrades(
        context: Context,
        diary: DiarySnapshot,
        store: GradeNotificationStore,
        pupilId: Int,
    ) {
        val known = store.knownGradeIds(pupilId)
        val allKeys = diary.entries.flatMap { entry -> keyedMarks(entry).map { it.second } }.toSet()

        // Baseline: зберігаємо все, що вже є, і жодного сповіщення.
        if (!store.isBaselineInitialized(pupilId)) {
            store.setKnownGradeIds(allKeys, pupilId)
            store.setBaselineInitialized(true, pupilId)
            return
        }

        val events = diary.entries.flatMap { entry ->
            val marks = keyedMarks(entry)
            val newMarks = marks.filter { (_, key) -> key !in known }
            if (newMarks.isEmpty()) return@flatMap emptyList()

            val before = average(marks.filter { (_, key) -> key in known }.map { it.first })
            val after = average(entry.marks)
            // Середній міг бути прихований школою — тоді дельти просто немає.
            val delta = if (before != null && after != null) after - before else null
            newMarks.map { (mark, key) ->
                GradeEvent(
                    key = key,
                    subjectId = entry.id,
                    subject = entry.subject,
                    value = mark.value,
                    detail = mark.type?.takeIf { it.isNotBlank() }
                        ?: mark.topic?.takeIf { it.isNotBlank() },
                    averageAfter = after,
                    delta = delta,
                )
            }
        }

        if (events.isNotEmpty()) {
            if (events.size >= 3) {
                postSummary(context, diary, events, known)
            } else {
                events.forEach { event -> postSingle(context, event) }
            }
        }

        // Набір завжди дорівнює поточному стану: старі семестри не накопичуються.
        store.setKnownGradeIds(allKeys, pupilId)
    }

    private fun postSingle(context: Context, event: GradeEvent) {
        val title = context.getString(R.string.grade_notification_title, event.subject)
        val average = formatAverage(event.averageAfter)
        val delta = formatDelta(event.delta)
        val text = when {
            average == null -> context.getString(
                R.string.grade_notification_text_no_average,
                event.value,
            )

            event.detail != null && delta != null -> context.getString(
                R.string.grade_notification_text,
                event.value,
                event.detail,
                average,
                delta,
            )

            event.detail != null -> context.getString(
                R.string.grade_notification_text_no_delta,
                event.value,
                event.detail,
                average,
            )

            delta != null -> context.getString(
                R.string.grade_notification_text_plain,
                event.value,
                average,
                delta,
            )

            else -> context.getString(
                R.string.grade_notification_text_plain_no_delta,
                event.value,
                average,
            )
        }

        GradeNotifications.postGrade(
            context = context,
            title = title,
            text = text,
            subjectId = event.subjectId,
            notificationId = notificationIdFor(event.key),
        )
    }

    /** Три й більше оцінок поспіль — одна зведена нотифікація замість спаму. */
    private fun postSummary(
        context: Context,
        diary: DiarySnapshot,
        events: List<GradeEvent>,
        known: Set<String>,
    ) {
        val lines = events
            .distinctBy { it.subjectId to it.value }
            .joinToString(" • ") { event ->
                context.getString(
                    R.string.grade_notifications_summary_line,
                    event.subject,
                    event.value,
                )
            }

        val allMarks = diary.entries.flatMap { entry -> keyedMarks(entry) }
        val before = average(allMarks.filter { (_, key) -> key in known }.map { it.first })
        val after = average(allMarks.map { it.first })
        val delta = if (before != null && after != null) after - before else null
        val average = formatAverage(after)
        val deltaLabel = formatDelta(delta)

        val text = when {
            average != null && deltaLabel != null -> context.getString(
                R.string.grade_notifications_summary_text,
                lines,
                average,
                deltaLabel,
            )

            else -> lines
        }

        GradeNotifications.postGrade(
            context = context,
            title = context.getString(R.string.grade_notifications_summary_title, events.size),
            text = text,
            subjectId = 0,
            notificationId = SUMMARY_NOTIFICATION_ID,
        )
    }

    private fun keyedMarks(entry: DisciplineDiary): List<Pair<MarkEntry, String>> {
        val counters = HashMap<String, Int>()
        return entry.marks.map { mark ->
            val base = buildString {
                append(entry.id)
                append('|').append(mark.date?.toString().orEmpty())
                append('|').append(mark.value)
                append('|').append(mark.type.orEmpty())
                append('|').append(mark.topic.orEmpty())
            }
            val count = counters[base] ?: 0
            counters[base] = count + 1
            mark to if (count == 0) base else "$base#$count"
        }
    }

    private fun average(marks: List<MarkEntry>): Double? {
        val values = marks.mapNotNull { it.value.trim().replace(',', '.').toDoubleOrNull() }
        return values.takeIf { it.isNotEmpty() }?.average()
    }

    private fun formatAverage(value: Double?): String? =
        value?.let { String.format(Locale.US, "%.2f", it) }

    private fun formatDelta(delta: Double?): String? = delta?.let {
        val rounded = Math.round(it * 100.0) / 100.0
        val sign = if (rounded >= 0) "+" else ""
        sign + String.format(Locale.US, "%.2f", rounded)
    }

    private fun notificationIdFor(eventKey: String): Int =
        1000 + (eventKey.hashCode() and 0x0FFF)

    private fun processRemarks(
        context: Context,
        diary: DiarySnapshot,
        lessons: List<Lesson>,
        remarkReports: List<com.schooltoday.app.model.SchoolReport>,
        store: GradeNotificationStore,
        pupilId: Int,
    ) {
        val events = buildList {
            // 1. Зауваження з уроків щоденника (GetPupilDaybook)
            lessons.forEach { lesson ->
                val text = lesson.remark?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
                val key = "lesson|${lesson.id}|${lesson.date}|$text"
                add(RemarkEvent(key = key, subject = lesson.subject, text = text))
            }
            // 2. Коментарі/зауваження до оцінок у щоденнику (GetPupilDiary)
            diary.entries.forEach { entry ->
                entry.marks.forEach { mark ->
                    val comment = mark.comment?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
                    val key = "mark|${entry.id}|${mark.date}|${mark.value}|$comment"
                    add(RemarkEvent(key = key, subject = entry.subject, text = comment))
                }
            }
            // 3. Окремі шкільні записи типу «Зауваження» (GetPupilReportList)
            remarkReports.forEach { report ->
                val text = report.message.trim()
                val key = "report|${report.id}|${report.date}|$text"
                val subject = report.additionalData?.takeIf { it.isNotBlank() } ?: report.typeName
                add(RemarkEvent(key = key, subject = subject, text = text))
            }
        }.distinctBy { it.key }

        val known = store.knownRemarkIds(pupilId)
        val allKeys = events.map { it.key }.toSet()

        if (!store.isRemarksBaselineInitialized(pupilId)) {
            store.setKnownRemarkIds(allKeys, pupilId)
            store.setRemarksBaselineInitialized(true, pupilId)
            return
        }

        val newEvents = events.filter { it.key !in known }
        if (newEvents.isNotEmpty()) {
            if (newEvents.size >= 3) {
                val lines = newEvents.joinToString(" • ") { event ->
                    context.getString(
                        R.string.remark_notifications_summary_line,
                        event.subject,
                        event.text,
                    )
                }
                GradeNotifications.postRemark(
                    context = context,
                    title = context.getString(R.string.remark_notifications_summary_title, newEvents.size),
                    text = lines,
                    notificationId = REMARK_SUMMARY_NOTIFICATION_ID,
                )
            } else {
                newEvents.forEachIndexed { idx, event ->
                    GradeNotifications.postRemark(
                        context = context,
                        title = context.getString(R.string.remark_notification_title, event.subject),
                        text = context.getString(R.string.remark_notification_text, event.text),
                        notificationId = REMARK_BASE_NOTIFICATION_ID + (event.key.hashCode() and 0x7fff) + idx,
                    )
                }
            }
        }

        store.setKnownRemarkIds(allKeys, pupilId)
    }

    private data class RemarkEvent(
        val key: String,
        val subject: String,
        val text: String,
    )

    private data class GradeEvent(
        val key: String,
        val subjectId: Int,
        val subject: String,
        val value: String,
        val detail: String?,
        val averageAfter: Double?,
        val delta: Double?,
    )

    companion object {
        const val KEY_FORCE = "force"
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val FOREGROUND_NOTIFICATION_ID = 9802
        private const val SUMMARY_NOTIFICATION_ID = 9800
        const val REMARK_SUMMARY_NOTIFICATION_ID = 9801
        const val REMARK_BASE_NOTIFICATION_ID = 5000
    }
}
