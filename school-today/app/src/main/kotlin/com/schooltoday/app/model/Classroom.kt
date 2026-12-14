package com.schooltoday.app.model

import androidx.compose.runtime.Immutable

enum class ClassroomTab(val urlPath: String) {
    ASSIGNED("https://classroom.google.com/a/not-turned-in/all"),
    MISSING("https://classroom.google.com/a/missing/all"),
    DONE("https://classroom.google.com/a/turned-in/all"),
}

enum class CourseSectionTab {
    STREAM,
    CLASSWORK,
}

enum class StreamPostType {
    ANNOUNCEMENT,
    ASSIGNMENT,
}

enum class ClassroomAttachmentType {
    SLIDES,
    DOCS,
    PDF,
    FORM,
    VIDEO,
    IMAGE,
    LINK,
}

@Immutable
data class ClassroomAttachment(
    val title: String,
    val url: String,
    val type: ClassroomAttachmentType,
    val thumbnailUrl: String = "",
)

@Immutable
data class ClassroomCourse(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val teacherName: String = "",
    val courseUrl: String,
    val meetUrl: String = "",
    val bannerColorIndex: Int = 0,
)

@Immutable
data class StreamPost(
    val id: String,
    val courseId: String,
    val type: StreamPostType,
    val author: String,
    val dateText: String,
    val title: String = "",
    val text: String = "",
    val assignmentUrl: String = "",
    val status: ClassroomTab? = null,
    val imageUrls: List<String> = emptyList(),
    val attachments: List<ClassroomAttachment> = emptyList(),
)

@Immutable
data class ClassroomAssignment(
    val id: String,
    val title: String,
    val courseName: String,
    val courseId: String = "",
    val publishedDate: String = "",
    val dueText: String = "",
    val pointsText: String = "",
    val url: String,
    val tab: ClassroomTab,
    val description: String = "",
    val attachments: List<ClassroomAttachment> = emptyList(),
)
