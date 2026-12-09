package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/** Обліковий запис, під яким відкрито застосунок. */
@Immutable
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

/** Дитина, за якою батько бачить щоденник. */
@Immutable
data class ChildInfo(
    val id: String,
    val name: String,
    val className: String,
    val schoolName: String,
)

@Immutable
data class Lesson(
    val id: Int,
    val number: Int,
    val timeStart: String,
    val timeEnd: String,
    val subject: String,
    val room: String,
    val teacher: String,
    val topic: String,
    /**
     * Домашнє завдання, яке ВИДАЛИ на цьому уроці.
     *
     * Доменне правило School Today: `lesson.homework` завжди стосується
     * наступного уроку цього ж предмета (`L_i` -> `L_{i+1}`), а не самого `L_i`.
     * Тому «здати на цей урок» — це `L_{i-1}.homework`, яке обчислює щоденник.
     */
    val homework: String? = null,
    /** Домашнє завдання, яке треба здати саме на цей урок (`L_{i-1}.homework`). */
    val homeworkDue: String? = null,
    /** Оцінка за урок (бейдж). */
    val grade: String? = null,
    /** Тип оцінки (напр. «За домашнє завдання»). */
    val gradeType: String? = null,
    /** Дата оцінки. */
    val gradeDate: LocalDate? = null,
    /** Відвідуваність: true = присутній, false = відсутній, null = не відомо. */
    val isPresent: Boolean? = null,
    val isCancelled: Boolean = false,
    /** Зауваження / нотатка вчителя з уроку. */
    val remark: String? = null,
    /** Дата уроку ( LocalDate сервера, якщо є ). */
    val date: LocalDate? = null,
)

@Immutable
data class DaySchedule(
    val date: LocalDate,
    val dayOfWeekName: String,
    val lessons: List<Lesson>,
)

/** Одна оцінка з щоденника; тип і тема необов'язкові. */
@Immutable
data class MarkEntry(
    val id: String,
    val value: String,
    val type: String? = null,
    val topic: String? = null,
    val comment: String? = null,
    val date: LocalDate? = null,
)

/**
 * Предмет у межах одного семестру: середній бал, пропуски й самі оцінки.
 * Сервер віддає семестри своїми ID, тому період тут — не enum, а число.
 */
@Immutable
data class DisciplineDiary(
    val id: Int,
    val subject: String,
    val periodId: Int,
    val teacher: String? = null,
    val averageMark: String? = null,
    val missedLessons: Int = 0,
    val marks: List<MarkEntry> = emptyList(),
    /** Відвідуваність як частка 0..1 — так її віддає сервер (`PresenceProgress`). */
    val presenceProgress: Double? = null,
    /** Відвідуваність у вигляді сервера (напр. «92%») — для підпису. */
    val presence: String? = null,
) {
    /** Числові оцінки — для середнього бала й тону бейджа. */
    val numericMarks: List<Int>
        get() = marks.mapNotNull { it.value.trim().toIntOrNull() }
}

/** Період навчання для перемикача: потрібні лише ID і назва. */
interface NamedPeriod {
    val id: Int
    val name: String
}

/** Семестр (або рік) у тому вигляді, як його називає школа. */
@Immutable
data class StudyPeriod(override val id: Int, override val name: String) : NamedPeriod

/** Усе, що потрібно екрану щоденника: семестри та оцінки за кожен із них. */
@Immutable
data class DiarySnapshot(
    val periods: List<StudyPeriod>,
    val currentPeriodId: Int?,
    val entries: List<DisciplineDiary>,
    /** Сервер приховав середній бал для батьків і учнів. */
    val hideAverage: Boolean = false,
    /** Бал накопичуваний, а не зважений — тоді підпис в інший. */
    val isAccumulating: Boolean = false,
) {
    fun forPeriod(periodId: Int): List<DisciplineDiary> = entries.filter { it.periodId == periodId }
}

@Immutable
data class HomeworkItem(
    val id: String,
    val subject: String,
    val task: String,
    val dueDate: LocalDate,
    val teacher: String,
    val isCompleted: Boolean = false,
)

/** Однокласник у списку класу. */
@Immutable
data class Classmate(
    val id: Int,
    val name: String,
    /** Дитина цього акаунта — її підсвічуємо в списку. */
    val isMine: Boolean = false,
    /** Дата народження (накопичується з API). */
    val birthday: LocalDate? = null,
    val avatarUrl: String? = null,
)

/** Вчитель класу (з API або розкладу). */
@Immutable
data class ClassTeacher(
    val id: Int = 0,
    val name: String,
    val role: String = "",
    val avatarUrl: String? = null,
)

/** Клас, у якому навчається обрана дитина. */
@Immutable
data class SchoolClass(
    val id: Int,
    val name: String,
    val pupils: List<Classmate>,
    val teachers: List<ClassTeacher> = emptyList(),
)

/** Учаaleч/дитина у списку зв’язаних користувачів. */
@Immutable
data class RemotePupil(
    val id: Int,
    val name: String,
    val className: String = "",
    /** Дата народження (накопичується з API). */
    val birthday: LocalDate? = null,
    val avatarUrl: String? = null,
)

/** Оголошення або новина школи. */
@Immutable
data class NewsItem(
    val id: Int,
    val title: String,
    val message: String,
    val author: String,
    val published: LocalDate?,
    val isNew: Boolean = false,
    val imageUrls: List<String> = emptyList(),
)

/** Реакція на повідомлення класної стіни (назва — емодзі або текст). */
@Immutable
data class ClassReaction(
    val name: String,
    val count: Int,
)

/** Повідомлення класної стіни. */
@Immutable
data class ClassMessage(
    val id: Int,
    val header: String,
    val message: String,
    val sender: String,
    val created: LocalDate?,
    val isLesson: Boolean,
    val reactions: List<ClassReaction>,
    val attachments: Int,
)

/** Один запис у «Заохоченнях»: бал за урок, активність чи поведінку. */
@Immutable
data class RewardEntry(
    val title: String,
    val points: Double,
    val date: LocalDate?,
    val author: String = "",
    val comment: String = "",
)

/** Група заохочень (бали за уроки або тип активності). */
@Immutable
data class RewardGroup(
    /** Порожня назва — це група «Бали за уроки», підпис дає UI. */
    val name: String,
    val entries: List<RewardEntry>,
) {
    val total: Double get() = entries.sumOf { it.points }
}

/** Усі заохочення дитини. */
@Immutable
data class RewardsSnapshot(val groups: List<RewardGroup>) {
    val total: Double get() = groups.sumOf { it.total }
}

/** Форматує дату народження українською: «15.12.2010». */
fun formatBirthday(date: LocalDate?): String? {
    if (date == null) return null
    return "${date.dayOfMonth}.${date.monthValue}.${date.year}"
}
