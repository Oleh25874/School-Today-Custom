package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/** Рід документа в архіві: табель за семестр/рік, свідоцтво, відомість оцінок. */
enum class EvaluationKind {
    Timesheet,
    TimesheetYear,
    Certificate,
    Evaluation,
    EvaluationYear,
}

/** Колонка оцінок у табелі: тип підсумкової оцінки (I семестр, II семестр, річна…). */
@Immutable
data class EvaluationColumn(
    val typeId: Int,
    val name: String,
)

/** Один предмет у табелі: назва й оцінки за кожну колонку. */
@Immutable
data class EvaluationRow(
    val disciplineId: Int,
    val subject: String,
    /** `typeId ->` оцінка; для табеля-семестру одна колонка з `typeId = 0`. */
    val values: Map<Int, String> = emptyMap(),
    val comment: String? = null,
)

/**
 * Документ із архіву «Табелі й свідоцтва»: семестровий чи річний табель,
 * свідоцтво або відомість досягнень за навчальний рік.
 */
@Immutable
data class EvaluationDocument(
    val id: Int,
    val name: String,
    val kind: EvaluationKind,
    val isSigned: Boolean = false,
    val date: LocalDate? = null,
    val columns: List<EvaluationColumn> = emptyList(),
    val rows: List<EvaluationRow> = emptyList(),
) {
    /** Перша непорожня оцінка — для превʼю в списку. */
    val previewMark: String?
        get() = rows.firstNotNullOfOrNull { row ->
            row.values.values.firstOrNull { it.isNotBlank() }
        }
}

/** Архів табелів і свідоцтв учня за всі навчальні роки. */
@Immutable
data class EvaluationSnapshot(
    val documents: List<EvaluationDocument> = emptyList(),
)
