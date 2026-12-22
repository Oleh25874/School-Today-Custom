package com.schooltoday.app

import com.schooltoday.app.model.DiarySnapshot
import com.schooltoday.app.model.DisciplineDiary
import com.schooltoday.app.model.MarkBucket
import com.schooltoday.app.model.MarkEntry
import com.schooltoday.app.model.StudyPeriod
import com.schooltoday.app.model.bucketOfAverage
import com.schooltoday.app.model.markBucketOf
import com.schooltoday.app.model.toProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class ProgressAnalyticsTest {

    @Test
    fun `toProgress sums mark bucket counts across subjects instead of counting subjects`() {
        val snapshot = DiarySnapshot(
            periods = listOf(StudyPeriod(id = 1, name = "I семестр")),
            currentPeriodId = 1,
            entries = listOf(
                DisciplineDiary(
                    id = 10,
                    subject = "Алгебра",
                    periodId = 1,
                    marks = listOf(
                        MarkEntry(id = "1", value = "12", date = LocalDate.of(2026, 10, 1)),
                        MarkEntry(id = "2", value = "11", date = LocalDate.of(2026, 10, 5)),
                        MarkEntry(id = "3", value = "10", date = LocalDate.of(2026, 10, 8)),
                    ),
                ),
                DisciplineDiary(
                    id = 20,
                    subject = "Фізика",
                    periodId = 1,
                    marks = listOf(
                        MarkEntry(id = "4", value = "11", date = LocalDate.of(2026, 10, 2)),
                        MarkEntry(id = "5", value = "10", date = LocalDate.of(2026, 10, 6)),
                        MarkEntry(id = "6", value = "8", date = LocalDate.of(2026, 10, 9)),
                    ),
                ),
            ),
        )

        val progress = snapshot.toProgress()
        val excellentCount = progress.buckets.firstOrNull { it.bucket == MarkBucket.Excellent }?.count
        val goodCount = progress.buckets.firstOrNull { it.bucket == MarkBucket.Good }?.count

        // 3 відмінні з Алгебри + 2 відмінні з Фізики = 5 (а не 2 предмети!)
        assertEquals(5, excellentCount)
        assertEquals(1, goodCount)
        assertEquals(6, progress.marksCount)
        assertNotNull(progress.average)
    }

    @Test
    fun `markBucketOf classifies 12-point scale and non-numeric values accurately`() {
        assertEquals(MarkBucket.Excellent, markBucketOf("12"))
        assertEquals(MarkBucket.Excellent, markBucketOf("10"))
        assertEquals(MarkBucket.Good, markBucketOf("9"))
        assertEquals(MarkBucket.Good, markBucketOf("7"))
        assertEquals(MarkBucket.Fair, markBucketOf("6"))
        assertEquals(MarkBucket.Fair, markBucketOf("4"))
        assertEquals(MarkBucket.Low, markBucketOf("3"))
        assertEquals(MarkBucket.Other, markBucketOf("Н"))
        assertEquals(MarkBucket.Other, markBucketOf("—"))
    }

    @Test
    fun `bucketOfAverage maps boundary values properly`() {
        assertEquals(MarkBucket.Excellent, bucketOfAverage(10.0))
        assertEquals(MarkBucket.Good, bucketOfAverage(9.9))
        assertEquals(MarkBucket.Fair, bucketOfAverage(4.0))
        assertEquals(MarkBucket.Low, bucketOfAverage(3.9))
    }
}
