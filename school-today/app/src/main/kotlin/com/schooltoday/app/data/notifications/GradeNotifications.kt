package com.schooltoday.app.data.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.schooltoday.app.MainActivity
import com.schooltoday.app.R

/**
 * Канал і побудова локальних сповіщень про нові оцінки.
 *
 * Один спільний білдер використовують і [GradeCheckWorker], і кнопка
 * «Тестове сповіщення», тому звук, стиль і навігація за тапом завжди
 * однакові.
 */
object GradeNotifications {

    const val CHANNEL_ID = "grade_updates"

    /** Extra для [MainActivity]: куди перейти після тапу по сповіщенню. */
    const val EXTRA_DESTINATION = "com.schooltoday.app.extra.DESTINATION"
    const val EXTRA_SUBJECT_ID = "com.schooltoday.app.extra.SUBJECT_ID"
    const val DESTINATION_SUBJECT_GRADES = "subject-grades"
    const val DESTINATION_DIARY = "diary"
    const val DESTINATION_HOMEWORK = "homework"
    const val DESTINATION_PROGRESS = "progress"
    const val DESTINATION_OUTAGES = "outages"

    private const val TEST_NOTIFICATION_ID = 9900

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.grade_notification_channel),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.grade_notification_channel_desc)
            enableVibration(true)
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** Показує одну оцінку. [subjectId] відкриває екран предмета після тапу. */
    fun postGrade(
        context: Context,
        title: String,
        text: String,
        subjectId: Int,
        notificationId: Int,
    ) {
        postNotification(
            context = context,
            title = title,
            text = text,
            destination = DESTINATION_SUBJECT_GRADES,
            subjectId = subjectId,
            notificationId = notificationId,
        )
    }

    /** Показує нове зауваження з уроку; тап відкриває щоденник. */
    fun postRemark(
        context: Context,
        title: String,
        text: String,
        notificationId: Int,
    ) {
        postNotification(
            context = context,
            title = title,
            text = text,
            destination = DESTINATION_DIARY,
            subjectId = 0,
            notificationId = notificationId,
        )
    }

    /** Вечірнє нагадування про невиконані ДЗ; тап відкриває «Домашні завдання». */
    fun postHomeworkReminder(
        context: Context,
        title: String,
        text: String,
        notificationId: Int,
    ) {
        postNotification(
            context = context,
            title = title,
            text = text,
            destination = DESTINATION_HOMEWORK,
            subjectId = 0,
            notificationId = notificationId,
        )
    }

    @SuppressLint("MissingPermission") // нижче явна перевірка canNotify()
    private fun postNotification(
        context: Context,
        title: String,
        text: String,
        destination: String,
        subjectId: Int,
        notificationId: Int,
    ) {
        ensureChannel(context)
        if (!canNotify(context)) return

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent(context, destination, subjectId, notificationId))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    /**
     * Тестове сповіщення з реальним білдером: перевіряє звук, стиль і тап
     * навігацію, не чекаючи на нову оцінку від школи.
     */
    fun showTest(context: Context) {
        postGrade(
            context = context,
            title = context.getString(
                R.string.grade_notification_title,
                context.getString(R.string.grade_notification_test_subject),
            ),
            text = context.getString(
                R.string.grade_notification_text,
                "11",
                context.getString(R.string.grade_notification_test_type),
                "10.45",
                "+0.15",
            ),
            subjectId = 0,
            notificationId = TEST_NOTIFICATION_ID,
        )
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun pendingIntent(
        context: Context,
        destination: String,
        subjectId: Int,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DESTINATION, destination)
            putExtra(EXTRA_SUBJECT_ID, subjectId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }
}
