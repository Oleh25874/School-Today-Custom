package com.schooltoday.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.schooltoday.app.MainActivity
import com.schooltoday.app.R
import com.schooltoday.app.data.auth.SessionStore
import com.schooltoday.app.data.local.DaybookCache
import com.schooltoday.app.data.notifications.GradeNotifications
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Віджет робочого столу «Уроки сьогодні»: миттєво читає локальний кеш
 * [DaybookCache] без мережевих блокувань і відкриває Щоденник по тапу.
 */
class TodayScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        private val UkLocale = Locale.forLanguageTag("uk")
        private val DateFormat = DateTimeFormatter.ofPattern("EE, d MMM", UkLocale)

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, TodayScheduleWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_today_schedule)
            val today = LocalDate.now()
            views.setTextViewText(R.id.widget_date, today.format(DateFormat))

            val session = SessionStore(context).load()
            val pupilId = session?.selectedPupilId

            if (pupilId == null) {
                views.setTextViewText(R.id.widget_body, context.getString(R.string.widget_sign_in_prompt))
                views.setTextViewText(R.id.widget_footer, context.getString(R.string.app_name))
            } else {
                val cache = DaybookCache(context)
                val todayLessons = cache.read(pupilId, today)
                    .orEmpty()
                    .filterNot { it.isCancelled }
                val tomorrowLessons = cache.read(pupilId, today.plusDays(1))
                    .orEmpty()
                    .filterNot { it.isCancelled }

                if (todayLessons.isNotEmpty()) {
                    val lines = todayLessons.take(4).joinToString("\n") { lesson ->
                        val time = lesson.timeStart.take(5)
                        val room = lesson.room.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        "$time  ${lesson.subject}$room"
                    }
                    views.setTextViewText(R.id.widget_body, lines)
                    val remaining = (todayLessons.size - 4).coerceAtLeast(0)
                    val footer = if (remaining > 0) {
                        context.getString(R.string.widget_more_lessons, remaining)
                    } else {
                        context.getString(R.string.widget_open_diary)
                    }
                    views.setTextViewText(R.id.widget_footer, footer)
                } else if (tomorrowLessons.isNotEmpty()) {
                    val lines = tomorrowLessons.take(3).joinToString("\n") { lesson ->
                        "${lesson.timeStart.take(5)}  ${lesson.subject}"
                    }
                    views.setTextViewText(
                        R.id.widget_title,
                        context.getString(R.string.widget_tomorrow_title),
                    )
                    views.setTextViewText(R.id.widget_body, lines)
                    views.setTextViewText(R.id.widget_footer, context.getString(R.string.widget_open_diary))
                } else {
                    views.setTextViewText(R.id.widget_body, context.getString(R.string.widget_today_empty))
                    views.setTextViewText(R.id.widget_footer, context.getString(R.string.widget_open_diary))
                }
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(GradeNotifications.EXTRA_DESTINATION, GradeNotifications.DESTINATION_DIARY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
