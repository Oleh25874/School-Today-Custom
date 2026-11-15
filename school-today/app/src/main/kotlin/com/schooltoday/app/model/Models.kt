package com.schooltoday.app.model

import java.time.LocalDate

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val roleName: String,
    val schoolName: String,
    val className: String,
    val children: List<ChildInfo> = emptyList(),
    val selectedChildId: String? = null,
)

data class ChildInfo(
    val id: String,
    val name: String,
    val className: String,
    val schoolName: String,
)

data class Lesson(
    val id: Int,
    val number: Int,
    val timeStart: String,
    val timeEnd: String,
    val subject: String,
    val room: String,
    val teacher: String,
    val topic: String,
    val homework: String? = null,
    val isCancelled: Boolean = false,
)

data class DaySchedule(
    val date: LocalDate,
    val dayOfWeekName: String,
    val lessons: List<Lesson>,
)

enum class MarkType(val title: String) {
    Current("Поточна"),
    Thematic("Тематична"),
    Control("Контрольна"),
    Independent("Самостійна"),
    Semester("Семестрова"),
}

data class MarkEntry(
    val id: String,
    val value: String,
    val date: LocalDate,
    val type: MarkType,
    val topic: String? = null,
)

data class DisciplineDiary(
    val id: Int,
    val subject: String,
    val teacher: String,
    val averageMark: Double,
    val missedLessons: Int,
    val marks: List<MarkEntry>,
)

enum class Period(val title: String) {
    FirstSemester("I семестр"),
    SecondSemester("II семестр"),
    Year("Річна"),
}

data class HomeworkItem(
    val id: String,
    val subject: String,
    val task: String,
    val dueDate: LocalDate,
    val isCompleted: Boolean = false,
    val teacher: String,
)
