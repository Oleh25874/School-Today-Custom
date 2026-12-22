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
import com.schooltoday.app.model.Lesson
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Компактний горизонтальний віджет 2×1 «Наступний урок».
 * Показує поточний або найближчий урок у один горизонтальний рядок.
 */
class CompactNextLessonWidgetProvider : AppWidgetProvider() {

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
        private val TimeFmt = DateTimeFormatter.ofPattern("H:mm")

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CompactNextLessonWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun parseTime(raw: String): LocalTime? = runCatching {
            LocalTime.parse(raw.trim().substringBefore(' ').take(5), TimeFmt)
        }.getOrNull()

        private fun pickRelevantLesson(lessons: List<Lesson>, now: LocalTime): Pair<Lesson, Boolean>? {
            val timed = lessons.filterNot { it.isCancelled }.mapNotNull { lesson ->
                val start = parseTime(lesson.timeStart) ?: return@mapNotNull null
                val end = parseTime(lesson.timeEnd) ?: start.plusMinutes(45)
                Triple(lesson, start, end)
            }.sortedBy { it.second }

            timed.firstOrNull { (_, start, end) -> !now.isBefore(start) && now.isBefore(end) }
                ?.let { return it.first to true }

            timed.firstOrNull { (_, start, _) -> now.isBefore(start) }
                ?.let { return it.first to false }

            return null
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_compact_schedule)
            val session = SessionStore(context).load()
            val pupilId = session?.selectedPupilId

            if (pupilId == null) {
                views.setTextViewText(R.id.compact_widget_time, "—")
                views.setTextViewText(R.id.compact_widget_subject, context.getString(R.string.app_name))
                views.setTextViewText(R.id.compact_widget_meta, context.getString(R.string.widget_sign_in_prompt))
            } else {
                val cache = DaybookCache(context)
                val today = LocalDate.now()
                val now = LocalTime.now()
                val todayLessons = cache.read(pupilId, today).orEmpty()
                val currentOrNext = pickRelevantLesson(todayLessons, now)

                if (currentOrNext != null) {
                    val (lesson, isNow) = currentOrNext
                    val timeBadge = if (isNow) {
                        context.getString(R.string.diary_lesson_now)
                    } else {
                        lesson.timeStart.take(5)
                    }
                    val meta = buildString {
                        if (lesson.timeStart.isNotBlank() && lesson.timeEnd.isNotBlank()) {
                            append("${lesson.timeStart.take(5)}–${lesson.timeEnd.take(5)}")
                        }
                        if (lesson.room.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(lesson.room)
                        }
                    }.ifBlank { lesson.teacher }

                    views.setTextViewText(R.id.compact_widget_time, timeBadge)
                    views.setTextViewText(R.id.compact_widget_subject, lesson.subject)
                    views.setTextViewText(R.id.compact_widget_meta, meta)
                } else {
                    val tomorrowLessons = cache.read(pupilId, today.plusDays(1))
                        .orEmpty()
                        .filterNot { it.isCancelled }
                    val firstTomorrow = tomorrowLessons.firstOrNull()
                    if (firstTomorrow != null) {
                        views.setTextViewText(R.id.compact_widget_time, firstTomorrow.timeStart.take(5))
                        views.setTextViewText(R.id.compact_widget_subject, firstTomorrow.subject)
                        views.setTextViewText(
                            R.id.compact_widget_meta,
                            context.getString(R.string.widget_compact_tomorrow_meta, tomorrowLessons.size),
                        )
                    } else {
                        views.setTextViewText(R.id.compact_widget_time, "✓")
                        views.setTextViewText(
                            R.id.compact_widget_subject,
                            context.getString(R.string.home_live_done_today),
                        )
                        views.setTextViewText(
                            R.id.compact_widget_meta,
                            context.getString(R.string.widget_open_diary),
                        )
                    }
                }
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(GradeNotifications.EXTRA_DESTINATION, GradeNotifications.DESTINATION_DIARY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                widgetId + 10_000,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.compact_widget_root, pendingIntent)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
