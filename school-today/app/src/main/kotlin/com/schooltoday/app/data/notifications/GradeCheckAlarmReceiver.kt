package com.schooltoday.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.schooltoday.app.data.settings.GradeNotificationStore

/**
 * Пробуджує перевірку оцінок за розкладом [AlarmManager] (навіть у Doze mode)
 * і відновлює розклад після перезавантаження або оновлення застосунку.
 */
class GradeCheckAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        val store = GradeNotificationStore(context)
        if (!store.isEnabled()) {
            GradeNotificationScheduler.cancel(context)
            return
        }

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                GradeNotificationScheduler.rescheduleAfterBoot(
                    context = context,
                    intervalMinutes = store.intervalMinutes(),
                )
            }

            ACTION_CHECK_GRADES -> {
                GradeNotificationScheduler.onAlarmFired(
                    context = context,
                    intervalMinutes = store.intervalMinutes(),
                )
            }
        }
    }

    companion object {
        const val ACTION_CHECK_GRADES = "com.schooltoday.app.action.CHECK_GRADES"
    }
}
