package com.schooltoday.app.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Гібридний планувальник фонових перевірок оцінок.
 *
 * Чому не лише `PeriodicWorkRequest`:
 * Android Doze mode та App Standby можуть відкладати періодичні задачі
 * WorkManager на багато годин, через що всі сповіщення приходять пачкою
 * лише після відкриття застосунку. Тому основний тригер — неточний wake-up
 * будильник `AlarmManager.setAndAllowWhileIdle` (не потребує спеціальних
 * дозволів і пробуджує пристрій у Doze), який запускає expedited-роботу
 * WorkManager і одразу планує наступний будильник. `PeriodicWorkRequest`
 * лишається як резервна страховка з політикою `KEEP` при старті застосунку,
 * щоб відкриття програми не скидало поточний таймер.
 */
object GradeNotificationScheduler {

    const val PERIODIC_WORK_NAME = "grade_check_periodic"
    private const val ONE_TIME_WORK_NAME = "grade_check_now"
    private const val ALARM_REQUEST_CODE = 4201

    /** Повне перепланування (при ввімкненні або зміні інтервалу в UI). */
    fun schedule(context: Context, intervalMinutes: Long) {
        val minutes = intervalMinutes.coerceAtLeast(15L)
        enqueuePeriodicWork(context, minutes, ExistingPeriodicWorkPolicy.UPDATE)
        scheduleNextAlarm(context, minutes)
        HomeworkReminderWorker.schedule(context)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
        cancelAlarm(context)
        HomeworkReminderWorker.cancel(context)
    }

    /** Одноразова перевірка «зараз» — не змінює розклад періодичної роботи. */
    fun checkNow(context: Context) {
        enqueueOneTimeCheck(context, force = true)
    }

    /**
     * Викликається з `Application.onCreate()`: відновлює розклад без скидання
     * активного таймера, якщо будильник та періодична робота вже існують.
     */
    fun syncIfEnabled(context: Context, enabled: Boolean, intervalMinutes: Long) {
        if (!enabled) {
            cancel(context)
            return
        }
        val minutes = intervalMinutes.coerceAtLeast(15L)
        enqueuePeriodicWork(context, minutes, ExistingPeriodicWorkPolicy.KEEP)
        if (!isAlarmScheduled(context)) {
            scheduleNextAlarm(context, minutes)
        }
        HomeworkReminderWorker.schedule(context)
    }

    /** Викликається після перезавантаження пристрою або оновлення APK. */
    fun rescheduleAfterBoot(context: Context, intervalMinutes: Long) {
        val minutes = intervalMinutes.coerceAtLeast(15L)
        enqueuePeriodicWork(context, minutes, ExistingPeriodicWorkPolicy.KEEP)
        scheduleNextAlarm(context, minutes)
        HomeworkReminderWorker.schedule(context)
    }

    /** Викликається, коли спрацював [GradeCheckAlarmReceiver]. */
    fun onAlarmFired(context: Context, intervalMinutes: Long) {
        val minutes = intervalMinutes.coerceAtLeast(15L)
        scheduleNextAlarm(context, minutes)
        enqueueOneTimeCheck(context, force = false)
    }

    private fun enqueuePeriodicWork(
        context: Context,
        intervalMinutes: Long,
        policy: ExistingPeriodicWorkPolicy,
    ) {
        val request = PeriodicWorkRequestBuilder<GradeCheckWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
        )
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            policy,
            request,
        )
    }

    private fun enqueueOneTimeCheck(context: Context, force: Boolean) {
        val input = Data.Builder()
            .putBoolean(GradeCheckWorker.KEY_FORCE, force)
            .build()

        val request = OneTimeWorkRequestBuilder<GradeCheckWorker>()
            .setInputData(input)
            .setConstraints(networkConstraints())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun scheduleNextAlarm(context: Context, intervalMinutes: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = SystemClock.elapsedRealtime() + TimeUnit.MINUTES.toMillis(intervalMinutes)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            triggerAt,
            alarmPendingIntent(context, PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }

    private fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val existing = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            alarmIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun isAlarmScheduled(context: Context): Boolean =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            alarmIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) != null

    private fun alarmPendingIntent(context: Context, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            alarmIntent(context),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmIntent(context: Context): Intent =
        Intent(context, GradeCheckAlarmReceiver::class.java).apply {
            action = GradeCheckAlarmReceiver.ACTION_CHECK_GRADES
        }

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
}
