# OkHttp / Okio — уникаємо попереджень R8 про опційні платформні залежності
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# AppWidgetProvider та BroadcastReceiver зберігаються через AndroidManifest
-keep class com.schooltoday.app.widget.TodayScheduleWidgetProvider { *; }
-keep class com.schooltoday.app.widget.CompactNextLessonWidgetProvider { *; }
-keep class com.schooltoday.app.data.notifications.GradeCheckAlarmReceiver { *; }
-keep class com.schooltoday.app.data.notifications.GradeCheckWorker { *; }
-keep class com.schooltoday.app.data.notifications.HomeworkReminderWorker { *; }
