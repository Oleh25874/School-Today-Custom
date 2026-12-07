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
import com.schooltoday.app.model.ClassroomMeetCourse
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
    val meetCourses: List<ClassroomMeetCourse> = emptyList(),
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
                _state.update {
                    it.copy(
                        assignments = cached.assignments,
                        meetCourses = cached.meetCourses,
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
                    item.copy(description = prev.description, attachments = prev.attachments)
                } else {
                    item
                }
            }
            val updatedAll = current.filter { it.tab != tab } + mergedForTab
            cache.save(updatedAll, _state.value.meetCourses, _state.value.announcements)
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

    fun onMeetCoursesExtracted(rawJson: String) {
        viewModelScope.launch {
            val parsed = parseMeetCoursesJson(rawJson)
            cache.save(_state.value.assignments, parsed, _state.value.announcements)
            _state.update {
                it.copy(
                    meetCourses = parsed,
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

    fun onAnnouncementsExtracted(rawJson: String) {
        viewModelScope.launch {
            val parsed = parseAnnouncementsJson(rawJson)
            cache.save(_state.value.assignments, _state.value.meetCourses, parsed)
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

    fun onDetailExtracted(assignmentId: String, rawJson: String) {
        viewModelScope.launch {
            val (desc, attachments) = parseDetailJson(rawJson)
            val updated = _state.value.assignments.map { item ->
                if (item.id == assignmentId) {
                    item.copy(
                        description = desc.ifBlank { item.description },
                        attachments = if (attachments.isNotEmpty()) attachments else item.attachments,
                    )
                } else {
                    item
                }
            }
            cache.save(updated, _state.value.meetCourses, _state.value.announcements)
            _state.update {
                it.copy(
                    assignments = updated,
                    isLoadingDetail = false,
                )
            }
        }
    }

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
                val title = o.optString("title").trim()
                if (url.isEmpty() || title.isEmpty()) continue
                val id = "${tab.name}_${url.hashCode()}"
                if (!seen.add(id)) continue
                result.add(
                    ClassroomAssignment(
                        id = id,
                        title = title,
                        courseName = o.optString("course").trim().ifEmpty { "Google Classroom" },
                        dueText = o.optString("due").trim(),
                        url = url,
                        tab = tab,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun parseDetailJson(rawJson: String): Pair<String, List<ClassroomAttachment>> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return "" to emptyList()
        return runCatching {
            val obj = JSONObject(clean)
            val desc = obj.optString("description").trim()
            val arr = obj.optJSONArray("attachments") ?: JSONArray()
            val list = ArrayList<ClassroomAttachment>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val url = a.optString("url").trim()
                val title = a.optString("title").trim()
                if (url.isEmpty() || !seen.add(url)) continue
                list.add(
                    ClassroomAttachment(
                        title = title.ifEmpty { guessAttachmentTitle(url) },
                        url = url,
                        type = detectAttachmentType(url, title),
                    ),
                )
            }
            desc to list
        }.getOrDefault("" to emptyList())
    }

    private fun parseMeetCoursesJson(rawJson: String): List<ClassroomMeetCourse> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomMeetCourse>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val meetUrl = o.optString("meetUrl").trim()
                val courseUrl = o.optString("courseUrl").trim()
                val name = o.optString("courseName").trim()
                if (meetUrl.isEmpty() || name.isEmpty()) continue
                val id = "MEET_${courseUrl.hashCode()}"
                if (!seen.add(id)) continue
                result.add(
                    ClassroomMeetCourse(
                        id = id,
                        courseName = name,
                        meetUrl = meetUrl,
                        courseUrl = courseUrl,
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun parseAnnouncementsJson(rawJson: String): List<ClassroomAnnouncement> {
        val clean = unwrapJsString(rawJson)
        if (clean.isBlank() || clean == "null") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            val result = ArrayList<ClassroomAnnouncement>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val courseName = o.optString("courseName").trim()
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
                    val aTitle = ao.optString("title").trim()
                    if (aUrl.isEmpty()) continue
                    attachments.add(
                        ClassroomAttachment(
                            title = aTitle.ifEmpty { guessAttachmentTitle(aUrl) },
                            url = aUrl,
                            type = detectAttachmentType(aUrl, aTitle),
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

    private fun unwrapJsString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrDefault(trimmed)
        }
        return trimmed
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
}
