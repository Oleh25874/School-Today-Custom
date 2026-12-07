package com.schooltoday.app.model

import androidx.compose.runtime.Immutable

enum class ClassroomTab(val urlPath: String) {
    ASSIGNED("https://classroom.google.com/a/not-turned-in/all"),
    MISSING("https://classroom.google.com/a/missing/all"),
    DONE("https://classroom.google.com/a/turned-in/all"),
    ANNOUNCEMENTS("https://classroom.google.com/u/0/h"),
    MEET("https://classroom.google.com/u/0/h"),
}

enum class AnnouncementCategory {
    SCHEDULE_CHANGE,
    HOMEWORK,
    GENERAL,
}

enum class ClassroomAttachmentType {
    SLIDES,
    DOCS,
    PDF,
    FORM,
    VIDEO,
    LINK,
}

@Immutable
data class ClassroomAttachment(
    val title: String,
    val url: String,
    val type: ClassroomAttachmentType,
)

@Immutable
data class ClassroomAssignment(
    val id: String,
    val title: String,
    val courseName: String,
    val dueText: String,
    val url: String,
    val tab: ClassroomTab,
    val description: String = "",
    val attachments: List<ClassroomAttachment> = emptyList(),
)

@Immutable
data class ClassroomMeetCourse(
    val id: String,
    val courseName: String,
    val meetUrl: String,
    val courseUrl: String,
)

@Immutable
data class ClassroomAnnouncement(
    val id: String,
    val courseName: String,
    val author: String,
    val dateText: String,
    val text: String,
    val category: AnnouncementCategory,
    val courseUrl: String,
    val attachments: List<ClassroomAttachment> = emptyList(),
)
