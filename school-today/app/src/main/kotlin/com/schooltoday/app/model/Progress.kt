package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/** Група оцінок за якістю: відмінно, добре, задовільно, низько. */
enum class MarkBucket { Excellent, Good, Fair, Low, Other }

/**
 * Класифікує оцінку за 12-бальною шкалою. Нечислові значення («Н», «—») —
 * це [MarkBucket.Other]: у школах їх не рахують у середньому.
 */
fun markBucketOf(value: String): MarkBucket = when (value.trim().toIntOrNull()) {
    null -> MarkBucket.Other
    in 10..12 -> MarkBucket.Excellent
    in 7..9 -> MarkBucket.Good
    in 4..6 -> MarkBucket.Fair
    else -> MarkBucket.Low
}

/** Група якості для середнього бала — та сама шкала, що й для оцінок. */
fun bucketOfAverage(average: Double): MarkBucket = when {
    average >= 10 -> MarkBucket.Excellent
    average >= 7 -> MarkBucket.Good
    average >= 4 -> MarkBucket.Fair
    else -> MarkBucket.Low
}

/** Кількість оцінок одного типу (відмінно, добре…). */
@Immutable
data class MarkBucketCount(val bucket: MarkBucket, val count: Int)

/** Підказка для «прикордонного» предмета: скільки високих оцінок треба до наступного цілого балу. */
@Immutable
data class BorderlineHint(
    val targetGrade: Int,
    val neededMark: Int,
    val neededCount: Int,
)

/** Успішність за одним предметом у семестрі. */
@Immutable
data class SubjectProgress(
    val id: Int,
    val periodId: Int,
    val subject: String,
    /** Середній бал: null, якщо оцінок ще немає або сервер їх приховав. */
    val average: Double? = null,
    /** Текстовий середній бал — так його надіслав сервер. */
    val averageLabel: String = "",
    val marksCount: Int = 0,
    val buckets: List<MarkBucketCount> = emptyList(),
    /** Відвідуваність як частка 0..1. */
    val attendance: Double? = null,
    val attendanceLabel: String = "",
    val missedCount: Int = 0,
    /** Зміна середнього балу за останні 14 днів (+0.3 / -0.2), null якщо змін немає. */
    val trend14d: Double? = null,
    /** Не null, якщо предмет на межі округлення вгору (.25..49). */
    val borderline: BorderlineHint? = null,
)

/** Зведена успішність за семестр: предмети, розподіл оцінок і підсумки. */
@Immutable
data class ProgressSnapshot(
    val periods: List<StudyPeriod> = emptyList(),
    val currentPeriodId: Int? = null,
    val subjects: List<SubjectProgress> = emptyList(),
    /** Розподіл усіх оцінок періоду за групами якості. */
    val buckets: List<MarkBucketCount> = emptyList(),
    val average: Double? = null,
    val averageLabel: String = "—",
    val marksCount: Int = 0,
    val missedCount: Int = 0,
    val attendance: Double? = null,
    val hideAverage: Boolean = false,
    val isAccumulating: Boolean = false,
)

/**
 * Перетворює щоденник на аналітику: середні бали, розподіл оцінок і
 * відвідуваність. Усе рахуємо з того, що сервер уже прислала, — жодного
 * додаткового запиту.
 */
fun DiarySnapshot.toProgress(): ProgressSnapshot {
    val subjects = entries.map { entry ->
        val numericMarks = entry.numericMarks
        val serverAverage = entry.averageMark.parseAverage()
        val average = serverAverage
            ?: numericMarks.takeIf { it.isNotEmpty() }?.average()
        val attendance = entry.presenceProgress.normalizePresence()
        val trend14d = computeTrend14d(entry.marks, average)
        val borderline = if (average != null && isBorderlineAverage(average)) {
            calculateGradePushHint(numericMarks)
        } else {
            null
        }

        SubjectProgress(
            id = entry.id,
            periodId = entry.periodId,
            subject = entry.subject,
            average = average,
            averageLabel = entry.averageMark?.takeIf { it.isNotBlank() }
                ?: average?.let { formatMark(it) }
                ?: "",
            marksCount = numericMarks.size,
            buckets = entry.marks
                .map { markBucketOf(it.value) }
                .groupingBy { it }
                .eachCount()
                .map { (bucket, count) -> MarkBucketCount(bucket, count) }
                .sortedByDescending { it.count },
            attendance = attendance,
            attendanceLabel = entry.presence?.takeIf { it.isNotBlank() }
                ?: attendance?.let { formatPercent(it) }
                ?: "",
            missedCount = entry.missedLessons,
            trend14d = trend14d,
            borderline = borderline,
        )
    }

    val marksCount = subjects.sumOf { it.marksCount }
    // Середній за період: важимо середні предметів кількістю оцінок у них.
    val weighted = subjects.filter { it.average != null && it.marksCount > 0 }
    val average = when {
        weighted.isNotEmpty() ->
            weighted.sumOf { (it.average ?: 0.0) * it.marksCount } / weighted.sumOf { it.marksCount }
        subjects.any { it.average != null } ->
            subjects.mapNotNull { it.average }.average()
        else -> null
    }

    val attendanceValues = subjects.mapNotNull { it.attendance }

    return ProgressSnapshot(
        periods = periods,
        currentPeriodId = currentPeriodId,
        subjects = subjects,
        buckets = subjects.flatMap { it.buckets }
            .groupingBy { it.bucket }
            .eachCount()
            .map { (bucket, count) -> MarkBucketCount(bucket, count) }
            .sortedByDescending { it.count },
        average = average,
        averageLabel = average?.let { formatMark(it) } ?: "—",
        marksCount = marksCount,
        missedCount = subjects.sumOf { it.missedCount },
        attendance = attendanceValues.takeIf { it.isNotEmpty() }?.average(),
        hideAverage = hideAverage,
        isAccumulating = isAccumulating,
    )
}

