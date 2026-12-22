package com.schooltoday.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.schooltoday.app.data.notifications.GradeNotifications
import com.schooltoday.app.ui.SchoolTodayApp
import com.schooltoday.app.ui.navigation.Routes

class MainActivity : ComponentActivity() {

    /** Маршрут із тапу по сповіщенню; null — звичайний старт. */
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash має бути встановлений до super.onCreate(), інакше система
        // покаже порожнє вікно, поки піднімається Compose.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingRoute = routeFromIntent(intent)
        setContent {
            SchoolTodayApp(
                initialRoute = pendingRoute,
                onInitialRouteConsumed = { pendingRoute = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute = routeFromIntent(intent)
    }

    /** Перетворює extra сповіщення на маршрут; extra знімаємо, щоб не повторити. */
    private fun routeFromIntent(intent: Intent?): String? {
        val destination = intent
            ?.getStringExtra(GradeNotifications.EXTRA_DESTINATION)
            ?: return null
        val subjectId = intent.getIntExtra(GradeNotifications.EXTRA_SUBJECT_ID, 0)
        intent.removeExtra(GradeNotifications.EXTRA_DESTINATION)
        intent.removeExtra(GradeNotifications.EXTRA_SUBJECT_ID)
        return when (destination) {
            GradeNotifications.DESTINATION_SUBJECT_GRADES ->
                if (subjectId > 0) Routes.subjectGrades(subjectId) else Routes.Progress

            GradeNotifications.DESTINATION_DIARY -> Routes.Diary

            GradeNotifications.DESTINATION_HOMEWORK -> Routes.Homework

            GradeNotifications.DESTINATION_PROGRESS -> Routes.Progress

            GradeNotifications.DESTINATION_OUTAGES -> Routes.Outages

            else -> null
        }
    }
}
