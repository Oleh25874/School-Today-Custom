package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import kotlin.math.floor

/**
 * Округляє дробовий бал за стандартною українською шкільною формулою
 * (≥ 0.5 вгору) у межах 12-бальної шкали.
 */
fun roundHalfUpSchool(value: Double): Int =
    floor(value + 0.5 + 1e-9).toInt().coerceIn(1, 12)

/**
 * Точне цілочисельне округлення середнього арифметичного оцінок (≥ 0.5 вгору)
 * без похибок рухомої коми. Повертає null, якщо список порожній.
 */
fun roundHalfUpAverage(marks: List<Int>): Int? {
    if (marks.isEmpty()) return null
    val sum = marks.sum()
    val count = marks.size
    return ((2 * sum + count) / (2 * count)).coerceIn(1, 12)
}

/** Чи є оцінка тематичною за типом роботи. */
fun isThematicMark(entry: MarkEntry): Boolean =
    entry.type?.contains("тематичн", ignoreCase = true) == true

/** Витягує числові тематичні оцінки (1–12) зі списку оцінок семестру. */
fun extractThematicMarks(marks: List<MarkEntry>): List<Int> =
    marks.asSequence()
        .filter(::isThematicMark)
        .mapNotNull { it.value.trim().toIntOrNull()?.takeIf { v -> v in 1..12 } }
        .toList()

/** Підсумкові оцінки предмета, знайдені в архіві табелів. */
@Immutable
data class SubjectReportCardMarks(
    val firstSemester: Int? = null,
    val secondSemester: Int? = null,
    val sourceName: String? = null,
)

private val YearRegex = Regex("(20\\d{2})")
private val SecondSemesterRegex = Regex("(?i)(?<![ivx])(?:ii|2(?:-?й)?|друг\\p{L}*)\\s*сем")
private val FirstSemesterRegex = Regex("(?i)(?<![ivx])(?:i|1(?:-?й)?|перш\\p{L}*)\\s*сем")

private fun isSecondSemesterLabel(label: String): Boolean =
    SecondSemesterRegex.containsMatchIn(label)

private fun isFirstSemesterLabel(label: String): Boolean =
    !isSecondSemesterLabel(label) && FirstSemesterRegex.containsMatchIn(label)

private fun EvaluationDocument.recencySortKey(): Long {
    val namedYear = YearRegex.find(name)?.groupValues?.get(1)?.toIntOrNull()
    val year = namedYear ?: date?.year ?: 0
    return year * 10_000L + (date?.dayOfYear ?: 0)
}

private fun String?.parseGrade1To12(): Int? =
    this?.trim()?.toIntOrNull()?.takeIf { it in 1..12 }

/**
 * Шукає оцінки за I та II семестр для вибраного предмета у [EvaluationSnapshot],
 * починаючи з найсвіжішого документа за навчальним роком/датою.
 */
fun extractSubjectReportCardMarks(
    snapshot: EvaluationSnapshot?,
    subjectId: Int,
    subjectName: String,
): SubjectReportCardMarks {
    if (snapshot == null || snapshot.documents.isEmpty()) return SubjectReportCardMarks()

    val normalizedTarget = subjectName.trim().lowercase()
    val sortedDocs = snapshot.documents.sortedByDescending { it.recencySortKey() }

    var firstSem: Int? = null
    var secondSem: Int? = null
    var sourceName: String? = null

    for (doc in sortedDocs) {
        if (doc.kind == EvaluationKind.Certificate || doc.kind == EvaluationKind.TimesheetYear) {
            continue
        }
        val row = doc.rows.firstOrNull { subjectId > 0 && it.disciplineId == subjectId }
            ?: doc.rows.firstOrNull {
                normalizedTarget.isNotEmpty() && it.subject.trim().lowercase() == normalizedTarget
            }
            ?: continue

        when (doc.kind) {
            EvaluationKind.Timesheet -> {
                val mark = row.values.values.firstOrNull().parseGrade1To12() ?: continue
                when {
                    isSecondSemesterLabel(doc.name) && secondSem == null -> {
                        secondSem = mark
                        if (sourceName == null) sourceName = doc.name
                    }
                    isFirstSemesterLabel(doc.name) && firstSem == null -> {
                        firstSem = mark
                        if (sourceName == null) sourceName = doc.name
                    }
                }
            }
            EvaluationKind.Evaluation, EvaluationKind.EvaluationYear -> {
                var matchedInDoc = false
                for (col in doc.columns) {
                    val mark = row.values[col.typeId].parseGrade1To12() ?: continue
                    when {
                        isSecondSemesterLabel(col.name) && secondSem == null -> {
                            secondSem = mark
                            matchedInDoc = true
                        }
                        isFirstSemesterLabel(col.name) && firstSem == null -> {
                            firstSem = mark
                            matchedInDoc = true
                        }
                    }
                }
                if (matchedInDoc && sourceName == null) {
                    sourceName = doc.name
                }
            }
            EvaluationKind.Certificate, EvaluationKind.TimesheetYear -> Unit
        }

        if (firstSem != null && secondSem != null) break
    }

    return SubjectReportCardMarks(
        firstSemester = firstSem,
        secondSemester = secondSem,
        sourceName = sourceName,
    )
}

