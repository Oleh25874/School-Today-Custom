package com.schooltoday.app.data.remote

import com.schooltoday.app.model.AttendanceSnapshot
import com.schooltoday.app.model.CalendarEvent
import com.schooltoday.app.model.CalendarEventType
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.model.ChatSummary
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.ClassReaction
import com.schooltoday.app.model.ClassTeacher
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.AttendanceDay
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
import com.schooltoday.app.model.PeriodRange
import com.schooltoday.app.model.RemotePupil
import com.schooltoday.app.model.ReportTypeOption
import com.schooltoday.app.model.ReportsSnapshot
import com.schooltoday.app.model.RewardEntry
import com.schooltoday.app.model.RewardGroup
import com.schooltoday.app.model.RewardsSnapshot
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.model.School
import com.schooltoday.app.model.SchoolClass
import com.schooltoday.app.model.SchoolReport
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.DataException
import com.schooltoday.app.data.local.DeviceIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Результат входу так, як його розуміє UI. */
sealed interface SignInOutcome {
    data class Success(val userId: String) : SignInOutcome
    data class NeedsCode(val method: TwoFactorMethod) : SignInOutcome

    /**
     * Відмова сервера. `temporary` відрізняє тимчасовий збій (перевантаження,
     * блокування пристрою) від невірних облікових даних: UI показує різні
     * тексти, а шару даних не потрібно знати ресурси Android.
     */
    data class Rejected(
        val message: String?,
        val temporary: Boolean = false,
    ) : SignInOutcome
}

enum class TwoFactorMethod { Email, Authenticator, Unknown }

/**
 * Обгортка над ендпоінтами School Today. Усі шляхи й назви полів відновлені
 * з декомпільованого `SchoolApp.dll` (див. `docs/legacy-api.md`), тому розбір
 * навмисно терпимий: невідомі поля ігноруються, відсутні дають null.
 */
