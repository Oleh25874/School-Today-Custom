package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.local.ClassroomCache
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomCourse
import com.schooltoday.app.model.ClassroomTab
import com.schooltoday.app.model.StreamPost
import com.schooltoday.app.model.StreamPostType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

@Immutable
data class ClassroomUiState(
    val courses: List<ClassroomCourse> = emptyList(),
    val streamsByCourse: Map<String, List<StreamPost>> = emptyMap(),
    val assignments: List<ClassroomAssignment> = emptyList(),
    val selectedTab: ClassroomTab = ClassroomTab.ASSIGNED,
    val isSyncingCourses: Boolean = false,
    val coursesSyncTrigger: Int = 0,
    val isSyncingStream: Boolean = false,
    val streamSyncTrigger: Int = 0,
    val isSyncingClasswork: Boolean = false,
    val classworkSyncTrigger: Int = 0,
    val isSyncingTodo: Boolean = false,
    val todoSyncTrigger: Int = 0,
    val needsLogin: Boolean = false,
    val lastSyncedAtMs: Long? = null,
    val isLoadingDetail: Boolean = false,
) {
    val visibleTodoAssignments: List<ClassroomAssignment>
        get() = assignments.filter { it.tab == selectedTab }

    fun courseById(courseId: String): ClassroomCourse? =
        courses.firstOrNull { it.id == courseId }

    fun streamForCourse(courseId: String): List<StreamPost> =
        streamsByCourse[courseId].orEmpty()

    fun assignmentsForCourse(courseId: String): List<ClassroomAssignment> {
        val course = courseById(courseId)
        val matchNames = buildSet {
            if (course != null) {
                if (course.title.isNotBlank()) add(course.title.lowercase())
                if (course.subtitle.isNotBlank()) add(course.subtitle.lowercase())
            }
        }
        return assignments.filter { item ->
            item.courseId == courseId ||
                (item.courseId.isBlank() && item.courseName.lowercase() in matchNames)
        }.distinctBy { ClassroomViewModel.normalizeAssignmentKey(it.url) }
    }
}

/**
 * ViewModel гібридного Google Classroom:
 * - Головний екран: активні курси (`ClassroomCourse`)
 * - Екран курсу: стрічка (`StreamPost`) + завдання курсу (`ClassroomAssignment`)
 * - Швидкий доступ: глобальний список завдань (To-Do)
 * - Кешування через потокобезпечний [ClassroomCache] на `Dispatchers.IO`.
 */