/** Прогноз семестрової оцінки за тематичними оцінками. */
@Immutable
data class SemesterForecast(
    val exactAverage: Double,
    val roundedGrade: Int,
)

/** Рахує прогноз семестрової оцінки як середнє арифметичне тематичних з округленням ≥ 0.5 вгору. */
fun calculateSemesterForecast(thematicMarks: List<Int>): SemesterForecast? {
    val rounded = roundHalfUpAverage(thematicMarks) ?: return null
    val exact = thematicMarks.sum().toDouble() / thematicMarks.size
    return SemesterForecast(exactAverage = exact, roundedGrade = rounded)
}

/** Прогноз річної оцінки за двома семестрами. */
@Immutable
data class AnnualForecast(
    val exactAverage: Double,
    val roundedGrade: Int,
)

/** Рахує прогноз річної оцінки як середнє арифметичне I та II семестру з округленням ≥ 0.5 вгору. */
fun calculateAnnualForecast(firstSemester: Int, secondSemester: Int): AnnualForecast {
    val exact = (firstSemester + secondSemester) / 2.0
    val rounded = ((firstSemester + secondSemester + 1) / 2).coerceIn(1, 12)
    return AnnualForecast(exactAverage = exact, roundedGrade = rounded)
}

/** Статус досягнення бажаної річної оцінки. */
enum class AnnualGoalStatus {
    MissingFirstSemester,
    AlreadyAchieved,
    Achievable,
    Impossible,
}

/** Причина математичної недосяжності цілі. */
enum class GoalImpossibleReason {
    SecondSemesterExceedsMax,
    ThematicUnreachable,
}

/** Результат зворотного калькулятора «Ціль на річну». */
@Immutable
data class AnnualGoalResult(
    val status: AnnualGoalStatus,
    val targetAnnualGrade: Int,
    val requiredSecondSemester: Int? = null,
    val neededThematicCount: Int = 0,
    val neededThematicMark: Int? = null,
    val maxPossibleAnnual: Int? = null,
    val impossibleReason: GoalImpossibleReason? = null,
)

/**
 * Зворотний калькулятор: визначає мінімальну потрібну оцінку за II семестр
 * та мінімальну кількість і значення наступних тематичних для досягнення
 * [targetAnnualGrade].
 */
fun calculateAnnualGoal(
    firstSemester: Int?,
    currentThematicMarks: List<Int>,
    targetAnnualGrade: Int,
    maxAdditionalThematics: Int = 10,
): AnnualGoalResult {
    if (firstSemester == null) {
        return AnnualGoalResult(
            status = AnnualGoalStatus.MissingFirstSemester,
            targetAnnualGrade = targetAnnualGrade,
        )
    }

    val rawRequiredSem2 = 2 * targetAnnualGrade - firstSemester - 1
    if (rawRequiredSem2 > 12) {
        return AnnualGoalResult(
            status = AnnualGoalStatus.Impossible,
            targetAnnualGrade = targetAnnualGrade,
            requiredSecondSemester = rawRequiredSem2,
            maxPossibleAnnual = calculateAnnualForecast(firstSemester, 12).roundedGrade,
            impossibleReason = GoalImpossibleReason.SecondSemesterExceedsMax,
        )
    }

    val reqSem2 = rawRequiredSem2.coerceAtLeast(1)
    val currentSem2Rounded = roundHalfUpAverage(currentThematicMarks)
    if (currentSem2Rounded != null && currentSem2Rounded >= reqSem2) {
        return AnnualGoalResult(
            status = AnnualGoalStatus.AlreadyAchieved,
            targetAnnualGrade = targetAnnualGrade,
            requiredSecondSemester = reqSem2,
        )
    }

    if (currentThematicMarks.isEmpty()) {
        return AnnualGoalResult(
            status = AnnualGoalStatus.Achievable,
            targetAnnualGrade = targetAnnualGrade,
            requiredSecondSemester = reqSem2,
            neededThematicCount = 1,
            neededThematicMark = reqSem2,
        )
    }

    val currentSum = currentThematicMarks.sum()
    val currentCount = currentThematicMarks.size
    val thresholdMultiplier = 2 * reqSem2 - 1

    for (k in 1..maxAdditionalThematics) {
        for (mark in 1..12) {
            if (2 * (currentSum + k * mark) >= thresholdMultiplier * (currentCount + k)) {
                return AnnualGoalResult(
                    status = AnnualGoalStatus.Achievable,
                    targetAnnualGrade = targetAnnualGrade,
                    requiredSecondSemester = reqSem2,
                    neededThematicCount = k,
                    neededThematicMark = mark,
                )
            }
        }
    }

    return AnnualGoalResult(
        status = AnnualGoalStatus.Impossible,
        targetAnnualGrade = targetAnnualGrade,
        requiredSecondSemester = reqSem2,
        maxPossibleAnnual = calculateAnnualForecast(firstSemester, 12).roundedGrade,
        impossibleReason = GoalImpossibleReason.ThematicUnreachable,
    )
}