class SchoolApi(
    private val client: ApiClient,
    private val deviceIds: DeviceIdProvider,
) {

    /** Колбек на 401 Unauthorized для автоматичного повторного входу. */
    var onUnauthorized: (suspend () -> Unit)? = null
        set(value) {
            field = value
            client.onUnauthorized = value
        }

    /** Сервер ставить culture-cookie, без нього частина назв приходить англійською. */
    suspend fun initialize(allowRetry: Boolean = true) {
        client.postParams("api/Init/Initialize", mapOf("culture" to "uk"), allowRetry = allowRetry)
    }

    suspend fun signIn(
        identifier: String,
        password: String,
        code: String? = null,
        locationId: Int? = null,
    ): SignInOutcome {
        val loginModel = JSONObject()
            .put("LoginType", 0)
            .put("Identifier", identifier)
            .put("Token", password)
        if (code != null) loginModel.put("TotpCode", code)

        val body = JSONObject()
            .put("LoginModel", loginModel)
            .put("DeviceId", deviceIds.deviceId)
            .put("OSDeviceId", deviceIds.osDeviceId)
            .put("NativePushToken", org.json.JSONObject.NULL)
            .put("NativePushEnvironment", org.json.JSONObject.NULL)
            .put("SupportsNativePush", true)
            .put("Locale", "uk")
            .put("Platform", "Android")
            .put("AppVersion", BuildConfig.VERSION_NAME)
            .put("AppID", APP_ID)
        // Легаси шле LocationID як null у тілі і передає школу виключно через cookie `school=<id>`.
        body.put("LocationID", org.json.JSONObject.NULL)
        if (locationId != null) {
            client.setSchoolId(locationId)
        }

        val response = JSONObject(client.post("api/Security/SignIn", body).orEmpty())
        val result = response.unwrap()
        val message = result.apiMessage() ?: response.apiMessage()

        if (result.bool("TwoFactorRequired") == true) {
            val method = when (result.string("TwoFactorMethod")?.lowercase(Locale.ROOT)) {
                "email" -> TwoFactorMethod.Email
                "authenticator" -> TwoFactorMethod.Authenticator
                else -> TwoFactorMethod.Unknown
            }
            return SignInOutcome.NeedsCode(method)
        }

        // Тимчасова помилка сервера (наприклад, перевантаження або блокування пристрою)
        if (result.bool("TemporaryFailure") == true) {
            return SignInOutcome.Rejected(message = message, temporary = true)
        }

        val userId = result.string("UserId")
        val success = result.bool("Success") ?: (userId != null)
        return if (success && userId != null) {
            SignInOutcome.Success(userId)
        } else {
            SignInOutcome.Rejected(message)
        }
    }

    /**
     * Отримує список реальних шкіл із API (легаси: `IAppService.GetSchools` -> `GET api/App/GetSchools`).
     * Поля відповіді: `SchoolID`, `Name`, `Region`.
     */
    suspend fun getSchools(): List<School> {
        return parseObjectList(client.get("api/App/GetSchools").orEmpty()).mapNotNull { item ->
            val id = item.int("SchoolID", "Id") ?: return@mapNotNull null
            School(
                id = id,
                name = item.string("Name").orEmpty(),
                region = item.string("Region").orEmpty(),
            )
        }
    }

    suspend fun signOut() {
        runCatching { client.postParams("api/Security/SignOutOS", mapOf("deviceId" to null)) }
    }

    /** Профіль користувача: ім'я, пошта, школа. */
    suspend fun user(userId: String, allowRetry: Boolean = true): RemoteUser? {
        val body = JSONObject()
            .put("AppID", APP_ID)
            .put("UserID", userId)
            .put("IsShopSupportedByMobileAppVersion", true)
        // Мережеві та auth-помилки не ковтаємо: інакше тимчасовий збій
        // виглядає як «користувача немає» і сесія очищається даремно.
        val raw = try {
            client.post("api/User/GetUserData", body, allowRetry = allowRetry).orEmpty()
        } catch (error: DataException) {
            when (error.error) {
                DataError.Network, DataError.Unauthorized -> throw error
                else -> return null
            }
        }
        val response = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val obj = response.unwrap() ?: return null
        val id = obj.string("ID", "Id") ?: userId
        return RemoteUser(
            id = id,
            name = obj.string("FullName", "Name").orEmpty(),
            email = obj.string("Email").orEmpty(),
            type = obj.string("UserType").orEmpty(),
            code = obj.string("Code"),
        )
    }

    /**
     * Діти (або сам учень), доступні цьому акаунту.
     * Повертає плаский список — групи класів нам не потрібні.
     */
    suspend fun pupils(): List<RemotePupil> =
        pupilGroups(includeAllPupils = false).flatMap { it.pupils }

    /**
     * Клас обраної дитини разом з однокласниками. `includeAllPupil=true` —
     * саме так старий застосунок відкривав екран «Клас» (PupilClassViewModel).
     * Якщо дитину не знайдено в жодній групі, беремо перший клас.
     */
    suspend fun schoolClass(pupilId: Int?): SchoolClass? {
        val groups = pupilGroups(includeAllPupils = true)
        val group = groups.firstOrNull { group ->
            pupilId != null && group.pupils.any { it.id == pupilId }
        } ?: groups.firstOrNull() ?: return null

        val targetPupilId = pupilId ?: group.pupils.firstOrNull()?.id
        val partialTeachers = if (targetPupilId != null) {
            runCatching { pupilTeachersFromPartial(targetPupilId) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        return SchoolClass(
            id = group.id,
            name = group.name,
            pupils = group.pupils.map {
                Classmate(
                    id = it.id,
                    name = it.name,
                    birthday = it.birthday,
                    avatarUrl = it.avatarUrl,
                )
            },
            teachers = partialTeachers.ifEmpty { group.teachers },
        )
    }

    /**
     * Повний список вчителів дитини з їхніми фото та предметами:
     * веб-портал підвантажує його через `ProfileModule/PupilTeachersPartial/{pupilId}?type=5`.
     */
    private suspend fun pupilTeachersFromPartial(pupilId: Int): List<ClassTeacher> {
        val html = client.get(
            "ProfileModule/PupilTeachersPartial/$pupilId",
            mapOf("type" to "5"),
        ).orEmpty()
        if (html.isBlank()) return emptyList()

        val itemBlocks = html.split("<div class=\"list-group-item")
        if (itemBlocks.size <= 1) return emptyList()

        return itemBlocks.drop(1).mapNotNull { block ->
            val rawName = TEACHER_NAME_REGEX.find(block)?.groupValues?.getOrNull(1)
                ?: TEACHER_STRONG_REGEX.find(block)?.groupValues?.getOrNull(1)
            val name = rawName.stripHtml()
            if (name.isBlank()) return@mapNotNull null

            val role = TEACHER_ROLE_REGEX.find(block)?.groupValues?.getOrNull(1).stripHtml()
            val imgSrc = TEACHER_IMG_REGEX.find(block)?.groupValues?.getOrNull(1)
                ?.trim()
                ?.takeIf { it.isNotBlank() && it != "null" }
            val recipientId = TEACHER_ID_REGEX.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

            ClassTeacher(
                id = recipientId,
                name = name,
                role = role,
                avatarUrl = imgSrc?.let(::normalizeImageUrl),
            )
        }
    }

    private fun Int?.orZero(): Int = this ?: 0

    private suspend fun pupilGroups(includeAllPupils: Boolean): List<RemotePupilGroup> {
        val body = client.get(
            "api/Pupil/GetAllByUser",
            mapOf(
                "includeAllPupil" to includeAllPupils.toString(),
                "type" to "0",
            ),
        ).orEmpty()

        val groups = parseObjectList(body)

        return groups.mapNotNull { group ->
            val className = group.string("Name", "ClassName")?.decodeHtmlEntities()?.trim().orEmpty()
            val pupils = group.array("PupilList").objects().mapNotNull { pupil ->
                val id = pupil.int("ID", "Id") ?: return@mapNotNull null
                if (id == 0) return@mapNotNull null
                val rawAvatar = extractAvatarCandidate(pupil)
                RemotePupil(
                    id = id,
                    name = pupil.string("FullName", "Name")?.decodeHtmlEntities()?.trim().orEmpty(),
                    className = pupil.string("ClassName")?.decodeHtmlEntities()?.trim() ?: className,
                    birthday = pupil.string("Birthday", "birthday")?.toLocalDateOrNull(),
                    avatarUrl = rawAvatar?.let(::normalizeImageUrl),
                )
            }
            val teachers = buildList {
                val teacherArrays = listOf("TeacherList", "Teachers")
                teacherArrays.forEach { key ->
                    group.array(key).objects().forEach { teacher ->
                        val name = teacher.string("FullName", "Name", "TeacherFullName")
                            ?.decodeHtmlEntities()?.trim().orEmpty()
                        if (name.isBlank()) return@forEach
                        val rawAvatar = extractAvatarCandidate(teacher)
                        val role = teacher.string("Subject", "DisciplineName", "Position", "Role")
                            ?.decodeHtmlEntities()?.trim().orEmpty()
                        add(
                            ClassTeacher(
                                id = teacher.int("ID", "Id") ?: 0,
                                name = name,
                                role = role,
                                avatarUrl = rawAvatar?.let(::normalizeImageUrl),
                            ),
                        )
                    }
                }
                val headTeacher = group.string("ClassTeacherName", "ClassTeacher", "CuratorName")
                    ?.decodeHtmlEntities()?.trim()?.takeIf { it.isNotBlank() }
                if (headTeacher != null && none { it.name.equals(headTeacher, ignoreCase = true) }) {
                    add(ClassTeacher(name = headTeacher))
                }
            }
            RemotePupilGroup(
                id = group.int("ClassID", "Id") ?: 0,
                name = className,
                pupils = pupils,
                teachers = teachers,
            )
        }
    }

    /**
     * Заохочення: бали за уроки й за типами активності. Групи без записів
     * не показуємо — інакше список заповнений порожніми картками.
     */
    suspend fun rewards(pupilId: Int): RewardsSnapshot {
        val body = client.get(
            "api/PupilPoint/GetPupilPointList",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        val root = runCatching { JSONObject(body).unwrap() }.getOrNull()
            ?: return RewardsSnapshot(emptyList())

        val groups = buildList {
            val lessons = root.array("LessonPupilPointList").objects().mapNotNull { item ->
                val point = item.double("Point") ?: return@mapNotNull null
                RewardEntry(
                    title = item.string("Name").orEmpty(),
                    points = point,
                    date = item.string("Date").toLocalDateOrNull(),
                )
            }
            if (lessons.isNotEmpty()) {
                add(RewardGroup(name = "", entries = lessons))
            }

            root.array("TypePointList").objects().forEach { type ->
                val name = type.string("Name").orEmpty()
                val entries = type.array("TypePupilPointList").objects().mapNotNull { item ->
                    val point = item.double("Point") ?: return@mapNotNull null
                    RewardEntry(
                        title = name,
                        points = point,
                        date = item.string("Date").toLocalDateOrNull(),
                        author = item.string("UserFullName").orEmpty(),
                        comment = item.string("Comment").stripHtml(),
                    )
                }
                if (entries.isNotEmpty()) {
                    add(RewardGroup(name = name, entries = entries))
                }
            }
        }

        return RewardsSnapshot(groups)
    }

    /** Повідомлення класної стіни. Потрібен ID класу з `GetAllByUser`. */
    suspend fun classMessages(classId: Int): List<ClassMessage> {
        if (classId <= 0) return emptyList()

        val body = client.get(
            "api/ClassMessage/GetClassMessages",
            mapOf("classID" to classId.toString()),
        ).orEmpty()

        val root = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return emptyList()
        return root.array("Messages").objects().mapNotNull { item ->
            val id = item.int("ID", "Id") ?: return@mapNotNull null
            val message = item.string("Message").stripHtml()
            if (message.isBlank()) return@mapNotNull null

            ClassMessage(
                id = id,
                header = item.string("Header").orEmpty().trim(),
                message = message,
                sender = item.string("Sender", "SenderName").orEmpty().trim(),
                created = item.string("CreatedDate", "Date").toLocalDateOrNull(),
                isLesson = item.bool("IsLesson") == true,
                reactions = item.array("Reactions").objects().mapNotNull { reaction ->
                    val name = reaction.string("ReactionName") ?: return@mapNotNull null
                    ClassReaction(
                        name = name,
                        count = reaction.array("SelectedUsers")?.length() ?: 0,
                    )
                },
                attachments = item.array("Photos")?.length().orZero() +
                    (item.array("Videos")?.length() ?: 0) +
                    (item.array("Files")?.length() ?: 0),
            )
        }.sortedByDescending { it.created ?: LocalDate.MIN }
    }

    /** Останні оголошення школи. `getLast` — скільки записів просити. */
    suspend fun news(limit: Int): List<NewsItem> {
        val body = client.get(
            "api/News/GetNewsList",
            mapOf("getLast" to limit.toString()),
        ).orEmpty()

        return parseObjectList(body).mapNotNull { item ->
            val id = item.int("Id", "ID") ?: return@mapNotNull null
            val title = item.string("Title").orEmpty().trim()
            val rawHtml = item.string("MessageHtml")?.takeIf { it.isNotBlank() }
                ?: item.string("Message").orEmpty()
            val message = rawHtml.htmlToStructuredText()
            if (title.isBlank() && message.isBlank()) return@mapNotNull null

            val imageUrls = buildList {
                addAll(extractImageUrlsFromHtml(rawHtml))
                listOf(
                    "ImageUrl", "PhotoUrl", "Image", "Photo",
                    "Picture", "Thumbnail", "PreviewImage", "MainImage", "CoverUrl", "FileUrl",
                    "FilePath", "ImagePath", "PhotoPath", "Img", "ImgUrl",
                    "ThumbnailUrl", "ThumbUrl", "Logo", "Banner",
                ).forEach { key ->
                    item.string(key)?.takeIf { it.isNotBlank() }?.let(::add)
                }
                listOf("Photos", "Images", "Files", "Attachments", "FileList", "PhotoList", "ImageList", "Media")
                    .forEach { arrayKey ->
                        val arr = item.array(arrayKey) ?: return@forEach
                        val isStrictImageArray = arrayKey.contains("Photo", ignoreCase = true) ||
                            arrayKey.contains("Image", ignoreCase = true)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i)
                            if (obj != null) {
                                extractImageFromAttachment(obj, isStrictImageArray)?.let(::add)
                            } else {
                                arr.optString(i)
                                    .takeIf { it.isNotBlank() && it != "null" }
                                    ?.takeIf { isStrictImageArray || looksLikeImagePath(it) }
                                    ?.let(::add)
                            }
                        }
                    }
            }.map { normalizeImageUrl(it) }.distinct()

            NewsItem(
                id = id,
                title = title.ifBlank { message.take(80) },
                message = message,
                author = item.string("AuthorName").orEmpty(),
                published = item.string("CreatedDate", "CreatedDateString").toLocalDateOrNull(),
                isNew = item.bool("IsNew") == true,
                imageUrls = imageUrls,
            )
        }
    }

    private fun extractAvatarCandidate(obj: JSONObject): String? {
        obj.obj(
            "Photo", "Avatar", "Image", "Picture",
            "UserPhoto", "AvatarFile", "PhotoFile",
        )?.let { nested ->
            extractImageFromAttachment(nested, isStrictImageArray = true)?.let { return it }
        }

        val explicit = obj.string(
            "AvatarUrl", "Avatar", "PhotoUrl", "Photo",
            "ImageUrl", "Image", "UserAvatar", "Picture",
            "PhotoPath", "AvatarPath", "StorageURL", "PreviewStorageURL",
        )?.takeIf { it.isNotBlank() }
        if (explicit != null) return explicit

        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lower = key.lowercase(Locale.ROOT)
            if (lower.contains("avatar") || lower.contains("photo") || lower.contains("image") || lower.contains("pic")) {
                when (val raw = obj.opt(key)) {
                    is JSONObject -> extractImageFromAttachment(raw, isStrictImageArray = true)?.let { return it }
                    is String -> {
                        val value = raw.trim()
                        if (value.isNotBlank() && value != "null" && (value.contains("/") || value.startsWith("data:") || value.length > 32)) {
                            return value
                        }
                    }
                }
            }
        }
        return null
    }

    private fun extractImageFromAttachment(obj: JSONObject, isStrictImageArray: Boolean): String? {
        val explicit = obj.string(
            "StorageURL", "PreviewStorageURL", "StorageUrl", "PreviewStorageUrl",
            "Url", "Path", "FilePath", "ImagePath", "PhotoPath",
            "Link", "FileUrl", "PhotoUrl", "ImageUrl",
            "ThumbnailUrl", "ThumbUrl", "PreviewUrl", "DownloadUrl",
            "Src", "Source", "OriginalUrl", "MediumUrl", "LargeUrl",
        )?.takeIf { it.isNotBlank() }
        if (explicit != null && (isStrictImageArray || looksLikeImagePath(explicit))) {
            return explicit
        }

        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.equals("id", ignoreCase = true) ||
                key.equals("name", ignoreCase = true) ||
                key.equals("fileName", ignoreCase = true)
            ) {
                continue
            }
            val value = (obj.opt(key) as? String)?.trim() ?: continue
            if (value.isNotBlank() && value != "null" && (looksLikeImagePath(value) || (isStrictImageArray && (value.startsWith("http") || value.startsWith("/"))))) {
                return value
            }
        }
        return null
    }

    private fun looksLikeImagePath(value: String): Boolean {
        val lower = value.lowercase(Locale.ROOT).substringBefore('?')
        return lower.startsWith("data:image/") ||
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            lower.endsWith(".gif") || lower.endsWith(".bmp")
    }

    private fun normalizeImageUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("data:", ignoreCase = true) -> trimmed
            trimmed.startsWith("/9j/") -> "data:image/jpeg;base64,$trimmed"
            trimmed.startsWith("iVBORw0KGgo") -> "data:image/png;base64,$trimmed"
            trimmed.startsWith("UklGR") -> "data:image/webp;base64,$trimmed"
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "${ApiClient.BASE_URL}$trimmed"
            else -> "${ApiClient.BASE_URL}/$trimmed"
        }
    }

    /** Уроки одного дня: тема, кабінет, вчитель, домашнє завдання, оцінки й відвідуваність. */
    suspend fun daybook(pupilId: Int, date: LocalDate): List<Lesson> {
        val body = client.postParams(
            "api/PupilDaybook/GetPupilDaybook",
            mapOf(
                "pupilID" to pupilId.toString(),
                "dateString" to date.format(ApiDateFormat),
            ),
        ).orEmpty()

        return withContext(Dispatchers.Default) {
            val root = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return@withContext emptyList()

            // GetPupilDaybook може повертати уроки навесь тиждень незалежно від dateString.
            // Підтримуємо дві структури відповіді:
            // 1) Плоский список: { "DaybookLessonList": [ { "Day": ..., ... }, ... ] }
            // 2) Груповано по днях: { "days": [ { "date": "...", "lessons": [...] } ] }
            // У випадку 2 дату дня прокидаємо в кожен урок під час flatMap.
            val lessonObjects = buildList<JSONObject>() {
                root.array("DaybookLessonList")?.let { addAll(it.objects()) }
                root.array("days")?.objects()?.forEach { dayObj ->
                    val dayDate = dayObj.string("Day", "Date", "day")?.toLocalDateKyivOrNull()
                    dayObj.array("lessons", "LessonList")?.objects()?.forEach { lesson ->
                        // Якщо в уроці свого поля дати немає — беремо дату батьківського дня.
                        if (lesson.string("Day", "LessonDate", "DayDate") == null && dayDate != null) {
                            lesson.put("Day", dayDate.toString())
                        }
                        add(lesson)
                    }
                }
            }

            return@withContext lessonObjects.mapNotNull { lesson ->
                // Виключаємо неурокові записи (дні народження, свята тощо) — у них немає
                // реального предмета і, як правило, LessonID = 0.
                val subject = lesson.string("DisciplineName")?.decodeHtmlEntities()?.trim().orEmpty()
                if (subject.isBlank()) return@mapNotNull null
                val lessonId = lesson.int("LessonID") ?: 0
                if (lessonId <= 0) return@mapNotNull null

                // Дата уроку лише своя, реальна з API (у Europe/Kyiv, якщо пришла UTC ISO).
                // Жодного фолбеку на selectedDate / LocalDate.now() — якщо не розпарсилося,
                // запис відкидається, а не прив'язується до чужого дня.
                val lessonDate = lesson.string("Day", "LessonDate", "DayDate")?.toLocalDateKyivOrNull()
                    ?: return@mapNotNull null
                if (lessonDate != date) return@mapNotNull null

                // Доменне правило: `Homework` цього уроку задано НА НАСТУПНИЙ урок
                // цього ж предмета. «На цей урок» обчислюється з попереднього
                // уроку (`LastHomeworks` тут не використовуємо — він неповний).
                val homeworkAssigned = lesson.obj("Homework")
                    ?.string("Homework")
                    ?.takeIf { it.isNotBlank() }

                val marks = lesson.array("Marks")?.objects().orEmpty()
                val firstWithMark = marks.firstOrNull { !it.string("Mark").isNullOrBlank() }
                val grade = firstWithMark?.string("Mark")?.takeIf { it.isNotBlank() }
                val gradeType = firstWithMark?.string("MarkTypeName")?.takeIf { it.isNotBlank() }
                val gradeDateStr = firstWithMark?.string("Day")
                val gradeDate = gradeDateStr?.toLocalDateOrNull()
                val isPresent = lesson.bool("IsPresent")
                val lessonComment = lesson.string(
                    "Comment",
                    "Remark",
                    "Note",
                    "Notes",
                    "TeacherComment",
                    "LessonComment",
                )?.stripHtml()?.takeIf { it.isNotBlank() }
                val markComments = marks.mapNotNull {
                    it.string("Comment", "Remark", "Note")?.stripHtml()?.takeIf { c -> c.isNotBlank() }
                }
                val remark = (listOfNotNull(lessonComment) + markComments)
                    .distinct()
                    .joinToString("\n")
                    .takeIf { it.isNotBlank() }

                Lesson(
                    id = lessonId,
                    number = -1, // тимчасові, реальний порядковий номер задамо нижче після сортування
                    timeStart = lesson.string("StartTime").toTimeOrEmpty(),
                    timeEnd = lesson.string("EndTime").toTimeOrEmpty(),
                    subject = subject,
                    room = lesson.string("ClassroomName")?.decodeHtmlEntities()?.trim().orEmpty(),
                    teacher = lesson.string("TeacherFullName")?.decodeHtmlEntities()?.trim().orEmpty(),
                    topic = lesson.string("Topic")?.decodeHtmlEntities()?.trim().orEmpty(),
                    date = lessonDate,
                    homework = homeworkAssigned,
                    grade = grade,
                    gradeType = gradeType,
                    gradeDate = gradeDate,
                    isPresent = isPresent,
                    isCancelled = lesson.bool("IsCanceled") == true,
                    remark = remark,
                )
            }
                // Прибираємо дублікати за (id, date, timeStart) і сортуємо за часом початку,
                // щоб картка й номер відповідали реальному слоту дня, а не індексу тижня.
                .distinctBy { it.id to it.date to it.timeStart }
                .sortedBy { it.timeStart }
                .mapIndexed { index, lesson -> lesson.copy(number = index + 1) }
        }
    }

    /**
     * Парсить дату уроку з урахуванням поясу Europe/Kyiv.
     * Прості дати (`yyyy-MM-dd`) повертаються як є. Якщо в рядку є зсув/час (UTC ISO),
     * час переводиться в Київ перед витяганням дати, інакше урок може потрапити на попередній/наступний день.
     * Відсутній або нерозпізнаваний рядок — null (без фолбеків на інший день).
     */
    private fun String?.toLocalDateKyivOrNull(): LocalDate? {
        val text = this?.trim().orEmpty()
        if (text.isBlank()) return null
        val kyiv = ZoneId.of("Europe/Kyiv")
        return parseKyivDate(text, kyiv)
    }

    private fun parseKyivDate(text: String, kyiv: ZoneId): LocalDate? =
        runCatching { LocalDate.parse(text.take(10)) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).atZoneSameInstant(kyiv).toLocalDate() }.getOrNull()
            ?: runCatching { Instant.parse(text).atZone(kyiv).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDateTime.parse(text.take(19)).atZone(kyiv).toLocalDate() }.getOrNull()
            ?: Regex("""/Date\((-?\d+)""")
                .find(text)
                ?.groupValues
                ?.getOrNull(1)
                ?.toLongOrNull()
                ?.let { millis -> Instant.ofEpochMilli(millis).atZone(kyiv).toLocalDate() }

    /**
     * Оцінки: `GetPupilProgress` віддає семестри й по кожному предмету середній
     * бал, пропуски та список оцінок. Один запит — весь щоденник.
     */
    suspend fun progress(pupilId: Int): DiarySnapshot {
        val body = client.get(
            "api/Diary/GetPupilProgress",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        return withContext(Dispatchers.Default) {
            val data = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return@withContext DiarySnapshot(emptyList(), null, emptyList())

            val markTypeNames = data.array("MarkTypes").objects()
                .mapNotNull { type -> type.int("ID")?.let { it to type.string("Name").orEmpty() } }
                .toMap()

            val periods = data.array("SchoolPeriodList").objects().mapNotNull { period ->
                period.int("PeriodID")?.let { StudyPeriod(id = it, name = period.string("Name").orEmpty()) }
            }

            val entries = data.array("DiaryDisciplinePeriodList").objects().mapNotNull { row ->
                val periodId = row.int("SchoolPeriodID") ?: return@mapNotNull null
                val disciplineId = row.int("DisciplineID") ?: return@mapNotNull null

                val marks = row.array("Marks").objects().mapIndexed { index, mark ->
                    val markDateStr = mark.string("Day")
                    MarkEntry(
                        id = "$disciplineId-$periodId-$index",
                        value = mark.string("Mark").orEmpty(),
                        // Тип приходить або ID-мапою (MarkTypes), або назвою в самому записі.
                        type = mark.string("MarkTypeName")?.takeIf { it.isNotBlank() }
                            ?: mark.int("MarkTypeID")?.let { markTypeNames[it] },
                        topic = mark.string("Topic"),
                        comment = mark.string("Comment"),
                        date = markDateStr?.toLocalDateOrNull(),
                    )
                }.filter { it.value.isNotBlank() }

                DisciplineDiary(
                    id = disciplineId,
                    subject = row.string("DisciplineName").orEmpty(),
                    periodId = periodId,
                    averageMark = row.string("AverageMark"),
                    missedLessons = row.array("MissedLessons").objects().size,
                    marks = marks,
                    presenceProgress = row.double("PresenceProgress"),
                    presence = row.string("Presence"),
                )
            }

            return@withContext DiarySnapshot(
                periods = periods,
                // `SchooldPeriodID` — семестр, який школа вважає поточним; інакше перший.
                currentPeriodId = data.int("SchooldPeriodID")
                    ?.takeIf { id -> periods.any { it.id == id } }
                    ?: periods.firstOrNull()?.id,
                entries = entries,
                hideAverage = data.bool("HideAverageMarkForParentsAndPupils") == true,
                isAccumulating = data.bool("IsAccumulating") == true,
            )
        }
    }

    /**
     * Відвідуваність: `api/PupilPresence2/GetPupilPresenceView`.
     * Повертає дні за весь період — з присутністю, причиною пропуску й
     * коментарем. Семестри приходять окремо, з датами.
     */
    suspend fun attendance(pupilId: Int): AttendanceSnapshot {
        val body = client.get(
            "api/PupilPresence2/GetPupilPresenceView",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        val data = runCatching { JSONObject(body).unwrap() }.getOrNull()
            ?: return AttendanceSnapshot()

        val periods = data.array("SchoolPeriodList").objects().mapNotNull { period ->
            val id = period.int("PeriodID") ?: return@mapNotNull null
            PeriodRange(
                id = id,
                name = period.string("Name").orEmpty(),
                start = period.string("StartDate").toLocalDateOrNull(),
                end = period.string("EndDate").toLocalDateOrNull(),
            )
        }

        val days = data.array("PupilPresenceList").objects().mapNotNull { item ->
            val date = item.string("Day").toLocalDateOrNull() ?: return@mapNotNull null
            AttendanceDay(
                date = date,
                isPresent = item.bool("IsPresent") == true,
                absenceType = item.string("AbsenceTypeName")?.takeIf { it.isNotBlank() },
                comment = item.string("Comment")?.takeIf { it.isNotBlank() },
                isOnline = item.bool("IsOnline") == true,
                attendanceTimes = item.array("AttendanceTimes").strings(),
            )
        }.sortedByDescending { it.date }

        return AttendanceSnapshot(periods = periods, days = days)
    }

    /**
     * Табелі й свідоцтва: `api/PupilReport/GetPupilReportList`.
     * Це не файли, а записи школи: табель за період, довідки, зауваження.
     */
    suspend fun reports(pupilId: Int): ReportsSnapshot {
        val body = client.postParams(
            "api/PupilReport/GetPupilReportList",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        val data = runCatching { JSONObject(body).unwrap() }.getOrNull()
            ?: return ReportsSnapshot()

        val periods = data.array("SchoolPeriodList").objects().mapNotNull { period ->
            val id = period.int("PeriodID") ?: return@mapNotNull null
            PeriodRange(
                id = id,
                name = period.string("Name").orEmpty(),
                start = period.string("StartDate").toLocalDateOrNull(),
                end = period.string("EndDate").toLocalDateOrNull(),
            )
        }

        val reportTypes = data.array("ReportTypeList").objects().mapNotNull { type ->
            val id = type.int("ID") ?: return@mapNotNull null
            ReportTypeOption(id = id, name = type.string("Name").orEmpty())
        }

        val reports = data.array("PupilReportList").objects().mapNotNull { item ->
            val id = item.int("ID") ?: return@mapNotNull null
            SchoolReport(
                id = id,
                date = item.string("Day").toLocalDateOrNull(),
                reportTypeId = item.int("ReportTypeID") ?: 0,
                typeName = item.string("ReportTypeName").orEmpty(),
                additionalData = item.string("AdditionalData")?.takeIf { it.isNotBlank() },
                author = item.string("UserFullName").orEmpty(),
                message = item.string("Message").orEmpty(),
                severity = item.int("Severity") ?: 0,
                attachments = item.array("FileList").objects().size,
            )
        }.sortedByDescending { it.date }

        return ReportsSnapshot(
            periods = periods,
            reportTypes = reportTypes,
            reports = reports,
        )
    }

    /**
     * Архів табелів і свідоцтв: `api/PupilReport/GetPupilEvaluationList`.
     * Один запит повертає табелі за семестри й роки (TimesheetList /
     * TimesheetYearList), свідоцтва (ProgressCertificateList) і відомості
     * досягнень (ReportList / ReportYearList, з оцінками за кожен тип —
     * I семестр, II семестр, річна).
     */
    suspend fun evaluations(pupilId: Int): EvaluationSnapshot {
        val body = client.postParams(
            "api/PupilReport/GetPupilEvaluationList",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        return withContext(Dispatchers.Default) {
            val data = runCatching { JSONObject(body).unwrap() }.getOrNull()
                ?: return@withContext EvaluationSnapshot()

            val documents = buildList<EvaluationDocument?> {
                // Табелі за семестри: одна колонка оцінок на предмет.
                data.array("TimesheetList").objects().forEach { item ->
                    val id = item.int("ReportID") ?: return@forEach
                    add(
                        EvaluationDocument(
                            id = id,
                            name = item.string("Name").orEmpty(),
                            kind = EvaluationKind.Timesheet,
                            isSigned = item.bool("IsSigned") == true,
                            date = item.string("Date").toLocalDateOrNull(),
                            columns = listOf(EvaluationColumn(typeId = 0, name = "Оцінка")),
                            rows = item.array("PupilTimesheetList").objects().mapNotNull { row ->
                                val disciplineId = row.int("DisciplineID") ?: return@mapNotNull null
                                EvaluationRow(
                                    disciplineId = disciplineId,
                                    subject = row.string("DisciplineName").orEmpty(),
                                    values = mapOf(
                                        0 to (row.string("MarkString")?.takeIf { it.isNotBlank() }
                                            ?: row.double("Mark")?.let { formatEvaluationMark(it) }
                                            ?: ""),
                                    ),
                                )
                            }.sortedBy { it.subject.lowercase() },
                        ),
                    )
                }

                // Річні табелі: та сама структура, один підсумковий бал на предмет.
                data.array("TimesheetYearList").objects().forEach { item ->
                    val id = item.int("ReportID") ?: return@forEach
                    add(
                        EvaluationDocument(
                            id = id,
                            name = item.string("Name").orEmpty(),
                            kind = EvaluationKind.TimesheetYear,
                            isSigned = item.bool("IsSigned") == true,
                            date = item.string("Date").toLocalDateOrNull(),
                            columns = listOf(EvaluationColumn(typeId = 0, name = "Оцінка")),
                            rows = item.array("PupilTimesheetList").objects().mapNotNull { row ->
                                val disciplineId = row.int("DisciplineID") ?: return@mapNotNull null
                                EvaluationRow(
                                    disciplineId = disciplineId,
                                    subject = row.string("DisciplineName").orEmpty(),
                                    values = mapOf(
                                        0 to (row.string("MarkString")?.takeIf { it.isNotBlank() }
                                            ?: row.double("Mark")?.let { formatEvaluationMark(it) }
                                            ?: ""),
                                    ),
                                )
                            }.sortedBy { it.subject.lowercase() },
                        ),
                    )
                }

                // Відомості досягнень: оцінки на предмет за кожен тип (I сем, II сем, річна).
                val typeNames = data.array("EvaluationTypeList").objects()
                    .mapNotNull { type -> type.int("ID")?.let { it to type.string("Name").orEmpty() } }
                    .toMap()
                val disciplineNames = data.array("DisciplineList").objects()
                    .mapNotNull { row -> row.int("ID")?.let { it to row.string("Name").orEmpty() } }
                    .toMap()

                data.array("ReportList").objects().forEach { item ->
                    evaluationReport(item, EvaluationKind.Evaluation, typeNames, disciplineNames)
                }
                data.array("ReportYearList").objects().forEach { item ->
                    evaluationReport(item, EvaluationKind.EvaluationYear, typeNames, disciplineNames)
                }

                // Свідоцтва: лише назва й статус підпису, оцінок у записі немає.
                data.array("ProgressCertificateList").objects().forEach { item ->
                    val id = item.int("ID") ?: return@forEach
                    add(
                        EvaluationDocument(
                            id = id,
                            name = item.string("Name").orEmpty(),
                            kind = EvaluationKind.Certificate,
                            isSigned = item.bool("IsSigned") == true,
                        ),
                    )
                }
            }.filterNotNull()

            EvaluationSnapshot(documents = documents)
        }
    }

    /** Відомість досягнень: групуємо оцінки учня за предметом і типом. */
    private fun evaluationReport(
        item: JSONObject,
        kind: EvaluationKind,
        typeNames: Map<Int, String>,
        disciplineNames: Map<Int, String>,
    ): EvaluationDocument? {
        val id = item.int("ReportID") ?: return null

        val usedTypes = item.array("PupilEvaluationList").objects()
            .mapNotNull { it.int("EvaluationTypeID") }
            .toSortedSet()
        val columns = usedTypes.map { typeId ->
            EvaluationColumn(typeId = typeId, name = typeNames[typeId] ?: "Оцінка")
        }

        val comments = item.array("ReportDisciplineList").objects()
            .mapNotNull { row -> row.int("DisciplineID")?.let { it to row.string("Comment").orEmpty() } }
            .toMap()

        val rows = item.array("PupilEvaluationList").objects()
            .mapNotNull { mark ->
                val disciplineId = mark.int("DisciplineID") ?: return@mapNotNull null
                Triple(
                    disciplineId,
                    mark.int("EvaluationTypeID") ?: 0,
                    mark.string("Name").orEmpty(),
                )
            }
            .groupBy { it.first }
            .map { (disciplineId, entries) ->
                EvaluationRow(
                    disciplineId = disciplineId,
                    subject = disciplineNames[disciplineId].orEmpty(),
                    values = entries.associate { it.second to it.third },
                    comment = comments[disciplineId]?.takeIf { it.isNotBlank() },
                )
            }
            .sortedBy { it.subject.lowercase() }

        return EvaluationDocument(
            id = id,
            name = item.string("Name").orEmpty(),
            kind = kind,
            isSigned = item.bool("IsSigned") == true,
            columns = columns,
            rows = rows,
        )
    }

    /** «8,0» → «8», «10,5» лишається «10,5» — так оцінки виглядають у табелі. */
    private fun formatEvaluationMark(mark: Double): String {
        val rounded = kotlin.math.round(mark).toInt()
        return if (kotlin.math.abs(mark - rounded) < 0.05) rounded.toString() else {
            String.format(java.util.Locale.forLanguageTag("uk"), "%.1f", mark)
        }
    }

    /**
     * Події календаря: `api/Calendar/GetPupilCalendarList`.
     * Повертає зустрічі, новини й дні народження в календарі дитини.
     */
    suspend fun calendarEvents(pupilId: Int): List<CalendarEvent> {
        val body = client.postParams(
            "api/Calendar/GetPupilCalendarList",
            mapOf("pupilID" to pupilId.toString()),
        ).orEmpty()

        val data = runCatching { JSONObject(body).unwrap() }.getOrNull()
            ?: return emptyList()

        return data.array("CalendarList").objects().mapNotNull { item ->
            val id = item.int("CalendarID", "ID") ?: return@mapNotNull null
            val name = item.string("Name").orEmpty()
            if (name.isBlank()) return@mapNotNull null

            CalendarEvent(
                id = id,
                name = name,
                date = item.string("Day").toLocalDateOrNull(),
                time = item.string("MeetingTime")?.takeIf { it.isNotBlank() },
                notes = item.string("Notes")?.takeIf { it.isNotBlank() },
                type = item.int("Type").toCalendarEventType(),
                meetingName = item.string("MeetingName")?.takeIf { it.isNotBlank() },
                hasVideoConference = !item.string("VideoConferenceLink").isNullOrBlank(),
            )
        }.sortedBy { it.date }
    }

    /**
     * Список чатів: `api/ChatMessage/GetChatList`.
     * Повертає `ChatListModel{ChatModels, Groups}` — по одному запису на
     * діалог: назва, останнє повідомлення, час і кількість непрочитаних.
     */
    suspend fun chatList(): List<ChatSummary> {
        val body = client.get("api/ChatMessage/GetChatList").orEmpty()
        val data = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return emptyList()

        return data.array("ChatModels").objects().mapNotNull { item ->
            val id = item.int("ChatID") ?: return@mapNotNull null
            val name = item.string("ChatName")?.takeIf { it.isNotBlank() }
                ?: item.string("UserFullName").orEmpty()
            if (name.isBlank()) return@mapNotNull null

            val users = item.array("Users").objects().size
            ChatSummary(
                id = id,
                name = name,
                lastMessage = item.string("Message")?.stripHtml().orEmpty(),
                created = item.string("CreatedDate").toLocalDateTimeOrNull(),
                unreadCount = item.int("UnreadCount") ?: 0,
                isGroup = item.int("ChatGroupID") != null || users > 1,
                participants = users.coerceAtLeast(1),
            )
        }.sortedByDescending { it.created }
    }

    /** Повідомлення діалогу: `api/ChatMessage/GetChatMessages`. */
    suspend fun chatMessages(chatId: Int): List<ChatMessage> {
        val body = client.get(
            "api/ChatMessage/GetChatMessages",
            mapOf("selectedChatID" to chatId.toString()),
        ).orEmpty()

        return parseObjectList(body).mapNotNull { item ->
            val id = item.int("ID") ?: return@mapNotNull null
            val reply = item.obj("ReplyMessage")
            ChatMessage(
                id = id,
                author = item.string("UserFullName").orEmpty(),
                text = item.string("Message")?.stripHtml().orEmpty(),
                created = item.string("CreatedDate").toLocalDateTimeOrNull(),
                isReceived = item.bool("IsReceived") != false,
                isRemoved = item.bool("IsRemoved") == true,
                isPinned = item.bool("IsPinned") == true,
                attachments = item.array("Files").objects().size,
                isVoice = item.bool("IsVoiceMessage") == true,
                replyText = reply?.string("Message"),
                replyAuthor = reply?.string("UserFrom"),
            )
        }.sortedBy { it.created }
    }

    /**
     * Надсилання повідомлення: `api/ChatMessage/SendChatMessage`.
     * Сервер відповідає ID створеного повідомлення.
     */
    suspend fun sendChatMessage(chatId: Int, text: String, replyToId: Int? = null): Int {
        val payload = JSONObject()
            .put("Message", text)
            .put("ChatID", chatId)
        if (replyToId != null) payload.put("ReplyMessageID", replyToId)

        val response = client.post("api/ChatMessage/SendChatMessage", payload).orEmpty()
        val parsed = runCatching { JSONObject(response) }.getOrNull()
        // Сервер повертає ExchangeResult<int> — створений ID у полі «Content»,
        // а не «Result» (також приймаємо початковий варіант на жаль непрямий).
        return parsed?.int("Content") ?: parsed?.int("Result") ?: response.trim().toIntOrNull() ?: 0
    }

    /**
     * Зміна даних облікового запису: `api/User/UpdateUser`.
     * Сервер очікує UserUpdateModel з прапорами, що poli по якому полі оновлюється.
     */
    suspend fun updateUser(
        userId: String,
        email: String? = null,
        password: String? = null,
    ): Boolean {
        val payload = JSONObject()
            .put("ID", userId)
            .put("EmailChanged", email != null)
            .put("Email", email.orEmpty())
            .put("PasswordChanged", password != null)
            .put("Password", password.orEmpty())
        val response = client.post("api/User/UpdateUser", payload).orEmpty()
        return runCatching { JSONObject(response).bool("Result") == true }.getOrDefault(false)
    }

    /**
     * Підключення дитини за кодом: `api/User/ConnectUser`.
     * Повертає true, якщо дитину знайдено і додано.
     */
    suspend fun connectUser(code: String): Boolean {
        val response = client.get(
            "api/User/ConnectUser",
            mapOf("code" to code),
        ).orEmpty()
        return runCatching { JSONObject(response).bool("Result") == true }.getOrDefault(false)
    }

    /**
     * Підключені користувачі (дитини): `api/User/GetConnectUsers`.
     */
    suspend fun connectUsers(): List<RemotePupil> {
        val body = client.get("api/User/GetConnectUsers").orEmpty()
        val data = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return emptyList()
        return data.array("ConnectUsers").objects().mapNotNull { item ->
            val id = item.int("UserID") ?: return@mapNotNull null
            RemotePupil(
                id = id,
                name = item.string("Name").orEmpty(),
                className = item.string("ClassName", "Class", "SchoolName").orEmpty(),
            )
        }
    }

    /**
     * Сповіщення батьків: `api/Parent/GetParentNotifications`.
     */
    suspend fun parentNotifications(): List<String> {
        val body = client.get("api/Parent/GetParentNotifications").orEmpty()
        val data = runCatching { JSONObject(body).unwrap() }.getOrNull() ?: return emptyList()
        return data.array("Notifications").objects().mapNotNull { item ->
            item.string("Message")?.takeIf { it.isNotBlank() }
        }
    }

    /**
     * Домашні завдання на тиждень. Читаємо не лише сам тиждень, а й 14 днів
     * до нього: «здати на урок» — це завдання, видане на попередньому уроці
     * того самого предмета, тож без погляду в минуле картка була б порожня.
     */
    suspend fun homework(
        pupilId: Int,
        weekStart: LocalDate,
        loadDay: suspend (LocalDate) -> List<Lesson> = { date -> daybook(pupilId, date) },
    ): List<HomeworkItem> = coroutineScope {
        val lookbackStart = weekStart.minusDays(HOMEWORK_LOOKBACK_DAYS)
        val dates = (0..(HOMEWORK_LOOKBACK_DAYS + 6)).map { lookbackStart.plusDays(it.toLong()) }
        val lessonsByDate = dates
            .map { date ->
                async { date to runCatching { loadDay(date) }.getOrDefault(emptyList()) }
            }
            .awaitAll()

        // Усі уроки вікна, згруповані за нормалізованою назвою предмета.
        val window = lessonsByDate.flatMap { (date, lessons) -> lessons.map { date to it } }
        val bySubject = window.groupBy { (_, lesson) -> normalizeSubject(lesson.subject) }

        window.mapNotNull { (date, lesson) ->
            // Предмет поза цільовим тижнем лише допомагає знайти «попередній» урок.
            if (date.isBefore(weekStart)) return@mapNotNull null
            val history = bySubject[normalizeSubject(lesson.subject)].orEmpty()
            val previous = history
                .filter { (prevDate, prevLesson) ->
                    prevDate.isBefore(date) || (prevDate == date && prevLesson.timeStart < lesson.timeStart)
                }
                .maxWithOrNull(compareBy({ it.first }, { it.second.timeStart }))
                ?.second
            val task = previous?.homework?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            HomeworkItem(
                id = "${lesson.id}-$date",
                subject = lesson.subject,
                task = task,
                dueDate = date,
                teacher = lesson.teacher,
            )
        }.distinctBy { Triple(it.subject, it.task, it.dueDate) }
    }

    /** Назви предметів можуть відрізнятися регістром/пробілами між днями. */
    private fun normalizeSubject(subject: String): String =
        subject.trim().lowercase(Locale.ROOT).replace("\\s+".toRegex(), " ")

    companion object {
        private const val APP_ID = 1
        private const val HOMEWORK_LOOKBACK_DAYS = 14L
        private val ApiDateFormat = DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US)
    }
}

data class RemoteUser(
    val id: String,
    val name: String,
    val email: String,
    val type: String,
    val code: String?,
)

/** Група з `GetAllByUser`: клас і його учні. */
internal data class RemotePupilGroup(
    val id: Int,
    val name: String,
    val pupils: List<RemotePupil>,
    val teachers: List<ClassTeacher> = emptyList(),
)

/** `CalendarType`: 1 — день народження, 2 — новина, 3 — своя зустріч, 4 — зустріч. */
private fun Int?.toCalendarEventType(): CalendarEventType = when (this) {
    1 -> CalendarEventType.Birthday
    2 -> CalendarEventType.News
    3 -> CalendarEventType.OwnMeeting
    4 -> CalendarEventType.Meeting
    else -> CalendarEventType.Other
}

/** .NET віддає `TimeSpan` як "08:30:00" (інколи з днями), беремо години й хвилини. */
internal fun String?.toTimeOrEmpty(): String {
    if (this.isNullOrBlank()) return ""
    val match = TIME_PATTERN.find(this) ?: return ""
    val hours = match.groupValues[1].toIntOrNull() ?: return ""
    val minutes = match.groupValues[2].toIntOrNull() ?: return ""
    return LocalTime.of(hours % 24, minutes).format(TimeFormat)
}

private val TIME_PATTERN = Regex("(\\d{1,2}):(\\d{2})")
private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm")

private val TEACHER_NAME_REGEX = Regex(
    "<strong>\\s*<span>(.*?)</span>\\s*</strong>",
    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
)
private val TEACHER_STRONG_REGEX = Regex(
    "<strong>(.*?)</strong>",
    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
)
private val TEACHER_ROLE_REGEX = Regex(
    "<small[^>]*>(.*?)</small>",
    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
)
private val TEACHER_IMG_REGEX = Regex(
    "<img[^>]+src=[\"']([^\"']+)[\"']",
    setOf(RegexOption.IGNORE_CASE),
)
private val TEACHER_ID_REGEX = Regex("recipientID=(\\d+)", RegexOption.IGNORE_CASE)
