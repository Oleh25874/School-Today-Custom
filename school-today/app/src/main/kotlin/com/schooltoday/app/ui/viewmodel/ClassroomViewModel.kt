package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.local.ClassroomCache
import com.schooltoday.app.model.AnnouncementCategory
import com.schooltoday.app.model.ClassroomAnnouncement
import com.schooltoday.app.model.ClassroomAssignment
import com.schooltoday.app.model.ClassroomAttachment
import com.schooltoday.app.model.ClassroomAttachmentType
import com.schooltoday.app.model.ClassroomTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class ClassroomUiState(
    val selectedTab: ClassroomTab = ClassroomTab.ASSIGNED,
    val assignments: List<ClassroomAssignment> = emptyList(),
    val announcements: List<ClassroomAnnouncement> = emptyList(),
    val selectedAnnCategory: AnnouncementCategory? = null,
    val selectedAnnCourse: String? = null,
    val isSyncing: Boolean = false,
    val needsLogin: Boolean = false,
    val syncTrigger: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val isLoadingDetail: Boolean = false,
) {
    val visibleAssignments: List<ClassroomAssignment>
        get() = assignments.filter { it.tab == selectedTab }

    val availableCourses: List<String>
        get() = announcements.map { it.courseName }.distinct().sorted()

    val visibleAnnouncements: List<ClassroomAnnouncement>
        get() = announcements.filter { ann ->
            (selectedAnnCategory == null || ann.category == selectedAnnCategory) &&
                (selectedAnnCourse == null || ann.courseName == selectedAnnCourse)
        }
}

/**
 * ViewModel гібридного Google Classroom: кешує завдання на диску та оновлює
 * дані через авторизовану веб-сесію (працює навіть при блокуванні OAuth адміном).
 */
