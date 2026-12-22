package com.schooltoday.app.ui.navigation

/**
 * Маршрути другого рівня (відкриваються з вкладок і ховають нижню панель).
 */
object Routes {
    const val Diary = "diary"
    const val StudySchedule = "study-schedule"
    const val Homework = "homework"
    const val Outages = "outages"
    const val ClassroomCourse = "classroom-course/{courseId}"
    const val ClassroomPostDetail = "classroom-post/{courseId}/{postId}"
    const val ClassroomTodo = "classroom-todo"
    const val ClassroomDetail = "classroom-detail/{assignmentId}"
    const val ClassroomPdf = "classroom-pdf?url={url}&title={title}"
    const val ClassroomWeb = "classroom-web?url={url}&title={title}"
    const val Rewards = "rewards"
    const val Progress = "progress"
    const val Attendance = "attendance"
    const val Reports = "reports"
    const val Evaluations = "evaluations"
    const val EvaluationDetail = "evaluation-detail/{documentId}"
    const val ChatList = "chat"
    const val ChatThread = "chat/{chatId}?chatName={chatName}"
    const val News = "news"
    const val Calendar = "calendar"
    const val SubjectGrades = "subject-grades/{subjectId}"
    const val Settings = "settings"

    /** Екран входу для акаунта Насті. */
    const val NastyaLogin = "nastya-login"

    /** Маршрут стрічки чату з назвою діалогу в аргументах. */
    fun chatThread(chatId: Int, chatName: String): String =
        "chat/$chatId?chatName=${android.net.Uri.encode(chatName)}"
    
    /** Маршрут оцінок предмета з ID предмета в аргументі. */
    fun subjectGrades(subjectId: Int): String = "subject-grades/$subjectId"

    /** Маршрут перегляду табеля з ID документа в аргументі. */
    fun evaluationDetail(documentId: Int): String = "evaluation-detail/$documentId"

    fun classroomCourse(courseId: String): String =
        "classroom-course/${android.net.Uri.encode(courseId)}"

    fun classroomPostDetail(courseId: String, postId: String): String =
        "classroom-post/${android.net.Uri.encode(courseId)}/${android.net.Uri.encode(postId)}"

    fun classroomDetail(assignmentId: String): String =
        "classroom-detail/${android.net.Uri.encode(assignmentId)}"

    fun classroomPdf(url: String, title: String): String =
        "classroom-pdf?url=${android.net.Uri.encode(url)}&title=${android.net.Uri.encode(title)}"

    fun classroomWeb(url: String, title: String): String =
        "classroom-web?url=${android.net.Uri.encode(url)}&title=${android.net.Uri.encode(title)}"

    const val Login = "login"
}
