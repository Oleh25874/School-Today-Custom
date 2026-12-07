package com.schooltoday.app.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.schooltoday.app.R
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.data.local.NetworkStatus
import com.schooltoday.app.data.settings.GradeNotificationStore
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.MarkEntry
import java.util.Locale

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

        val container = (context as? SchoolTodayApplication)?.container ?: return Result.success()
        // Сесію не відновлено або її взагалі немає — тихо виходимо.
        if (container.auth.session.value == null) return Result.success()
        if (!NetworkStatus(context).isOnline()) return Result.retry()

        val refreshed = runCatching { container.refreshMainSnapshot() }
            .getOrElse { return Result.retry() }
        if (!refreshed) return Result.retry()

        val diary = runCatching { container.repository.value.diaries() }
            .getOrElse { return Result.success() }

        GradeNotifications.ensureChannel(context)
        processGrades(context, diary, store)
        return Result.success()
    }

    private fun processGrades(
        context: Context,
        diary: DiarySnapshot,
        store: GradeNotificationStore,
    ) {
        val known = store.knownGradeIds()
        val allKeys = diary.entries.flatMap { entry -> keyedMarks(entry).map { it.second } }.toSet()

        // Baseline: зберігаємо все, що вже є, і жодного сповіщення.
        if (!store.isBaselineInitialized()) {
            store.setKnownGradeIds(allKeys)
            store.setBaselineInitialized(true)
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
            newMarks.map { (mark, _) ->
                GradeEvent(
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
        store.setKnownGradeIds(allKeys)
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
            notificationId = notificationIdFor(event.subjectId),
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

    private fun notificationIdFor(subjectId: Int): Int = 1000 + (subjectId % 1000)

    private data class GradeEvent(
        val subjectId: Int,
        val subject: String,
        val value: String,
        val detail: String?,
        val averageAfter: Double?,
        val delta: Double?,
    )

    private companion object {
        const val SUMMARY_NOTIFICATION_ID = 9800
    }
}
