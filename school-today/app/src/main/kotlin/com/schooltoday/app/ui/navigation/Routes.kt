package com.schooltoday.app.ui.navigation

/**
 * Маршрути другого рівня (відкриваються з вкладок і ховають нижню панель).
 */
object Routes {
    const val Diary = "diary"
    const val StudySchedule = "study-schedule"
    const val Homework = "homework"
    const val Rewards = "rewards"
    const val Progress = "progress"
    const val Attendance = "attendance"
    const val Reports = "reports"
    const val ChatList = "chat"
    const val ChatThread = "chat/{chatId}?chatName={chatName}"
    const val News = "news"
    const val Account = "account"
    const val ConnectChild = "connect-child"
    const val Notifications = "notifications"
    const val SubjectGrades = "subject-grades/{subjectId}"

    /** Маршрут стрічки чату з назвою діалогу в аргументах. */
    fun chatThread(chatId: Int, chatName: String): String =
        "chat/$chatId?chatName=${android.net.Uri.encode(chatName)}"
    
    /** Маршрут оцінок предмета з ID предмета в аргументі. */
    fun subjectGrades(subjectId: Int): String = "subject-grades/$subjectId"
    const val Login = "login"
}
