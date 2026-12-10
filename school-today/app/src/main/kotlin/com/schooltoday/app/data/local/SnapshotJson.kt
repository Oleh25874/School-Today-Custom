package com.schooltoday.app.data.local

import com.schooltoday.app.model.AttendanceDay
import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.CalendarEventType
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ChildInfo
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.ClassReaction
import com.schooltoday.app.model.ClassTeacher
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.DaySchedule
import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.EvaluationColumn
import com.schooltoday.app.model.EvaluationDocument
import com.schooltoday.app.model.EvaluationKind
import com.schooltoday.app.model.EvaluationRow
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.HomeworkItem
import com.schooltoday.app.model.Lesson
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.PeriodRange
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportTypeOption
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardEntry
import com.schooltoday.app.model.RewardGroup
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.SchoolReport
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Ручна JSON-серіалізація знімка. Проєкт свідомо не тягне kotlinx.serialization,
 * тому всі моделі кодуються/декодуються тут, в одному місці.
 *
 * Декодер терпимий до відсутніх полів: невідомий/пошкоджений знімок краще
 * проігнорувати й показати мережеві дані, ніж упасти на старті.
 */
internal object SnapshotJson {

    private const val VERSION = 3

    fun encode(snapshot: SchoolSnapshot): JSONObject = JSONObject().apply {
        put("version", VERSION)
        snapshot.weekStart?.let { put("weekStart", it.toString()) }
        snapshot.profile?.let { put("profile", encodeProfile(it)) }
        snapshot.schedule?.let { put("schedule", it.toJsonArray(::encodeDaySchedule)) }
        snapshot.diary?.let { put("diary", encodeDiary(it)) }
        snapshot.homeworks?.let { put("homeworks", it.toJsonArray(::encodeHomework)) }
        snapshot.reports?.let { put("reports", encodeReports(it)) }
        snapshot.evaluations?.let { put("evaluations", encodeEvaluations(it)) }
        snapshot.attendance?.let { put("attendance", encodeAttendance(it)) }
        snapshot.rewards?.let { put("rewards", encodeRewards(it)) }
        snapshot.calendarEvents?.let { put("calendarEvents", it.toJsonArray(::encodeCalendarEvent)) }
        snapshot.news?.let { put("news", it.toJsonArray(::encodeNews)) }
        put("schoolClassLoaded", snapshot.schoolClassLoaded)
        snapshot.schoolClass?.let { put("schoolClass", encodeSchoolClass(it)) }
        snapshot.classMessages?.let { put("classMessages", it.toJsonArray(::encodeClassMessage)) }
        snapshot.chatList?.let { put("chatList", it.toJsonArray(::encodeChatSummary)) }
        snapshot.connectUsers?.let { put("connectUsers", it.toJsonArray(::encodeRemotePupil)) }
        snapshot.parentNotifications?.let { put("parentNotifications", it.toStringArray()) }
    }

    fun decode(root: JSONObject): SchoolSnapshot? = runCatching {
        if (root.optInt("version", 1) < VERSION) return@runCatching null
        SchoolSnapshot(
            weekStart = root.dateOrNull("weekStart"),
            profile = root.objectOrNull("profile")?.let(::decodeProfile),
            schedule = root.arrayOrNull("schedule")?.let { array -> array.objects().map(::decodeDaySchedule) },
            diary = root.objectOrNull("diary")?.let(::decodeDiary),
            homeworks = root.arrayOrNull("homeworks")?.let { array -> array.objects().map(::decodeHomework) },
            reports = root.objectOrNull("reports")?.let(::decodeReports),
            evaluations = root.objectOrNull("evaluations")?.let(::decodeEvaluations),
            attendance = root.objectOrNull("attendance")?.let(::decodeAttendance),
            rewards = root.objectOrNull("rewards")?.let(::decodeRewards),
            calendarEvents = root.arrayOrNull("calendarEvents")
                ?.let { array -> array.objects().map(::decodeCalendarEvent) },
            news = root.arrayOrNull("news")?.let { array -> array.objects().map(::decodeNews) },
            schoolClassLoaded = root.optBoolean("schoolClassLoaded", false),
            schoolClass = root.objectOrNull("schoolClass")?.let(::decodeSchoolClass),
            classMessages = root.arrayOrNull("classMessages")
                ?.let { array -> array.objects().map(::decodeClassMessage) },
            chatList = root.arrayOrNull("chatList")?.let { array -> array.objects().map(::decodeChatSummary) },
            connectUsers = root.arrayOrNull("connectUsers")
                ?.let { array -> array.objects().map(::decodeRemotePupil) },
            parentNotifications = root.arrayOrNull("parentNotifications")?.strings(),
        )
    }.getOrNull()

