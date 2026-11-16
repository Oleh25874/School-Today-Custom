package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/**
 * Період навчання з датами. Звичайного [StudyPeriod] (лише id і назва)
 * не вистачає там, де записи фільтруються за семестром.
 */
@Immutable
data class PeriodRange(
    override val id: Int,
    override val name: String,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
) : NamedPeriod {
    fun contains(date: LocalDate?): Boolean {
        val day = date ?: return false
        return (start == null || !day.isBefore(start)) && (end == null || !day.isAfter(end))
    }
}

/** День відвідування: чи був учень, причина пропуску й коментар. */
@Immutable
data class AttendanceDay(
    val date: LocalDate,
    val isPresent: Boolean,
    /** Назва причини пропуску («Хвороба», «За батьками» тощо). */
    val absenceType: String? = null,
    val comment: String? = null,
    val isOnline: Boolean = false,
    /** Часи входу в школу — «8:15», «8:32». */
    val attendanceTimes: List<String> = emptyList(),
)

/** Відвідуваність за весь період. */
@Immutable
data class AttendanceSnapshot(
    val periods: List<PeriodRange> = emptyList(),
    val days: List<AttendanceDay> = emptyList(),
)

/** Тип документа: «Табель», «Довідка», «Зауваження». */
@Immutable
data class ReportTypeOption(
    val id: Int,
    val name: String,
)

/** Документ школи: табель, довідка, зауваження вчителя. */
@Immutable
data class SchoolReport(
    val id: Int,
    val date: LocalDate? = null,
    /** ID типу документа — за ним фільтруємо список. */
    val reportTypeId: Int = 0,
    val typeName: String = "",
    val additionalData: String? = null,
    val author: String = "",
    val message: String = "",
    /** 0 — звичайний, 1 — критичний (позначається кольором). */
    val severity: Int = 0,
    val attachments: Int = 0,
)

/** Список документів школи з фільтрами за типом і семестром. */
@Immutable
data class ReportsSnapshot(
    val periods: List<PeriodRange> = emptyList(),
    val reportTypes: List<ReportTypeOption> = emptyList(),
    val reports: List<SchoolReport> = emptyList(),
)