class ClassroomViewModel(
    container: AppContainer,
) : ViewModel() {

    private val cache = ClassroomCache(container.appContext)

    private val _state = MutableStateFlow(ClassroomUiState(isSyncing = true))
    val state: StateFlow<ClassroomUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = cache.load()
            if (cached != null) {
                val cleanedAssignments = cached.assignments.map { it.copy(title = cleanTitle(it.title)) }
                _state.update {
                    it.copy(
                        assignments = cleanedAssignments,
                        announcements = cached.announcements,
                        lastSyncedAtMs = cached.savedAtMs,
                    )
                }
            }
        }
    }

    fun selectTab(tab: ClassroomTab) {
        _state.update {
            it.copy(
                selectedTab = tab,
                isSyncing = true,
                syncTrigger = it.syncTrigger + 1,
            )
        }
    }

    fun refresh() {
        _state.update {
            it.copy(
                isSyncing = true,
                needsLogin = false,
                syncTrigger = it.syncTrigger + 1,
            )
        }
    }

    fun onLoginRequired() {
        _state.update { it.copy(isSyncing = false, needsLogin = true) }
    }

    fun onAssignmentsExtracted(tab: ClassroomTab, rawJson: String) {
        viewModelScope.launch {
            val parsed = parseAssignmentsJson(tab, rawJson)
            val current = _state.value.assignments
            val existingById = current.associateBy { it.id }
            val mergedForTab = parsed.map { item ->
                val prev = existingById[item.id]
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
            val updatedAll = current.filter { it.tab != tab } + mergedForTab
            cache.save(updatedAll, _state.value.announcements)
            _state.update {
                it.copy(
                    assignments = updatedAll,
                    isSyncing = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun selectAnnouncementCategory(category: AnnouncementCategory?) {
        _state.update { it.copy(selectedAnnCategory = category) }
    }

    fun selectAnnouncementCourse(course: String?) {
        _state.update { it.copy(selectedAnnCourse = course) }
    }

    fun onCourseAnnouncementsExtracted(courseName: String, rawJson: String, isLastCourse: Boolean) {
        viewModelScope.launch {
            val parsed = parseAnnouncementsJson(rawJson, fallbackCourse = courseName)
            val updated = (_state.value.announcements.filter { it.courseName != courseName } + parsed)
                .sortedBy {
                    when (it.category) {
                        AnnouncementCategory.SCHEDULE_CHANGE -> 0
                        AnnouncementCategory.HOMEWORK -> 1
                        AnnouncementCategory.GENERAL -> 2
                    }
                }
            cache.save(_state.value.assignments, updated)
            _state.update {
                it.copy(
                    announcements = updated,
                    isSyncing = !isLastCourse,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun onAnnouncementsExtracted(rawJson: String) {
        viewModelScope.launch {
            val parsed = parseAnnouncementsJson(rawJson)
            cache.save(_state.value.assignments, parsed)
            _state.update {
                it.copy(
                    announcements = parsed,
                    isSyncing = false,
                    needsLogin = false,
                    lastSyncedAtMs = System.currentTimeMillis(),
                )
            }
        }
    }

    fun onExtractionTimeout() {
        _state.update { it.copy(isSyncing = false) }
    }

    fun assignmentById(id: String): ClassroomAssignment? =
        _state.value.assignments.firstOrNull { it.id == id }

    fun setDetailLoading(loading: Boolean) {
        _state.update { it.copy(isLoadingDetail = loading) }
    }

    fun onDetailAuthRequired() {
        _state.update { it.copy(isLoadingDetail = false, needsLogin = true) }
    }

    fun onDetailExtracted(assignmentId: String, rawJson: String) {
        viewModelScope.launch {
            val detail = parseDetailJson(rawJson)
            val updated = _state.value.assignments.map { item ->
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
            cache.save(updated, _state.value.announcements)
            _state.update {
                it.copy(
                    assignments = updated,
                    isLoadingDetail = false,
                )
            }
        }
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
            // Якщо перед "Опубліковано" прилип код класу/групи на кшталт "10-Б" або "9-А"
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
            val title = cleanTitle(obj.optString("title"))
            val courseName = obj.optString("courseName").trim()
            val publishedDate = obj.optString("publishedDate").trim()
            val dueText = obj.optString("dueText").trim()
            val desc = obj.optString("description").trim()
            val arr = obj.optJSONArray("attachments") ?: JSONArray()
            val list = ArrayList<ClassroomAttachment>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val url = a.optString("url").trim()
                val rawTitle = a.optString("title").trim()
                if (url.isEmpty() || !seen.add(url)) continue
                val cleanedTitle = cleanAttachmentTitle(rawTitle)
                list.add(
                    ClassroomAttachment(
                        title = cleanedTitle.ifEmpty { guessAttachmentTitle(url) },
                        url = url,
                        type = detectAttachmentType(url, rawTitle),
                    ),
                )
            }
            DetailPayload(
                title = title,
                courseName = courseName,
                publishedDate = publishedDate,
                dueText = dueText,
                description = desc,
                attachments = list,
            )
        }.getOrDefault(DetailPayload())
    }

    private fun parseAnnouncementsJson(
        rawJson: String,
        fallbackCourse: String = "",
    ): List<ClassroomAnnouncement> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomAnnouncement>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val courseName = o.optString("courseName").trim().ifEmpty { fallbackCourse }
                val text = o.optString("text").trim()
                val courseUrl = o.optString("courseUrl").trim()
                val author = o.optString("author").trim()
                val dateText = o.optString("date").trim()
                if (courseName.isEmpty() || text.isEmpty()) continue
                val attArr = o.optJSONArray("attachments") ?: JSONArray()
                val attachments = ArrayList<ClassroomAttachment>(attArr.length())
                for (j in 0 until attArr.length()) {
                    val ao = attArr.optJSONObject(j) ?: continue
                    val aUrl = ao.optString("url").trim()
                    val rawAttTitle = ao.optString("title").trim()
                    if (aUrl.isEmpty()) continue
                    val cleanedAttTitle = cleanAttachmentTitle(rawAttTitle)
                    attachments.add(
                        ClassroomAttachment(
                            title = cleanedAttTitle.ifEmpty { guessAttachmentTitle(aUrl) },
                            url = aUrl,
                            type = detectAttachmentType(aUrl, rawAttTitle),
                        ),
                    )
                }
                val id = "ANN_${courseUrl.hashCode()}_${text.take(40).hashCode()}"
                if (!seen.add(id)) continue
                result.add(
                    ClassroomAnnouncement(
                        id = id,
                        courseName = courseName,
                        author = author,
                        dateText = dateText,
                        text = text,
                        category = classifyAnnouncement(text, attachments.isNotEmpty()),
                        courseUrl = courseUrl,
                        attachments = attachments,
                    ),
                )
            }
            // Спочатку заміни розкладу, далі завдання, далі загальні
            result.sortedBy {
                when (it.category) {
                    AnnouncementCategory.SCHEDULE_CHANGE -> 0
                    AnnouncementCategory.HOMEWORK -> 1
                    AnnouncementCategory.GENERAL -> 2
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun classifyAnnouncement(text: String, hasAttachments: Boolean): AnnouncementCategory {
        val low = text.lowercase()
        val isSchedule = listOf(
            "розклад", "заміна", "замість", "перенос", "не буде", "кабінет",
            "урок о", "1, 2 урок", "2 урок", "фізика замість", "математика замість",
        ).any { it in low }
        if (isSchedule) return AnnouncementCategory.SCHEDULE_CHANGE

        val isHomework = listOf(
            "д/з", "дз", "домашн", "вправа", "вправи", "завдання",
            "параграф", "§", "№", "конспект", "розв'язати", "розвязати",
            "повторити", "підручник", "варіант", "контрольна", "тест",
            "стор.", "ст.", "читати", "вивчити",
        ).any { it in low }
        if (isHomework || hasAttachments) return AnnouncementCategory.HOMEWORK

        return AnnouncementCategory.GENERAL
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
        private val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".heic")
        private val IMAGE_PREFIX_REGEX = Regex("""(?:^|:\s*)(зображення|image)\s*:""", RegexOption.IGNORE_CASE)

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