    // ===== Профіль =====

    private fun encodeProfile(value: UserProfile): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("email", value.email)
        put("roleName", value.roleName)
        put("schoolName", value.schoolName)
        put("className", value.className)
        put("children", value.children.toJsonArray(::encodeChild))
        putNullable("selectedChildId", value.selectedChildId)
    }

    private fun decodeProfile(obj: JSONObject): UserProfile = UserProfile(
        id = obj.optString("id"),
        name = obj.optString("name"),
        email = obj.optString("email"),
        roleName = obj.optString("roleName"),
        schoolName = obj.optString("schoolName"),
        className = obj.optString("className"),
        children = obj.arrayOrNull("children")?.objects()?.map(::decodeChild).orEmpty(),
        selectedChildId = obj.stringOrNull("selectedChildId"),
    )

    private fun encodeChild(value: ChildInfo): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("className", value.className)
        put("schoolName", value.schoolName)
    }

    private fun decodeChild(obj: JSONObject): ChildInfo = ChildInfo(
        id = obj.optString("id"),
        name = obj.optString("name"),
        className = obj.optString("className"),
        schoolName = obj.optString("schoolName"),
    )

    // ===== Розклад =====

    fun encodeDaySchedule(value: DaySchedule): JSONObject = JSONObject().apply {
        put("date", value.date.toString())
        put("dayOfWeekName", value.dayOfWeekName)
        put("lessons", value.lessons.toJsonArray(::encodeLesson))
    }

    fun decodeDaySchedule(obj: JSONObject): DaySchedule = DaySchedule(
        date = obj.dateOrNull("date") ?: LocalDate.MIN,
        dayOfWeekName = obj.optString("dayOfWeekName"),
        lessons = obj.arrayOrNull("lessons")?.objects()?.map(::decodeLesson).orEmpty(),
    )

    fun encodeLesson(value: Lesson): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("number", value.number)
        put("timeStart", value.timeStart)
        put("timeEnd", value.timeEnd)
        put("subject", value.subject)
        put("room", value.room)
        put("teacher", value.teacher)
        put("topic", value.topic)
        putNullable("homework", value.homework)
        putNullable("homeworkDue", value.homeworkDue)
        putNullable("grade", value.grade)
        putNullable("gradeType", value.gradeType)
        putNullable("gradeDate", value.gradeDate?.toString())
        putNullable("isPresent", value.isPresent)
        put("isCancelled", value.isCancelled)
        putNullable("remark", value.remark)
        putNullable("date", value.date?.toString())
    }

    fun decodeLesson(obj: JSONObject): Lesson = Lesson(
        id = obj.optInt("id"),
        number = obj.optInt("number"),
        timeStart = obj.optString("timeStart"),
        timeEnd = obj.optString("timeEnd"),
        subject = obj.optString("subject"),
        room = obj.optString("room"),
        teacher = obj.optString("teacher"),
        topic = obj.optString("topic"),
        // Старі знімки писали те саме поле під назвою `homeworkCurrent`.
        homework = obj.stringOrNull("homework") ?: obj.stringOrNull("homeworkCurrent"),
        homeworkDue = obj.stringOrNull("homeworkDue"),
        grade = obj.stringOrNull("grade"),
        gradeType = obj.stringOrNull("gradeType"),
        gradeDate = obj.dateOrNull("gradeDate"),
        isPresent = obj.booleanOrNull("isPresent"),
        isCancelled = obj.optBoolean("isCancelled", false),
        remark = obj.stringOrNull("remark"),
        date = obj.dateOrNull("date"),
    )

    // ===== Щоденник / оцінки =====

    private fun encodeDiary(value: DiarySnapshot): JSONObject = JSONObject().apply {
        put("periods", value.periods.toJsonArray(::encodePeriod))
        putNullable("currentPeriodId", value.currentPeriodId)
        put("entries", value.entries.toJsonArray(::encodeDiscipline))
        put("hideAverage", value.hideAverage)
        put("isAccumulating", value.isAccumulating)
    }

    private fun decodeDiary(obj: JSONObject): DiarySnapshot = DiarySnapshot(
        periods = obj.arrayOrNull("periods")?.objects()?.map(::decodePeriod).orEmpty(),
        currentPeriodId = obj.intOrNull("currentPeriodId"),
        entries = obj.arrayOrNull("entries")?.objects()?.map(::decodeDiscipline).orEmpty(),
        hideAverage = obj.optBoolean("hideAverage", false),
        isAccumulating = obj.optBoolean("isAccumulating", false),
    )

    private fun encodePeriod(value: StudyPeriod): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
    }

    private fun decodePeriod(obj: JSONObject): StudyPeriod = StudyPeriod(
        id = obj.optInt("id"),
        name = obj.optString("name"),
    )

    private fun encodeDiscipline(value: DisciplineDiary): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("subject", value.subject)
        put("periodId", value.periodId)
        putNullable("teacher", value.teacher)
        putNullable("averageMark", value.averageMark)
        put("missedLessons", value.missedLessons)
        put("marks", value.marks.toJsonArray(::encodeMark))
        putNullable("presenceProgress", value.presenceProgress)
        putNullable("presence", value.presence)
    }

    private fun decodeDiscipline(obj: JSONObject): DisciplineDiary = DisciplineDiary(
        id = obj.optInt("id"),
        subject = obj.optString("subject"),
        periodId = obj.optInt("periodId"),
        teacher = obj.stringOrNull("teacher"),
        averageMark = obj.stringOrNull("averageMark"),
        missedLessons = obj.optInt("missedLessons"),
        marks = obj.arrayOrNull("marks")?.objects()?.map(::decodeMark).orEmpty(),
        presenceProgress = obj.doubleOrNull("presenceProgress"),
        presence = obj.stringOrNull("presence"),
    )

    private fun encodeMark(value: MarkEntry): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("value", value.value)
        putNullable("type", value.type)
        putNullable("topic", value.topic)
        putNullable("comment", value.comment)
        putNullable("date", value.date?.toString())
    }

    private fun decodeMark(obj: JSONObject): MarkEntry = MarkEntry(
        id = obj.optString("id"),
        value = obj.optString("value"),
        type = obj.stringOrNull("type"),
        topic = obj.stringOrNull("topic"),
        comment = obj.stringOrNull("comment"),
        date = obj.dateOrNull("date"),
    )

    // ===== Домашні завдання =====

    private fun encodeHomework(value: HomeworkItem): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("subject", value.subject)
        put("task", value.task)
        put("dueDate", value.dueDate.toString())
        put("teacher", value.teacher)
        put("isCompleted", value.isCompleted)
    }

    private fun decodeHomework(obj: JSONObject): HomeworkItem = HomeworkItem(
        id = obj.optString("id"),
        subject = obj.optString("subject"),
        task = obj.optString("task"),
        dueDate = obj.dateOrNull("dueDate") ?: LocalDate.MIN,
        teacher = obj.optString("teacher"),
        isCompleted = obj.optBoolean("isCompleted", false),
    )

    // ===== Табелі =====

    private fun encodeReports(value: ReportsSnapshot): JSONObject = JSONObject().apply {
        put("periods", value.periods.toJsonArray(::encodePeriodRange))
        put("reportTypes", value.reportTypes.toJsonArray(::encodeReportType))
        put("reports", value.reports.toJsonArray(::encodeReport))
    }

    private fun decodeReports(obj: JSONObject): ReportsSnapshot = ReportsSnapshot(
        periods = obj.arrayOrNull("periods")?.objects()?.map(::decodePeriodRange).orEmpty(),
        reportTypes = obj.arrayOrNull("reportTypes")?.objects()?.map(::decodeReportType).orEmpty(),
        reports = obj.arrayOrNull("reports")?.objects()?.map(::decodeReport).orEmpty(),
    )

    private fun encodePeriodRange(value: PeriodRange): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        putNullable("start", value.start?.toString())
        putNullable("end", value.end?.toString())
    }

    private fun decodePeriodRange(obj: JSONObject): PeriodRange = PeriodRange(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        start = obj.dateOrNull("start"),
        end = obj.dateOrNull("end"),
    )

    private fun encodeReportType(value: ReportTypeOption): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
    }

    private fun decodeReportType(obj: JSONObject): ReportTypeOption = ReportTypeOption(
        id = obj.optInt("id"),
        name = obj.optString("name"),
    )

    private fun encodeReport(value: SchoolReport): JSONObject = JSONObject().apply {
        put("id", value.id)
        putNullable("date", value.date?.toString())
        put("reportTypeId", value.reportTypeId)
        put("typeName", value.typeName)
        putNullable("additionalData", value.additionalData)
        put("author", value.author)
        put("message", value.message)
        put("severity", value.severity)
        put("attachments", value.attachments)
    }

    private fun decodeReport(obj: JSONObject): SchoolReport = SchoolReport(
        id = obj.optInt("id"),
        date = obj.dateOrNull("date"),
        reportTypeId = obj.optInt("reportTypeId"),
        typeName = obj.optString("typeName"),
        additionalData = obj.stringOrNull("additionalData"),
        author = obj.optString("author"),
        message = obj.optString("message"),
        severity = obj.optInt("severity"),
        attachments = obj.optInt("attachments"),
    )

    // ===== Табелі / свідоцтва =====

    private fun encodeEvaluations(value: EvaluationSnapshot): JSONObject = JSONObject().apply {
        put("documents", value.documents.toJsonArray(::encodeEvaluationDocument))
    }

    private fun decodeEvaluations(obj: JSONObject): EvaluationSnapshot = EvaluationSnapshot(
        documents = obj.arrayOrNull("documents")?.objects()?.map(::decodeEvaluationDocument).orEmpty(),
    )

    private fun encodeEvaluationDocument(value: EvaluationDocument): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("kind", value.kind.name)
        put("isSigned", value.isSigned)
        putNullable("date", value.date?.toString())
        put("columns", value.columns.toJsonArray { column ->
            JSONObject().put("typeId", column.typeId).put("name", column.name)
        })
        put("rows", value.rows.toJsonArray(::encodeEvaluationRow))
    }

    private fun decodeEvaluationDocument(obj: JSONObject): EvaluationDocument = EvaluationDocument(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        kind = runCatching { EvaluationKind.valueOf(obj.optString("kind")) }
            .getOrDefault(EvaluationKind.Timesheet),
        isSigned = obj.optBoolean("isSigned", false),
        date = obj.dateOrNull("date"),
        columns = obj.arrayOrNull("columns")?.objects()?.map { column ->
            EvaluationColumn(typeId = column.optInt("typeId"), name = column.optString("name"))
        }.orEmpty(),
        rows = obj.arrayOrNull("rows")?.objects()?.map(::decodeEvaluationRow).orEmpty(),
    )

    /** Ключі мапи — Int, тож оцінки кодуємо масивом пар, а не обʼєктом. */
    private fun encodeEvaluationRow(value: EvaluationRow): JSONObject = JSONObject().apply {
        put("disciplineId", value.disciplineId)
        put("subject", value.subject)
        put("values", value.values.toJsonArray())
        putNullable("comment", value.comment)
    }

    private fun decodeEvaluationRow(obj: JSONObject): EvaluationRow = EvaluationRow(
        disciplineId = obj.optInt("disciplineId"),
        subject = obj.optString("subject"),
        values = obj.arrayOrNull("values")?.objects()
            ?.mapNotNull { entry ->
                entry.optInt("typeId").takeIf { entry.has("typeId") }
                    ?.let { it to entry.optString("mark") }
            }
            ?.toMap()
            .orEmpty(),
        comment = obj.stringOrNull("comment"),
    )

    // ===== Відвідуваність =====

    private fun encodeAttendance(value: AttendanceSnapshot): JSONObject = JSONObject().apply {
        put("periods", value.periods.toJsonArray(::encodePeriodRange))
        put("days", value.days.toJsonArray(::encodeAttendanceDay))
    }

    private fun decodeAttendance(obj: JSONObject): AttendanceSnapshot = AttendanceSnapshot(
        periods = obj.arrayOrNull("periods")?.objects()?.map(::decodePeriodRange).orEmpty(),
        days = obj.arrayOrNull("days")?.objects()?.map(::decodeAttendanceDay).orEmpty(),
    )

    private fun encodeAttendanceDay(value: AttendanceDay): JSONObject = JSONObject().apply {
        put("date", value.date.toString())
        put("isPresent", value.isPresent)
        putNullable("absenceType", value.absenceType)
        putNullable("comment", value.comment)
        put("isOnline", value.isOnline)
        put("attendanceTimes", value.attendanceTimes.toStringArray())
    }

    private fun decodeAttendanceDay(obj: JSONObject): AttendanceDay = AttendanceDay(
        date = obj.dateOrNull("date") ?: LocalDate.MIN,
        isPresent = obj.optBoolean("isPresent", false),
        absenceType = obj.stringOrNull("absenceType"),
        comment = obj.stringOrNull("comment"),
        isOnline = obj.optBoolean("isOnline", false),
        attendanceTimes = obj.arrayOrNull("attendanceTimes")?.strings().orEmpty(),
    )

    // ===== Заохочення =====

    private fun encodeRewards(value: RewardsSnapshot): JSONObject = JSONObject().apply {
        put("groups", value.groups.toJsonArray(::encodeRewardGroup))
    }

    private fun decodeRewards(obj: JSONObject): RewardsSnapshot = RewardsSnapshot(
        groups = obj.arrayOrNull("groups")?.objects()?.map(::decodeRewardGroup).orEmpty(),
    )

    private fun encodeRewardGroup(value: RewardGroup): JSONObject = JSONObject().apply {
        put("name", value.name)
        put("entries", value.entries.toJsonArray(::encodeRewardEntry))
    }

    private fun decodeRewardGroup(obj: JSONObject): RewardGroup = RewardGroup(
        name = obj.optString("name"),
        entries = obj.arrayOrNull("entries")?.objects()?.map(::decodeRewardEntry).orEmpty(),
    )

    private fun encodeRewardEntry(value: RewardEntry): JSONObject = JSONObject().apply {
        put("title", value.title)
        put("points", value.points)
        putNullable("date", value.date?.toString())
        put("author", value.author)
        put("comment", value.comment)
    }

    private fun decodeRewardEntry(obj: JSONObject): RewardEntry = RewardEntry(
        title = obj.optString("title"),
        points = obj.optDouble("points", 0.0),
        date = obj.dateOrNull("date"),
        author = obj.optString("author"),
        comment = obj.optString("comment"),
    )

    // ===== Календар =====

    private fun encodeCalendarEvent(value: CalendarEvent): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        putNullable("date", value.date?.toString())
        putNullable("time", value.time)
        putNullable("notes", value.notes)
        put("type", value.type.name)
        putNullable("meetingName", value.meetingName)
        put("hasVideoConference", value.hasVideoConference)
    }

    private fun decodeCalendarEvent(obj: JSONObject): CalendarEvent = CalendarEvent(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        date = obj.dateOrNull("date"),
        time = obj.stringOrNull("time"),
        notes = obj.stringOrNull("notes"),
        type = runCatching { CalendarEventType.valueOf(obj.optString("type")) }
            .getOrDefault(CalendarEventType.Other),
        meetingName = obj.stringOrNull("meetingName"),
        hasVideoConference = obj.optBoolean("hasVideoConference", false),
    )

    // ===== Новини =====

    private fun encodeNews(value: NewsItem): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("title", value.title)
        put("message", value.message)
        put("author", value.author)
        putNullable("published", value.published?.toString())
        put("isNew", value.isNew)
        put("imageUrls", value.imageUrls.toStringArray())
    }

    private fun decodeNews(obj: JSONObject): NewsItem = NewsItem(
        id = obj.optInt("id"),
        title = obj.optString("title"),
        message = obj.optString("message"),
        author = obj.optString("author"),
        published = obj.dateOrNull("published"),
        isNew = obj.optBoolean("isNew", false),
        imageUrls = obj.arrayOrNull("imageUrls")?.strings().orEmpty(),
    )

    // ===== Клас =====

    private fun encodeSchoolClass(value: SchoolClass): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("pupils", value.pupils.toJsonArray(::encodeClassmate))
        put("teachers", value.teachers.toJsonArray(::encodeClassTeacher))
    }

    private fun decodeSchoolClass(obj: JSONObject): SchoolClass = SchoolClass(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        pupils = obj.arrayOrNull("pupils")?.objects()?.map(::decodeClassmate).orEmpty(),
        teachers = obj.arrayOrNull("teachers")?.objects()?.map(::decodeClassTeacher).orEmpty(),
    )

    private fun encodeClassmate(value: Classmate): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("isMine", value.isMine)
        putNullable("birthday", value.birthday?.toString())
        putNullable("avatarUrl", value.avatarUrl)
    }

    private fun decodeClassmate(obj: JSONObject): Classmate = Classmate(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        isMine = obj.optBoolean("isMine", false),
        birthday = obj.dateOrNull("birthday"),
        avatarUrl = obj.stringOrNull("avatarUrl"),
    )

    private fun encodeClassTeacher(value: ClassTeacher): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("role", value.role)
        putNullable("avatarUrl", value.avatarUrl)
    }

    private fun decodeClassTeacher(obj: JSONObject): ClassTeacher = ClassTeacher(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        role = obj.optString("role"),
        avatarUrl = obj.stringOrNull("avatarUrl"),
    )

    private fun encodeClassMessage(value: ClassMessage): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("header", value.header)
        put("message", value.message)
        put("sender", value.sender)
        putNullable("created", value.created?.toString())
        put("isLesson", value.isLesson)
        put("reactions", value.reactions.toJsonArray(::encodeClassReaction))
        put("attachments", value.attachments)
    }

    private fun decodeClassMessage(obj: JSONObject): ClassMessage = ClassMessage(
        id = obj.optInt("id"),
        header = obj.optString("header"),
        message = obj.optString("message"),
        sender = obj.optString("sender"),
        created = obj.dateOrNull("created"),
        isLesson = obj.optBoolean("isLesson", false),
        reactions = obj.arrayOrNull("reactions")?.objects()?.map(::decodeClassReaction).orEmpty(),
        attachments = obj.optInt("attachments"),
    )

    private fun encodeClassReaction(value: ClassReaction): JSONObject = JSONObject().apply {
        put("name", value.name)
        put("count", value.count)
    }

    private fun decodeClassReaction(obj: JSONObject): ClassReaction = ClassReaction(
        name = obj.optString("name"),
        count = obj.optInt("count"),
    )

    // ===== Чат / діти / сповіщення =====

    private fun encodeChatSummary(value: ChatSummary): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("lastMessage", value.lastMessage)
        putNullable("created", value.created?.toString())
        put("unreadCount", value.unreadCount)
        put("isGroup", value.isGroup)
        put("participants", value.participants)
    }

    private fun decodeChatSummary(obj: JSONObject): ChatSummary = ChatSummary(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        lastMessage = obj.optString("lastMessage"),
        created = obj.dateTimeOrNull("created"),
        unreadCount = obj.optInt("unreadCount"),
        isGroup = obj.optBoolean("isGroup", false),
        participants = obj.optInt("participants", 1),
    )

    fun encodeChatMessage(value: ChatMessage): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("author", value.author)
        put("text", value.text)
        putNullable("created", value.created?.toString())
        put("isReceived", value.isReceived)
        put("isRemoved", value.isRemoved)
        put("isPinned", value.isPinned)
        put("attachments", value.attachments)
        put("isVoice", value.isVoice)
        putNullable("replyText", value.replyText)
        putNullable("replyAuthor", value.replyAuthor)
    }

    fun decodeChatMessage(obj: JSONObject): ChatMessage = ChatMessage(
        id = obj.optInt("id"),
        author = obj.optString("author"),
        text = obj.optString("text"),
        created = obj.dateTimeOrNull("created"),
        isReceived = obj.optBoolean("isReceived", true),
        isRemoved = obj.optBoolean("isRemoved", false),
        isPinned = obj.optBoolean("isPinned", false),
        attachments = obj.optInt("attachments"),
        isVoice = obj.optBoolean("isVoice", false),
        replyText = obj.stringOrNull("replyText"),
        replyAuthor = obj.stringOrNull("replyAuthor"),
    )

    private fun encodeRemotePupil(value: RemotePupil): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("name", value.name)
        put("className", value.className)
        putNullable("birthday", value.birthday?.toString())
    }

    private fun decodeRemotePupil(obj: JSONObject): RemotePupil = RemotePupil(
        id = obj.optInt("id"),
        name = obj.optString("name"),
        className = obj.optString("className"),
        birthday = obj.dateOrNull("birthday"),
    )

    // ===== Хелпери =====

    private fun JSONObject.putNullable(name: String, value: Any?): JSONObject =
        put(name, value ?: JSONObject.NULL)

    private fun JSONObject.stringOrNull(name: String): String? =
        if (!has(name) || isNull(name)) null else optString(name)

    private fun JSONObject.intOrNull(name: String): Int? =
        if (!has(name) || isNull(name)) null else optInt(name)

    private fun JSONObject.doubleOrNull(name: String): Double? =
        if (!has(name) || isNull(name)) null else optDouble(name)

    private fun JSONObject.booleanOrNull(name: String): Boolean? =
        if (!has(name) || isNull(name)) null else optBoolean(name)

    private fun JSONObject.dateOrNull(name: String): LocalDate? =
        stringOrNull(name)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun JSONObject.dateTimeOrNull(name: String): LocalDateTime? =
        stringOrNull(name)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

    private fun JSONObject.arrayOrNull(name: String): JSONArray? =
        if (!has(name) || isNull(name)) null else optJSONArray(name)

    private fun JSONObject.objectOrNull(name: String): JSONObject? =
        if (!has(name) || isNull(name)) null else optJSONObject(name)

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONArray.strings(): List<String> =
        (0 until length()).mapNotNull { index ->
            if (isNull(index)) null else optString(index)
        }

    private fun List<String>.toStringArray(): JSONArray = JSONArray().apply {
        this@toStringArray.forEach { put(it) }
    }

    private inline fun <T> List<T>.toJsonArray(transform: (T) -> Any): JSONArray = JSONArray().apply {
        this@toJsonArray.forEach { put(transform(it)) }
    }

    /** Мапа оцінок у рядку табеля: `{"typeId": 1, "mark": "10"}` на кожну колонку. */
    private fun Map<Int, String>.toJsonArray(): JSONArray = JSONArray().apply {
        this@toJsonArray.forEach { (typeId, mark) ->
            put(JSONObject().put("typeId", typeId).put("mark", mark))
        }
    }
}