class ClassroomViewModel(
    container: AppContainer,
) : ViewModel() {

    private val cache = ClassroomCache(container.appContext)

    private val _state = MutableStateFlow(ClassroomUiState(isSyncingCourses = true))
    val state: StateFlow<ClassroomUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = cache.load()
            if (cached != null) {
                val cleanedAssignments = cached.assignments.map {
                    it.copy(
                        title = cleanTitle(it.title),
                        courseId = it.courseId.ifBlank { extractCourseIdFromUrl(it.url) },
                    )
                }
                _state.update {
                    it.copy(
                        courses = cached.courses,
                        streamsByCourse = cached.streamsByCourse,
                        assignments = cleanedAssignments,
                        lastSyncedAtMs = cached.savedAtMs,
                    )
                }
            }
        }
    }

    fun refresh() {
        refreshCourses()
    }

    fun refreshCourses() {
        _state.update {
            it.copy(
                isSyncingCourses = true,
                needsLogin = false,
                coursesSyncTrigger = it.coursesSyncTrigger + 1,
            )
        }
    }

    fun refreshCourseStream() {
        _state.update {
            it.copy(
                isSyncingStream = true,
                needsLogin = false,
                streamSyncTrigger = it.streamSyncTrigger + 1,
            )
        }
    }

    fun refreshCourseClasswork() {
        _state.update {
            it.copy(
                isSyncingClasswork = true,
                needsLogin = false,
                classworkSyncTrigger = it.classworkSyncTrigger + 1,
            )
        }
    }

    fun selectTodoTab(tab: ClassroomTab) {
        _state.update {
            it.copy(
                selectedTab = tab,
                isSyncingTodo = true,
                needsLogin = false,
                todoSyncTrigger = it.todoSyncTrigger + 1,
            )
        }
    }

    fun refreshTodo() {
        _state.update {
            it.copy(
                isSyncingTodo = true,
                needsLogin = false,
                todoSyncTrigger = it.todoSyncTrigger + 1,
            )
        }
    }

    fun onLoginRequired() {
        _state.update {
            it.copy(
                isSyncingCourses = false,
                isSyncingStream = false,
                isSyncingClasswork = false,
                isSyncingTodo = false,
                needsLogin = true,
            )
        }
    }

    fun onCoursesTimeout() {
        _state.update { it.copy(isSyncingCourses = false) }
    }

    fun onStreamTimeout() {
        _state.update { it.copy(isSyncingStream = false) }
    }

    fun onClassworkTimeout() {
        _state.update { it.copy(isSyncingClasswork = false) }
    }

    fun onTodoTimeout() {
        _state.update { it.copy(isSyncingTodo = false) }
    }

    fun onCoursesExtracted(rawJson: String) {
        viewModelScope.launch {
            val parsed = parseCoursesJson(rawJson)
            if (parsed.isEmpty()) {
                _state.update { it.copy(isSyncingCourses = false) }
                return@launch
            }
            val prevById = _state.value.courses.associateBy { it.id }
            val merged = parsed.map { course ->
                val prev = prevById[course.id]
                if (prev != null && prev.meetUrl.isNotBlank() && course.meetUrl.isBlank()) {
                    course.copy(meetUrl = prev.meetUrl)
                } else {
                    course
                }
            }
            val currentState = _state.value
            cache.save(
                courses = merged,
                streamsByCourse = currentState.streamsByCourse,
                assignments = currentState.assignments,
            )
            _state.update {
                it.copy(
                    courses = merged,
                    isSyncingCourses = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun onCourseStreamExtracted(courseId: String, rawJson: String) {
        viewModelScope.launch {
            val (meetUrl, posts) = parseCourseStreamJson(courseId, rawJson)
            val current = _state.value
            val updatedCourses = if (meetUrl.isNotBlank()) {
                current.courses.map { c ->
                    if (c.id == courseId) c.copy(meetUrl = meetUrl) else c
                }
            } else {
                current.courses
            }
            val updatedStreams = current.streamsByCourse.toMutableMap().apply {
                if (posts.isNotEmpty() || !containsKey(courseId)) {
                    put(courseId, posts)
                }
            }
            val courseTitle = updatedCourses.firstOrNull { it.id == courseId }?.title.orEmpty()
            val updatedAssignments = mergeAssignmentsFromStream(
                existing = current.assignments,
                courseId = courseId,
                courseTitle = courseTitle,
                posts = posts,
            )
            cache.save(
                courses = updatedCourses,
                streamsByCourse = updatedStreams,
                assignments = updatedAssignments,
            )
            _state.update {
                it.copy(
                    courses = updatedCourses,
                    streamsByCourse = updatedStreams,
                    assignments = updatedAssignments,
                    isSyncingStream = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun onCourseClassworkExtracted(courseId: String, rawJson: String) {
        viewModelScope.launch {
            val course = _state.value.courseById(courseId)
            val courseTitle = course?.title.orEmpty().ifBlank { "Google Classroom" }
            val parsed = parseCourseClassworkJson(courseId, courseTitle, rawJson)
            if (parsed.isEmpty()) {
                _state.update { it.copy(isSyncingClasswork = false) }
                return@launch
            }
            val current = _state.value
            val existingByUrl = current.assignments.associateBy { normalizeAssignmentKey(it.url) }
            val mergedFromClasswork = parsed.map { item ->
                val prev = existingByUrl[normalizeAssignmentKey(item.url)]
                if (prev != null) {
                    item.copy(
                        id = prev.id,
                        publishedDate = item.publishedDate.ifBlank { prev.publishedDate },
                        dueText = item.dueText.ifBlank { prev.dueText },
                        description = prev.description,
                        attachments = prev.attachments,
                    )
                } else {
                    item
                }
            }
            val newKeys = mergedFromClasswork.mapTo(HashSet()) { normalizeAssignmentKey(it.url) }
            val preserved = current.assignments.filterNot {
                it.courseId == courseId && normalizeAssignmentKey(it.url) in newKeys
            }
            val updatedAll = preserved + mergedFromClasswork
            cache.save(
                courses = current.courses,
                streamsByCourse = current.streamsByCourse,
                assignments = updatedAll,
            )
            _state.update {
                it.copy(
                    assignments = updatedAll,
                    isSyncingClasswork = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun onAssignmentsExtracted(tab: ClassroomTab, rawJson: String) {
        viewModelScope.launch {
            val parsed = parseAssignmentsJson(tab, rawJson)
            val current = _state.value
            val existingByUrl = current.assignments.associateBy { normalizeAssignmentKey(it.url) }
            val mergedForTab = parsed.map { item ->
                val prev = existingByUrl[normalizeAssignmentKey(item.url)]
                if (prev != null && (prev.description.isNotBlank() || prev.attachments.isNotEmpty())) {
                    item.copy(
                        publishedDate = item.publishedDate.ifBlank { prev.publishedDate },
                        description = prev.description,
                        attachments = prev.attachments,
                    )
                } else {
                    item
                }
            }
            val newKeys = mergedForTab.mapTo(HashSet()) { normalizeAssignmentKey(it.url) }
            val updatedAll = current.assignments.filter {
                it.tab != tab && normalizeAssignmentKey(it.url) !in newKeys
            } + mergedForTab
            cache.save(
                courses = current.courses,
                streamsByCourse = current.streamsByCourse,
                assignments = updatedAll,
            )
            _state.update {
                it.copy(
                    assignments = updatedAll,
                    isSyncingTodo = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    /**
     * Повертає існуючий [ClassroomAssignment] для поста-завдання зі стрічки або створює
     * та додає його у стейт, щоб `ClassroomDetailScreen` міг одразу відкрити його й довантажити деталі.
     */
    fun ensureAssignmentForStreamPost(post: StreamPost, courseTitle: String): ClassroomAssignment {
        val urlKey = normalizeAssignmentKey(post.assignmentUrl)
        val existing = _state.value.assignments.firstOrNull {
            normalizeAssignmentKey(it.url) == urlKey
        }
        if (existing != null) return existing

        val created = ClassroomAssignment(
            id = "STREAM_${post.assignmentUrl.hashCode()}",
            title = post.title.ifBlank { post.text.lineSequence().firstOrNull().orEmpty() }
                .ifBlank { "Завдання" },
            courseName = courseTitle.ifBlank { "Google Classroom" },
            courseId = post.courseId.ifBlank { extractCourseIdFromUrl(post.assignmentUrl) },
            publishedDate = post.dateText,
            dueText = "",
            url = post.assignmentUrl,
            tab = ClassroomTab.ASSIGNED,
            description = post.text,
            attachments = post.attachments,
        )
        _state.update { it.copy(assignments = it.assignments + created) }
        return created
    }

    fun setDetailLoading(loading: Boolean) {
        _state.update { it.copy(isLoadingDetail = loading) }
    }

    fun onDetailAuthRequired() {
        _state.update { it.copy(isLoadingDetail = false, needsLogin = true) }
    }

    fun onDetailExtracted(assignmentId: String, rawJson: String) {
        viewModelScope.launch {
            val detail = parseDetailJson(rawJson)
            val current = _state.value
            val updated = current.assignments.map { item ->
                if (item.id == assignmentId) {
                    item.copy(
                        title = detail.title.ifBlank { item.title },
                        courseName = detail.courseName.ifBlank { item.courseName },
                        publishedDate = detail.publishedDate.ifBlank { item.publishedDate },
                        dueText = detail.dueText.ifBlank { item.dueText },
                        description = detail.description.ifBlank { item.description },
                        attachments = if (detail.attachments.isNotEmpty()) detail.attachments else item.attachments,
                    )
                } else {
                    item
                }
            }
            cache.save(
                courses = current.courses,
                streamsByCourse = current.streamsByCourse,
                assignments = updated,
            )
            _state.update {
                it.copy(
                    assignments = updated,
                    isLoadingDetail = false,
                )
            }
        }
    }

    private fun mergeAssignmentsFromStream(
        existing: List<ClassroomAssignment>,
        courseId: String,
        courseTitle: String,
        posts: List<StreamPost>,
    ): List<ClassroomAssignment> {
        val existingKeys = existing.mapTo(HashSet()) { normalizeAssignmentKey(it.url) }
        val additions = ArrayList<ClassroomAssignment>()
        for (post in posts) {
            if (post.type != StreamPostType.ASSIGNMENT || post.assignmentUrl.isBlank()) continue
            val key = normalizeAssignmentKey(post.assignmentUrl)
            if (!existingKeys.add(key)) continue
            additions.add(
                ClassroomAssignment(
                    id = "STREAM_${post.assignmentUrl.hashCode()}",
                    title = post.title.ifBlank { post.text.lineSequence().firstOrNull().orEmpty() }
                        .ifBlank { "Завдання" },
                    courseName = courseTitle.ifBlank { "Google Classroom" },
                    courseId = courseId,
                    publishedDate = post.dateText,
                    dueText = "",
                    url = post.assignmentUrl,
                    tab = ClassroomTab.ASSIGNED,
                    description = post.text,
                    attachments = post.attachments,
                ),
            )
        }
        return if (additions.isEmpty()) existing else existing + additions
    }

    private fun parseCoursesJson(rawJson: String): List<ClassroomCourse> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomCourse>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val title = o.optString("title").trim()
                val courseUrl = o.optString("courseUrl").trim()
                if (id.isEmpty() || title.isEmpty() || courseUrl.isEmpty()) continue
                if (!seen.add(id)) continue
                result.add(
                    ClassroomCourse(
                        id = id,
                        title = title,
                        subtitle = o.optString("subtitle").trim(),
                        teacherName = o.optString("teacherName").trim(),
                        courseUrl = courseUrl,
                        bannerColorIndex = abs(id.hashCode()) % COURSE_BANNER_PALETTE_SIZE,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun parseCourseStreamJson(
        courseId: String,
        rawJson: String,
    ): Pair<String, List<StreamPost>> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return "" to emptyList()
        return runCatching {
            val root = JSONObject(clean)
            val meetUrl = root.optString("meetUrl").trim()
            val arr = root.optJSONArray("posts") ?: JSONArray()
            val posts = ArrayList<StreamPost>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val type = runCatching {
                    StreamPostType.valueOf(o.optString("type", "ANNOUNCEMENT"))
                }.getOrDefault(StreamPostType.ANNOUNCEMENT)
                val author = o.optString("author").trim()
                val dateText = o.optString("dateText").trim()
                val title = cleanTitle(o.optString("title"))
                val text = o.optString("text").trim()
                val assignmentUrl = o.optString("assignmentUrl").trim()

                val imgsArr = o.optJSONArray("imageUrls") ?: JSONArray()
                val imageUrls = ArrayList<String>(imgsArr.length())
                for (j in 0 until imgsArr.length()) {
                    val u = imgsArr.optString(j).trim()
                    if (u.isNotEmpty() && u !in imageUrls) imageUrls.add(u)
                }

                val attArr = o.optJSONArray("attachments") ?: JSONArray()
                val attachments = parseAttachmentsArray(attArr)

                if (title.isEmpty() && text.isEmpty() && imageUrls.isEmpty() && attachments.isEmpty()) {
                    continue
                }

                val rawId = o.optString("id").trim()
                val id = rawId.ifEmpty {
                    "POST_${courseId}_${type.name}_${(title + text + assignmentUrl).take(60).hashCode()}"
                }
                if (!seen.add(id)) continue

                posts.add(
                    StreamPost(
                        id = id,
                        courseId = courseId,
                        type = type,
                        author = author,
                        dateText = dateText,
                        title = title,
                        text = text,
                        assignmentUrl = assignmentUrl,
                        imageUrls = imageUrls,
                        attachments = attachments,
                    ),
                )
            }
            meetUrl to posts
        }.getOrDefault("" to emptyList())
    }

    private fun parseCourseClassworkJson(
        courseId: String,
        courseTitle: String,
        rawJson: String,
    ): List<ClassroomAssignment> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomAssignment>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url").trim()
                val title = cleanTitle(o.optString("title"))
                if (url.isEmpty() || title.isEmpty()) continue
                val key = normalizeAssignmentKey(url)
                if (!seen.add(key)) continue
                val tab = runCatching {
                    ClassroomTab.valueOf(o.optString("status", "ASSIGNED"))
                }.getOrDefault(ClassroomTab.ASSIGNED)
                result.add(
                    ClassroomAssignment(
                        id = "CW_${courseId}_${key.hashCode()}",
                        title = title,
                        courseName = courseTitle,
                        courseId = courseId,
                        publishedDate = o.optString("publishedDate").trim(),
                        dueText = o.optString("due").trim(),
                        url = url,
                        tab = tab,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private data class DetailPayload(
        val title: String = "",
        val courseName: String = "",
        val publishedDate: String = "",
        val dueText: String = "",
        val description: String = "",
        val attachments: List<ClassroomAttachment> = emptyList(),
    )

    private fun parseAssignmentsJson(tab: ClassroomTab, rawJson: String): List<ClassroomAssignment> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomAssignment>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url").trim()
                val rawTitle = cleanTitle(o.optString("title"))
                if (url.isEmpty() || rawTitle.isEmpty()) continue
                val (title, course, publishedDate, due) = splitConcatenatedMeta(
                    rawTitle = rawTitle,
                    rawCourse = o.optString("course").trim(),
                    rawPublished = o.optString("publishedDate").trim(),
                    rawDue = o.optString("due").trim(),
                )
                if (title.isEmpty()) continue
                val id = "${tab.name}_${url.hashCode()}"
                if (!seen.add(id)) continue
                result.add(
                    ClassroomAssignment(
                        id = id,
                        title = title,
                        courseName = course.ifEmpty { "Google Classroom" },
                        courseId = extractCourseIdFromUrl(url),
                        publishedDate = publishedDate,
                        dueText = due,
                        url = url,
                        tab = tab,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private data class NormalizedAssignmentMeta(
        val title: String,
        val courseName: String,
        val publishedDate: String,
        val dueText: String,
    )

    private fun splitConcatenatedMeta(
        rawTitle: String,
        rawCourse: String,
        rawPublished: String,
        rawDue: String,
    ): NormalizedAssignmentMeta {
        var title = rawTitle.trim()
        var course = rawCourse.trim()
        var published = rawPublished.trim()
        var due = rawDue.trim()

        val postedRegex = Regex("""(Опубліковано|Posted|Оновлено|Edited)\b.*$""", RegexOption.IGNORE_CASE)
        if (published.isEmpty()) {
            val dueMatch = postedRegex.find(due)
            if (dueMatch != null && dueMatch.range.first == 0) {
                published = due
                due = ""
            }
        }
        val titlePostedMatch = postedRegex.find(title)
        if (titlePostedMatch != null) {
            if (published.isEmpty()) {
                published = titlePostedMatch.value.trim()
            }
            title = title.substring(0, titlePostedMatch.range.first).trim()
            val gluedClassMatch = Regex("""(\d{1,2}-[А-ЯІЇЄҐA-Z])$""").find(title)
            if (gluedClassMatch != null) {
                if (course.isEmpty() || course == "Google Classroom") {
                    course = gluedClassMatch.value
                }
                title = title.substring(0, gluedClassMatch.range.first).trim()
            }
        }
        return NormalizedAssignmentMeta(
            title = title,
            courseName = course,
            publishedDate = published,
            dueText = due,
        )
    }

    private fun parseDetailJson(rawJson: String): DetailPayload {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return DetailPayload()
        return runCatching {
            val obj = JSONObject(clean)
            DetailPayload(
                title = cleanTitle(obj.optString("title")),
                courseName = obj.optString("courseName").trim(),
                publishedDate = obj.optString("publishedDate").trim(),
                dueText = obj.optString("dueText").trim(),
                description = obj.optString("description").trim(),
                attachments = parseAttachmentsArray(obj.optJSONArray("attachments")),
            )
        }.getOrDefault(DetailPayload())
    }

    private fun parseAttachmentsArray(arr: JSONArray?): List<ClassroomAttachment> {
        if (arr == null) return emptyList()
        val list = ArrayList<ClassroomAttachment>(arr.length())
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            val url = a.optString("url").trim()
            val rawTitle = a.optString("title").trim()
            val thumbnailUrl = a.optString("thumbnailUrl").trim()
            if (url.isEmpty() || !seen.add(url)) continue
            val cleanedTitle = cleanAttachmentTitle(rawTitle)
            list.add(
                ClassroomAttachment(
                    title = cleanedTitle.ifEmpty { guessAttachmentTitle(url) },
                    url = url,
                    type = detectAttachmentType(url, rawTitle),
                    thumbnailUrl = thumbnailUrl,
                ),
            )
        }
        return list
    }

    private fun cleanTitle(raw: String): String =
        raw.trim()
            .replace(
                Regex("^(assignment(?:_turned_in|_late)?|quiz|description|menu_book|book|folder)\\s*", RegexOption.IGNORE_CASE),
                "",
            )
            .replace(Regex("(Estigfend|Завантаження відомостей).*$", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun cleanAttachmentTitle(raw: String): String {
        var cleaned = raw.trim()
        val ariaPrefix = Regex(
            "^(Вкладений файл|Прикріплений файл|Вкладення|Attachment)\\s*:\\s*",
            RegexOption.IGNORE_CASE,
        )
        val typePrefix = Regex(
            "^(PDF|Документ Google|Документ|Google Docs|Document|Презентація Google|Презентація|Google Slides|Slides|Presentation|Таблиця Google|Таблиця|Google Sheets|Spreadsheet|Форма Google|Форма|Google Forms|Form|Відео YouTube|Відео|YouTube video|Video|Посилання|Link|Веб-сторінка|Web page|Зображення|Image|Файл|File|Невідомий файл|Unknown file|Архів|Archive|Аудіо|Audio|Малюнок|Drawing)\\s*:\\s*",
            RegexOption.IGNORE_CASE,
        )
        cleaned = cleaned.replace(ariaPrefix, "").trim()
        cleaned = cleaned.replace(typePrefix, "").trim()
        return cleaned
    }

    private fun detectAttachmentType(url: String, title: String): ClassroomAttachmentType {
        val u = url.lowercase()
        val t = title.lowercase()
        return when {
            "docs.google.com/presentation" in u || "презентац" in t || ".pptx" in t -> ClassroomAttachmentType.SLIDES
            "docs.google.com/document" in u || ".docx" in t -> ClassroomAttachmentType.DOCS
            "docs.google.com/forms" in u || "forms.gle" in u -> ClassroomAttachmentType.FORM
            ".pdf" in u || ".pdf" in t -> ClassroomAttachmentType.PDF
            "youtube.com" in u || "youtu.be" in u -> ClassroomAttachmentType.VIDEO
            IMAGE_PREFIX_REGEX.containsMatchIn(t) || IMAGE_EXTENSIONS.any { it in u || it in t } ->
                ClassroomAttachmentType.IMAGE
            else -> ClassroomAttachmentType.LINK
        }
    }

    private fun guessAttachmentTitle(url: String): String = when {
        "docs.google.com/presentation" in url -> "Презентація Google Slides"
        "docs.google.com/document" in url -> "Документ Google Docs"
        "docs.google.com/forms" in url || "forms.gle" in url -> "Форма / Тест"
        "drive.google.com" in url -> "Файл Google Drive"
        else -> "Матеріал"
    }

    companion object {
        const val COURSE_BANNER_PALETTE_SIZE = 8
        private val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".heic")
        private val IMAGE_PREFIX_REGEX = Regex("""(?:^|:\s*)(зображення|image)\s*:""", RegexOption.IGNORE_CASE)
        private val COURSE_ID_REGEX = Regex("""/c/([^/?#]+)""")

        internal fun extractCourseIdFromUrl(url: String): String =
            COURSE_ID_REGEX.find(url)?.groupValues?.getOrNull(1).orEmpty()

        internal fun normalizeAssignmentKey(url: String): String =
            url.substringBefore("?").substringBefore("#").trimEnd('/')

        internal fun unwrapJsString(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                return runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrDefault(trimmed)
            }
            return trimmed
        }

        internal fun hasDetailContent(rawJson: String?): Boolean {
            val clean = unwrapJsString(rawJson.orEmpty())
            if (clean.isBlank() || clean == "null") return false
            return runCatching {
                val obj = JSONObject(clean)
                val desc = obj.optString("description").trim()
                val attachments = obj.optJSONArray("attachments")
                desc.isNotEmpty() || (attachments != null && attachments.length() > 0)
            }.getOrDefault(false)
        }
    }
}
