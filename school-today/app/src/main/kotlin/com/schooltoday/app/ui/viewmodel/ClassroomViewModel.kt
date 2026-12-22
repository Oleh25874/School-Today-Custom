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
import com.schooltoday.app.ui.screens.ClassroomUrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val detailSyncTrigger: Int = 0,
) {
    val visibleTodoAssignments: List<ClassroomAssignment>
        get() = assignments.filter { it.tab == selectedTab }

    fun courseById(courseId: String): ClassroomCourse? =
        courses.firstOrNull { it.id == courseId }

    fun streamForCourse(courseId: String): List<StreamPost> =
        streamsByCourse[courseId].orEmpty()

    fun postById(courseId: String, postId: String): StreamPost? =
        streamsByCourse[courseId].orEmpty().firstOrNull { it.id == postId }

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
    private var refreshJob: Job? = null
    private var coursesParseJob: Job? = null
    private var streamParseJob: Job? = null
    private var classworkParseJob: Job? = null
    private var detailParseJob: Job? = null

    private val _state = MutableStateFlow(ClassroomUiState(isSyncingCourses = true))
    val state: StateFlow<ClassroomUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = cache.load()
            if (cached != null) {
                val cleanedCourses = cached.courses.map { course ->
                    sanitizeCourse(course)
                }
                val cleanedStreams = cached.streamsByCourse.mapValues { (_, posts) ->
                    posts.map { sanitizeStreamPost(it) }
                }
                val cleanedAssignments = cached.assignments.map {
                    it.copy(
                        title = cleanTitle(it.title),
                        courseId = it.courseId.ifBlank { extractCourseIdFromUrl(it.url) },
                        description = cleanAssignmentDescription(it.description),
                    )
                }
                _state.update {
                    it.copy(
                        courses = cleanedCourses,
                        streamsByCourse = cleanedStreams,
                        assignments = cleanedAssignments,
                        lastSyncedAtMs = cached.savedAtMs,
                    )
                }
            }
        }
    }

    /**
     * Stale-while-revalidate при відкритті курсу: миттєво підвантажує закешовану стрічку
     * з per-course кешу (якщо її ще немає в пам'яті) і паралельно запускає фонове оновлення.
     */
    fun openCourse(courseId: String) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val existing = _state.value.streamsByCourse[courseId]
            if (existing.isNullOrEmpty()) {
                val perCourse = cache.loadCourseStream(courseId)
                if (perCourse != null && perCourse.posts.isNotEmpty()) {
                    val cleanedPosts = perCourse.posts.map { sanitizeStreamPost(it) }
                    val cleanMeet = ClassroomUrlUtils.normalizeMeetUrl(perCourse.meetUrl)
                    _state.update { current ->
                        val updatedCourses = if (cleanMeet.isNotBlank()) {
                            current.courses.map { c ->
                                if (c.id == courseId && c.meetUrl.isBlank()) c.copy(meetUrl = cleanMeet) else c
                            }
                        } else {
                            current.courses
                        }
                        val updatedStreams = current.streamsByCourse.toMutableMap().apply {
                            if (get(courseId).isNullOrEmpty()) {
                                put(courseId, cleanedPosts)
                            }
                        }
                        current.copy(
                            courses = updatedCourses,
                            streamsByCourse = updatedStreams,
                        )
                    }
                }
            }
            triggerCourseStreamRefresh()
        }
    }

    fun refresh() {
        refreshCourses()
    }

    fun refreshCourses() {
        refreshJob?.cancel()
        _state.update {
            it.copy(
                isSyncingCourses = true,
                isSyncingStream = false,
                isSyncingClasswork = false,
                isSyncingTodo = false,
                needsLogin = false,
                coursesSyncTrigger = it.coursesSyncTrigger + 1,
            )
        }
    }

    fun refreshCourseStream() {
        refreshJob?.cancel()
        triggerCourseStreamRefresh()
    }

    private fun triggerCourseStreamRefresh() {
        _state.update {
            it.copy(
                isSyncingStream = true,
                isSyncingCourses = false,
                isSyncingClasswork = false,
                isSyncingTodo = false,
                needsLogin = false,
                streamSyncTrigger = it.streamSyncTrigger + 1,
            )
        }
    }

    fun refreshCourseClasswork() {
        refreshJob?.cancel()
        _state.update {
            it.copy(
                isSyncingClasswork = true,
                isSyncingCourses = false,
                isSyncingStream = false,
                isSyncingTodo = false,
                needsLogin = false,
                classworkSyncTrigger = it.classworkSyncTrigger + 1,
            )
        }
    }

    fun selectTodoTab(tab: ClassroomTab) {
        refreshJob?.cancel()
        _state.update {
            it.copy(
                selectedTab = tab,
                isSyncingTodo = true,
                isSyncingCourses = false,
                isSyncingStream = false,
                isSyncingClasswork = false,
                needsLogin = false,
                todoSyncTrigger = it.todoSyncTrigger + 1,
            )
        }
    }

    fun refreshTodo() {
        refreshJob?.cancel()
        _state.update {
            it.copy(
                isSyncingTodo = true,
                isSyncingCourses = false,
                isSyncingStream = false,
                isSyncingClasswork = false,
                needsLogin = false,
                todoSyncTrigger = it.todoSyncTrigger + 1,
            )
        }
    }

    fun refreshDetail() {
        refreshJob?.cancel()
        _state.update {
            it.copy(
                isLoadingDetail = true,
                needsLogin = false,
                detailSyncTrigger = it.detailSyncTrigger + 1,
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
        coursesParseJob?.cancel()
        coursesParseJob = viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) { parseCoursesJson(rawJson) }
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
        streamParseJob?.cancel()
        streamParseJob = viewModelScope.launch {
            val (rawMeetUrl, posts) = withContext(Dispatchers.Default) {
                parseCourseStreamJson(courseId, rawJson)
            }
            val meetUrl = ClassroomUrlUtils.normalizeMeetUrl(rawMeetUrl)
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
            cache.saveCourseStream(
                courseId = courseId,
                meetUrl = meetUrl.ifBlank {
                    updatedCourses.firstOrNull { it.id == courseId }?.meetUrl.orEmpty()
                },
                posts = updatedStreams[courseId].orEmpty(),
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
        classworkParseJob?.cancel()
        classworkParseJob = viewModelScope.launch {
            val course = _state.value.courseById(courseId)
            val courseTitle = course?.title.orEmpty().ifBlank { "Google Classroom" }
            val parsed = withContext(Dispatchers.Default) {
                parseCourseClassworkJson(courseId, courseTitle, rawJson)
            }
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
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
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

        val cleanDesc = cleanAssignmentDescription(post.text)
        val created = ClassroomAssignment(
            id = "STREAM_${post.assignmentUrl.hashCode()}",
            title = post.title.ifBlank { cleanDesc.lineSequence().firstOrNull().orEmpty() }
                .ifBlank { "Завдання" },
            courseName = courseTitle.ifBlank { "Google Classroom" },
            courseId = post.courseId.ifBlank { extractCourseIdFromUrl(post.assignmentUrl) },
            publishedDate = post.dateText,
            dueText = "",
            url = post.assignmentUrl,
            tab = post.status ?: ClassroomTab.ASSIGNED,
            description = cleanDesc,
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
        detailParseJob?.cancel()
        detailParseJob = viewModelScope.launch {
            val detail = withContext(Dispatchers.Default) { parseDetailJson(rawJson) }
            val current = _state.value
            val updated = current.assignments.map { item ->
                if (item.id == assignmentId) {
                    val safeDetailTitle = detail.title.takeUnless { isStatusOrJunkTitle(it) }.orEmpty()
                    val safeExistingTitle = item.title.takeUnless { isStatusOrJunkTitle(it) }.orEmpty()
                    val cleanedDesc = cleanAssignmentDescription(detail.description)
                    val fallbackDesc = cleanAssignmentDescription(item.description)
                    item.copy(
                        title = safeDetailTitle.ifBlank { safeExistingTitle }.ifBlank { item.title },
                        courseName = detail.courseName.ifBlank { item.courseName },
                        publishedDate = detail.publishedDate.ifBlank { item.publishedDate },
                        dueText = detail.dueText.ifBlank { item.dueText },
                        pointsText = detail.pointsText.ifBlank { item.pointsText },
                        description = cleanedDesc.ifBlank { fallbackDesc },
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
            val cleanDesc = cleanAssignmentDescription(post.text)
            additions.add(
                ClassroomAssignment(
                    id = "STREAM_${post.assignmentUrl.hashCode()}",
                    title = post.title.ifBlank { cleanDesc.lineSequence().firstOrNull().orEmpty() }
                        .ifBlank { "Завдання" },
                    courseName = courseTitle.ifBlank { "Google Classroom" },
                    courseId = courseId,
                    publishedDate = post.dateText,
                    dueText = "",
                    url = post.assignmentUrl,
                    tab = post.status ?: ClassroomTab.ASSIGNED,
                    description = cleanDesc,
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
                    sanitizeCourse(
                        ClassroomCourse(
                            id = id,
                            title = title,
                            subtitle = o.optString("subtitle").trim(),
                            teacherName = o.optString("teacherName").trim(),
                            courseUrl = courseUrl,
                            bannerColorIndex = abs(id.hashCode()) % COURSE_BANNER_PALETTE_SIZE,
                        ),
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
                val rawType = runCatching {
                    StreamPostType.valueOf(o.optString("type", "ANNOUNCEMENT"))
                }.getOrDefault(StreamPostType.ANNOUNCEMENT)
                val statusRaw = o.optString("status").trim()
                val status = if (statusRaw.isNotEmpty()) {
                    runCatching { ClassroomTab.valueOf(statusRaw) }.getOrNull()
                } else {
                    null
                }
                val rawAuthor = o.optString("author").trim()
                val rawDateText = o.optString("dateText").trim()
                val rawTitle = cleanTitle(o.optString("title"))
                val rawText = o.optString("text").trim()
                val assignmentUrl = o.optString("assignmentUrl").trim()

                val imgsArr = o.optJSONArray("imageUrls") ?: JSONArray()
                val imageUrls = ArrayList<String>(imgsArr.length())
                for (j in 0 until imgsArr.length()) {
                    val u = ClassroomUrlUtils.upgradeClassroomImageUrl(imgsArr.optString(j))
                    if (u.isNotEmpty() && u !in imageUrls) imageUrls.add(u)
                }

                val attArr = o.optJSONArray("attachments") ?: JSONArray()
                val attachments = parseAttachmentsArray(attArr)

                val sanitized = sanitizeStreamPost(
                    StreamPost(
                        id = o.optString("id").trim(),
                        courseId = courseId,
                        type = rawType,
                        author = rawAuthor,
                        dateText = rawDateText,
                        title = rawTitle,
                        text = rawText,
                        assignmentUrl = assignmentUrl,
                        status = status,
                        imageUrls = imageUrls,
                        attachments = attachments,
                    ),
                )

                if (sanitized.title.isEmpty() && sanitized.text.isEmpty() &&
                    sanitized.imageUrls.isEmpty() && sanitized.attachments.isEmpty()
                ) {
                    continue
                }

                val id = sanitized.id.ifEmpty {
                    "POST_${courseId}_${sanitized.type.name}_${(sanitized.title + sanitized.text + sanitized.assignmentUrl).take(60).hashCode()}"
                }
                if (!seen.add(id)) continue

                posts.add(sanitized.copy(id = id))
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
        val pointsText: String = "",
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
                pointsText = obj.optString("pointsText").trim(),
                description = cleanAssignmentDescription(obj.optString("description")),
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
            val thumbnailUrl = ClassroomUrlUtils.upgradeClassroomImageUrl(a.optString("thumbnailUrl"))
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

        private val AUTHOR_LABEL_PREFIX_REGEX = Regex(
            """^(автор допису|posted by|author)\s*:\s*""",
            RegexOption.IGNORE_CASE,
        )
        private val STREAM_UI_GARBAGE_REGEX = Regex(
            """^(створено|created|видалені|deleted|немає коментарів(\s+до\s+курсу)?|no class comments|коментарі курсу|class comments|додати коментар(\s+курсу)?|add class comment|–|—|-)$""",
            RegexOption.IGNORE_CASE,
        )
        private val STANDALONE_DATE_REGEX = Regex(
            """^\d{1,2}\s+(січ|лют|бер|квіт|трав|черв|лип|серп|вер|жовт|лист|груд|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\.?(?:\s+\d{4}\s*р?\.?)?$""",
            RegexOption.IGNORE_CASE,
        )
        private val ASSIGNMENT_ACTION_REGEX = Regex(
            """(публікує|опублікува[вл]?|posted|дода[вл]?)\s+(нове\s+|новий\s+)?(завдання|матеріал|запитання|assignment|material|question)""",
            RegexOption.IGNORE_CASE,
        )
        private val STATUS_OR_JUNK_TITLE_REGEX = Regex(
            """^(виконано|здано|призначено|пропущено|оцінено|ваша робота|turned in|done|assigned|missing|graded|your work|деталі завдання|assignment details|classroom)$""",
            RegexOption.IGNORE_CASE,
        )
        private val DETAIL_DESC_JUNK_LINE_REGEX = Regex(
            """^(дата здачі|строк|термін здачі|без строку|no due date|due|опубліковано|posted|оновлено|edited|створено|created|оцінено|graded|виконано|done|здано|turned in|призначено|assigned|пропущено|missing|видалені|deleted|ваша робота|your work|немає коментарів(\s+до\s+курсу)?|no class comments|google форми|google forms|google документи|google docs|google презентації|google slides|google таблиці|google sheets|google диск|google drive|\d+(?:/\d+)?\s*(балів|бал|бали|points|pts)|без оцінки|ungraded|–|—|-)\b.*$""",
            RegexOption.IGNORE_CASE,
        )

        internal fun sanitizeCourse(course: ClassroomCourse): ClassroomCourse {
            val cleanTitle = course.title.trim()
            val cleanTeacher = course.teacherName.trim()
            val cleanSubtitle = course.subtitle.trim().let { sub ->
                if (sub.equals(cleanTitle, ignoreCase = true) || sub.equals(cleanTeacher, ignoreCase = true)) {
                    ""
                } else {
                    sub
                }
            }
            return course.copy(
                title = cleanTitle,
                subtitle = cleanSubtitle,
                teacherName = cleanTeacher,
                meetUrl = ClassroomUrlUtils.normalizeMeetUrl(course.meetUrl),
            )
        }

        internal fun cleanStreamAuthor(rawAuthor: String): String =
            rawAuthor.trim()
                .replace(AUTHOR_LABEL_PREFIX_REGEX, "")
                .trim()

        internal fun cleanStreamBody(rawBody: String, author: String, dateText: String): String {
            if (rawBody.isBlank()) return ""
            val cleanAuthor = author.trim()
            val cleanDate = dateText.trim()
            val out = ArrayList<String>()
            for (rawLine in rawBody.lineSequence()) {
                val line = rawLine.trim().replace(AUTHOR_LABEL_PREFIX_REGEX, "").trim()
                if (line.isEmpty()) continue
                if (STREAM_UI_GARBAGE_REGEX.matches(line)) continue
                if (cleanAuthor.isNotEmpty() && line.equals(cleanAuthor, ignoreCase = true)) continue
                if (cleanDate.isNotEmpty() && line.equals(cleanDate, ignoreCase = true)) continue
                if (out.isEmpty() && STANDALONE_DATE_REGEX.matches(line)) continue
                if (out.lastOrNull() == line) continue
                out.add(line)
            }
            return out.joinToString("\n").trim()
        }

        internal fun sanitizeStreamPost(post: StreamPost): StreamPost {
            var type = post.type
            var author = cleanStreamAuthor(post.author)
            val dateText = post.dateText.trim().replace(Regex("""^(створено|created)\s*:?\s*""", RegexOption.IGNORE_CASE), "").trim()
            var title = post.title.trim()
            var text = post.text

            val actionLine = listOf(title, author, text.lineSequence().firstOrNull().orEmpty())
                .firstOrNull { ASSIGNMENT_ACTION_REGEX.containsMatchIn(it) }
            if (actionLine != null) {
                type = StreamPostType.ASSIGNMENT
                val colonIdx = actionLine.indexOf(':')
                if (colonIdx > 0) {
                    val prefix = actionLine.substring(0, colonIdx).trim()
                    val match = ASSIGNMENT_ACTION_REGEX.find(prefix)
                    if (match != null && match.range.first > 0) {
                        val extractedAuthor = cleanStreamAuthor(prefix.substring(0, match.range.first))
                        if (extractedAuthor.isNotBlank()) author = extractedAuthor
                    }
                    val extractedTitle = actionLine.substring(colonIdx + 1).trim()
                    if (extractedTitle.isNotBlank()) title = extractedTitle
                } else {
                    val match = ASSIGNMENT_ACTION_REGEX.find(actionLine)
                    if (match != null) {
                        if (match.range.first > 0) {
                            val extractedAuthor = cleanStreamAuthor(actionLine.substring(0, match.range.first))
                            if (extractedAuthor.isNotBlank()) author = extractedAuthor
                        }
                        val after = actionLine.substring(match.range.last + 1)
                            .trimStart(':', ' ', '–', '—', '-')
                            .trim()
                        if (after.isNotBlank()) title = after
                    }
                }
                if (text.lineSequence().firstOrNull()?.trim() == actionLine.trim()) {
                    text = text.lineSequence().drop(1).joinToString("\n")
                }
            }

            val cleanedText = cleanStreamBody(text, author, dateText)
            val finalTitle = if (type == StreamPostType.ASSIGNMENT) {
                title.ifBlank { cleanedText.lineSequence().firstOrNull().orEmpty() }
            } else {
                title
            }
            val upgradedImages = post.imageUrls
                .map { ClassroomUrlUtils.upgradeClassroomImageUrl(it) }
                .filter { it.isNotBlank() }
                .distinct()
            val upgradedAttachments = post.attachments.map { att ->
                val upgradedThumb = ClassroomUrlUtils.upgradeClassroomImageUrl(att.thumbnailUrl)
                if (upgradedThumb == att.thumbnailUrl) att else att.copy(thumbnailUrl = upgradedThumb)
            }
            return post.copy(
                type = type,
                author = author,
                dateText = dateText,
                title = finalTitle,
                text = cleanedText,
                imageUrls = upgradedImages,
                attachments = upgradedAttachments,
            )
        }

        internal fun isStatusOrJunkTitle(title: String): Boolean {
            val t = title.trim()
            return t.isEmpty() || STATUS_OR_JUNK_TITLE_REGEX.matches(t)
        }

        private val GOOGLE_ACCOUNT_HEADER_REGEX = Regex(
            """^(Обліковий запис Google|Google Account)$""",
            RegexOption.IGNORE_CASE,
        )
        private val ACCESSIBILITY_CHROME_REGEX = Regex(
            """^(Перейти до основного контенту|Skip to main content|Головне меню|Main menu|Додатки Google|Google apps|Налаштування|Settings|Довідка|Help)$""",
            RegexOption.IGNORE_CASE,
        )
        private val EMAIL_ONLY_REGEX = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")

        internal fun cleanAssignmentDescription(raw: String): String {
            if (raw.isBlank()) return ""
            val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            val out = ArrayList<String>()
            var idx = 0
            while (idx < lines.size) {
                val line = lines[idx]
                // Прибираємо блок шапки «Обліковий запис Google / Ім'я Прізвище / email»
                if (GOOGLE_ACCOUNT_HEADER_REGEX.matches(line)) {
                    idx++
                    if (idx < lines.size && !EMAIL_ONLY_REGEX.matches(lines[idx]) &&
                        idx + 1 < lines.size && EMAIL_ONLY_REGEX.matches(lines[idx + 1])
                    ) {
                        idx += 2
                    } else if (idx < lines.size && EMAIL_ONLY_REGEX.matches(lines[idx])) {
                        idx++
                    }
                    continue
                }
                if (ACCESSIBILITY_CHROME_REGEX.matches(line) ||
                    EMAIL_ONLY_REGEX.matches(line) ||
                    ASSIGNMENT_ACTION_REGEX.containsMatchIn(line) ||
                    DETAIL_DESC_JUNK_LINE_REGEX.matches(line) ||
                    STREAM_UI_GARBAGE_REGEX.matches(line)
                ) {
                    idx++
                    continue
                }
                if (out.isEmpty() && STANDALONE_DATE_REGEX.matches(line)) {
                    idx++
                    continue
                }
                if (out.lastOrNull() != line) {
                    out.add(line)
                }
                idx++
            }
            return out.joinToString("\n").trim()
        }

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
