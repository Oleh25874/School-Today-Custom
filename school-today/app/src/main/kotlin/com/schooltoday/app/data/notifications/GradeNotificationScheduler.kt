package com.schooltoday.app.data.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Розклад фонових перевірок оцінок.
 *
 * Мінімальний період WorkManager — 15 хвилин, тому набір інтервалів у UI
 * починається саме з нього. `UPDATE` переписує вже наявну роботу без
 * дублювання, `cancelUniqueWork` прибирає її, коли перемикач вимкнено.
 */
object GradeNotificationScheduler {

    const val PERIODIC_WORK_NAME = "grade_check_periodic"
    private const val ONE_TIME_WORK_NAME = "grade_check_now"

    fun schedule(context: Context, intervalMinutes: Long) {
        val request = PeriodicWorkRequestBuilder<GradeCheckWorker>(
            intervalMinutes.coerceAtLeast(15L),
            TimeUnit.MINUTES,
        )
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    /** Одноразова перевірка «зараз» — не змінює розклад періодичної роботи. */
    fun checkNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<GradeCheckWorker>()
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /** Після перезапуску застосунку відновлює розклад, якщо він був увімкнений. */
    fun syncIfEnabled(context: Context, enabled: Boolean, intervalMinutes: Long) {
        if (enabled) schedule(context, intervalMinutes) else cancel(context)
    }

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
}
