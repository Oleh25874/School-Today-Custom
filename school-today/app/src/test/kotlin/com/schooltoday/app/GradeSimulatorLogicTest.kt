package com.schooltoday.app

import com.schooltoday.app.model.AnnualGoalStatus
import com.schooltoday.app.model.EvaluationColumn
import com.schooltoday.app.model.EvaluationDocument
import com.schooltoday.app.model.EvaluationKind
import com.schooltoday.app.model.EvaluationRow
import com.schooltoday.app.model.EvaluationSnapshot
import com.schooltoday.app.model.GoalImpossibleReason
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.calculateAnnualForecast
import com.schooltoday.app.model.calculateAnnualGoal
import com.schooltoday.app.model.calculateSemesterForecast
import com.schooltoday.app.model.extractSubjectReportCardMarks
import com.schooltoday.app.model.extractThematicMarks
import com.schooltoday.app.model.roundHalfUpSchool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class GradeSimulatorLogicTest {

    @Test
    fun `roundHalfUpSchool rounds half up at boundary x_50 vs x_49`() {
        assertEquals(9, roundHalfUpSchool(9.49))
        assertEquals(10, roundHalfUpSchool(9.50))
        assertEquals(8, roundHalfUpSchool(8.499))
        assertEquals(9, roundHalfUpSchool(8.50))
        assertEquals(12, roundHalfUpSchool(11.50))
        assertEquals(1, roundHalfUpSchool(1.0))
    }

    @Test
    fun `calculateSemesterForecast handles empty, exact and boundary averages`() {
        assertNull(calculateSemesterForecast(emptyList()))

        val halfUp = calculateSemesterForecast(listOf(9, 10))
        assertNotNull(halfUp)
        assertEquals(9.5, halfUp!!.exactAverage, 1e-6)
        assertEquals(10, halfUp.roundedGrade)

        val belowHalf = calculateSemesterForecast(listOf(9, 9, 10))
        assertEquals(9.333333, belowHalf!!.exactAverage, 1e-4)
        assertEquals(9, belowHalf.roundedGrade)

        // Точна межа 9.49 (51×9 + 49×10 = 949 / 100) vs 9.50 (50×9 + 50×10 = 950 / 100)
        val marks949 = List(51) { 9 } + List(49) { 10 }
        val marks950 = List(50) { 9 } + List(50) { 10 }
        assertEquals(9, calculateSemesterForecast(marks949)!!.roundedGrade)
        assertEquals(10, calculateSemesterForecast(marks950)!!.roundedGrade)
    }

    @Test
    fun `calculateAnnualForecast averages both semesters and rounds half up`() {
        val f1 = calculateAnnualForecast(9, 10)
        assertEquals(9.5, f1.exactAverage, 1e-6)
        assertEquals(10, f1.roundedGrade)

        val f2 = calculateAnnualForecast(10, 9)
        assertEquals(9.5, f2.exactAverage, 1e-6)
        assertEquals(10, f2.roundedGrade)

        val f3 = calculateAnnualForecast(8, 9)
        assertEquals(8.5, f3.exactAverage, 1e-6)
        assertEquals(9, f3.roundedGrade)

        val f4 = calculateAnnualForecast(9, 9)
        assertEquals(9.0, f4.exactAverage, 1e-6)
        assertEquals(9, f4.roundedGrade)

        val f5 = calculateAnnualForecast(7, 8)
        assertEquals(7.5, f5.exactAverage, 1e-6)
        assertEquals(8, f5.roundedGrade)
    }

    @Test
    fun `extractThematicMarks filters only thematic grades 1 to 12`() {
        val marks = listOf(
            MarkEntry(id = "1", value = "10", type = "Поточна"),
            MarkEntry(id = "2", value = "11", type = "Тематична"),
            MarkEntry(id = "3", value = "9", type = "Контрольна робота"),
            MarkEntry(id = "4", value = "12", type = "Тематична оцінка"),
            MarkEntry(id = "5", value = "Н", type = "Тематична"),
            MarkEntry(id = "6", value = "8", type = "тематичний контроль"),
        )
        assertEquals(listOf(11, 12, 8), extractThematicMarks(marks))
    }

    @Test
    fun `extractSubjectReportCardMarks distinguishes I and II semester and picks newest year`() {
        val snapshot = EvaluationSnapshot(
            documents = listOf(
                EvaluationDocument(
                    id = 1,
                    name = "I семестр / 2024/2025",
                    kind = EvaluationKind.Timesheet,
                    date = LocalDate.of(2024, 12, 20),
                    columns = listOf(EvaluationColumn(0, "Оцінка")),
                    rows = listOf(
                        EvaluationRow(disciplineId = 10, subject = "Алгебра", values = mapOf(0 to "7")),
                    ),
                ),
                EvaluationDocument(
                    id = 2,
                    name = "II семестр / 2025/2026",
                    kind = EvaluationKind.Timesheet,
                    date = LocalDate.of(2026, 5, 25),
                    columns = listOf(EvaluationColumn(0, "Оцінка")),
                    rows = listOf(
                        EvaluationRow(disciplineId = 10, subject = "Алгебра", values = mapOf(0 to "11")),
                    ),
                ),
                EvaluationDocument(
                    id = 3,
                    name = "I семестр / 2025/2026",
                    kind = EvaluationKind.Timesheet,
                    date = LocalDate.of(2025, 12, 24),
                    columns = listOf(EvaluationColumn(0, "Оцінка")),
                    rows = listOf(
                        EvaluationRow(disciplineId = 10, subject = "Алгебра", values = mapOf(0 to "10")),
                        EvaluationRow(disciplineId = 99, subject = "Фізика", values = mapOf(0 to "9")),
                    ),
                ),
            ),
        )

        val algebra = extractSubjectReportCardMarks(snapshot, subjectId = 10, subjectName = "Алгебра")
        assertEquals(10, algebra.firstSemester)
        assertEquals(11, algebra.secondSemester)

        // Fallback за назвою предмета, коли ID не співпав
        val physics = extractSubjectReportCardMarks(snapshot, subjectId = 555, subjectName = " фізика ")
        assertEquals(9, physics.firstSemester)
        assertNull(physics.secondSemester)
    }

    @Test
    fun `extractSubjectReportCardMarks supports multi-column EvaluationYear documents`() {
        val snapshot = EvaluationSnapshot(
            documents = listOf(
                EvaluationDocument(
                    id = 10,
                    name = "Відомість досягнень 2025/2026",
                    kind = EvaluationKind.EvaluationYear,
                    columns = listOf(
                        EvaluationColumn(1, "I семестр"),
                        EvaluationColumn(2, "II семестр"),
                        EvaluationColumn(3, "Річна"),
                    ),
                    rows = listOf(
                        EvaluationRow(
                            disciplineId = 42,
                            subject = "Історія України",
                            values = mapOf(1 to "8", 2 to "9", 3 to "9"),
                        ),
                    ),
                ),
            ),
        )

        val history = extractSubjectReportCardMarks(snapshot, subjectId = 42, subjectName = "Історія України")
        assertEquals(8, history.firstSemester)
        assertEquals(9, history.secondSemester)
        assertEquals("Відомість досягнень 2025/2026", history.sourceName)
    }

    @Test
    fun `calculateAnnualGoal covers missing, impossible, already achieved and multi-step goals`() {
        val missing = calculateAnnualGoal(null, listOf(10), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.MissingFirstSemester, missing.status)

        // 1 семестр = 6, ціль = 10 -> потрібно >= 13 у 2-му семестрі (неможливо)
        val impossibleSem2 = calculateAnnualGoal(6, listOf(10), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.Impossible, impossibleSem2.status)
        assertEquals(GoalImpossibleReason.SecondSemesterExceedsMax, impossibleSem2.impossibleReason)
        assertEquals(9, impossibleSem2.maxPossibleAnnual)

        // 1 семестр = 10, ціль = 10 -> вистачить 9 у 2-му семестрі; тематичні [9, 9] вже дають 9
        val achieved = calculateAnnualGoal(10, listOf(9, 9), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.AlreadyAchieved, achieved.status)
        assertEquals(9, achieved.requiredSecondSemester)

        // Порожні тематичні: 1 сем. = 9, ціль = 10 -> треба 10 у 2-му, тобто 1×10
        val emptyThematic = calculateAnnualGoal(9, emptyList(), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.Achievable, emptyThematic.status)
        assertEquals(10, emptyThematic.requiredSecondSemester)
        assertEquals(1, emptyThematic.neededThematicCount)
        assertEquals(10, emptyThematic.neededThematicMark)

        // 1 сем. = 9, ціль = 10 (треба 10 за 2 сем., тобто середнє >= 9.5); є [9, 9] -> треба 1×11 ((18+11)/3 = 9.67)
        val oneNeeded = calculateAnnualGoal(9, listOf(9, 9), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.Achievable, oneNeeded.status)
        assertEquals(1, oneNeeded.neededThematicCount)
        assertEquals(11, oneNeeded.neededThematicMark)

        // 1 сем. = 9, ціль = 10; є [8, 8] -> 1×12 дає 9.33 (<9.5), а 2×11 дає 9.5 -> 2×11
        val twoNeeded = calculateAnnualGoal(9, listOf(8, 8), targetAnnualGrade = 10)
        assertEquals(AnnualGoalStatus.Achievable, twoNeeded.status)
        assertEquals(2, twoNeeded.neededThematicCount)
        assertEquals(11, twoNeeded.neededThematicMark)

        // 1 сем. = 11, ціль = 12 (треба 12 за 2 сем., тобто середнє >= 11.5); є [4, 4, 4, 4] -> неможливо за 10 тематичних
        val unreachable = calculateAnnualGoal(11, listOf(4, 4, 4, 4), targetAnnualGrade = 12)
        assertEquals(AnnualGoalStatus.Impossible, unreachable.status)
        assertEquals(GoalImpossibleReason.ThematicUnreachable, unreachable.impossibleReason)
    }
}