/** «10,5», «10.50» — усі варіанти, які може надіслати сервер. */
private fun String?.parseAverage(): Double? = this?.trim()
    ?.replace(',', '.')
    ?.toDoubleOrNull()

/**
 * `PresenceProgress` приходить часткою (0..1). Якщо сервер рахує у відсотках,
 * значення буде більше 1 — тоді ділимо на 100.
 */
private fun Double?.normalizePresence(): Double? = this?.let {
    when {
        it < 0 -> null
        it > 1.0 -> (it / 100.0).coerceIn(0.0, 1.0)
        else -> it
    }
}

private fun formatMark(value: Double): String =
    String.format(Locale.forLanguageTag("uk"), "%.1f", value)

private fun formatPercent(value: Double): String =
    String.format(Locale.forLanguageTag("uk"), "%.0f%%", value * 100)

/**
 * Рахує зміну середнього балу за останні 14 днів.
 * Повертає null, якщо за 14 днів не було нових оцінок або не було оцінок до цього.
 */
fun computeTrend14d(marks: List<MarkEntry>, currentAvg: Double?): Double? {
    if (currentAvg == null) return null
    val cutoff = LocalDate.now().minusDays(14)
    val datedNumeric = marks.mapNotNull { m ->
        val num = m.value.trim().toIntOrNull() ?: return@mapNotNull null
        val d = m.date ?: return@mapNotNull null
        d to num
    }
    val before = datedNumeric.filter { it.first.isBefore(cutoff) }.map { it.second }
    val recent = datedNumeric.filter { !it.first.isBefore(cutoff) }
    if (before.isEmpty() || recent.isEmpty()) return null
    val delta = currentAvg - before.average()
    return if (abs(delta) >= 0.05) delta else null
}

/** Прикордонний бал: дробова частина у [0.25, 0.50) і є куди рости (< 12). */
fun isBorderlineAverage(average: Double): Boolean {
    val base = floor(average).toInt()
    if (base >= 12) return false
    val frac = average - base
    return frac >= 0.25 && frac < 0.50
}

/**
 * Рахує, скільки мінімум високих оцінок потрібно, щоб «витягнути» бал
 * на межу округлення `floor(avg) + 0.5` (наприклад, з 9.45 до 9.50 → 10).
 */
fun calculateGradePushHint(numericMarks: List<Int>): BorderlineHint? {
    if (numericMarks.isEmpty()) return null
    val currentAvg = numericMarks.average()
    val base = floor(currentAvg).toInt()
    val targetGrade = if (currentAvg - base >= 0.5) base + 2 else base + 1
    if (targetGrade > 12) return null
    val threshold = targetGrade - 0.5
    val sum = numericMarks.sum().toDouble()
    val count = numericMarks.size

    for (n in 1..5) {
        for (mark in listOf(10, 11, 12)) {
            if (mark < targetGrade) continue
            val newAvg = (sum + n * mark) / (count + n)
            if (newAvg + 1e-9 >= threshold) {
                return BorderlineHint(
                    targetGrade = targetGrade,
                    neededMark = mark,
                    neededCount = n,
                )
            }
        }
    }
    return null
}

/** Прогнозований середній бал після підстановки уявних оцінок. */
fun simulateAverage(numericMarks: List<Int>, addedMarks: List<Int>): Double? {
    val totalCount = numericMarks.size + addedMarks.size
    if (totalCount == 0) return null
    return (numericMarks.sum() + addedMarks.sum()).toDouble() / totalCount
}
