package com.schooltoday.app.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.schooltoday.app.R
import com.schooltoday.app.SchoolTodayApplication
import com.schooltoday.app.data.settings.GradeNotificationStore
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Вечірнє нагадування (19:00) про невиконані домашні завдання на завтра.
 * Тап по сповіщенню відкриває екран «Домашні завдання».
 */
class HomeworkReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val store = GradeNotificationStore(context)
        if (!store.isEnabled()) return Result.success()

        val container = (context as? SchoolTodayApplication)?.container ?: return Result.success()
        container.awaitStartup()
        if (container.auth.session.value == null) return Result.success()

        val tomorrow = LocalDate.now().plusDays(1)
        val pendingTomorrow = runCatching { container.repository.value.homeworks() }
            .getOrDefault(emptyList())
            .filter { !it.isCompleted && it.dueDate == tomorrow }

        if (pendingTomorrow.isEmpty()) return Result.success()

        val preview = pendingTomorrow.take(3).joinToString(", ") { it.subject }
        GradeNotifications.postHomeworkReminder(
            context = context,
            title = context.getString(R.string.homework_reminder_title, pendingTomorrow.size),
            text = preview,
            notificationId = REMINDER_NOTIFICATION_ID,
        )
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "evening_homework_reminder"
        private const val REMINDER_NOTIFICATION_ID = 9850
        private val TARGET_TIME = LocalTime.of(19, 0)

        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            var nextRun = now.with(TARGET_TIME)
            if (!nextRun.isAfter(now)) {
                nextRun = nextRun.plusDays(1)
            }
            val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1L)

            val request = PeriodicWorkRequestBuilder<HomeworkReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
