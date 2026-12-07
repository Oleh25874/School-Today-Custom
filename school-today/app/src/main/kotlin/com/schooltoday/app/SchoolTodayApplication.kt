package com.schooltoday.app

import android.app.Application
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.notifications.GradeNotificationScheduler
import com.schooltoday.app.data.settings.GradeNotificationStore

class SchoolTodayApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Фонову перевірку відновлюємо, якщо користувач її вмикав (після
        // оновлення застосунку WorkManager міг втратити реєстрацію).
        val notifications = GradeNotificationStore(this)
        GradeNotificationScheduler.syncIfEnabled(
            context = this,
            enabled = notifications.isEnabled(),
            intervalMinutes = notifications.intervalMinutes(),
        )
    }
}
