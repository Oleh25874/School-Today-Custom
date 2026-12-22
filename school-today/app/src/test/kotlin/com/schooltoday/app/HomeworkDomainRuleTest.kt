package com.schooltoday.app

import com.schooltoday.app.data.local.DeviceIdProvider
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.model.Lesson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomeworkDomainRuleTest {

    private val dummyApi = SchoolApi(
        client = ApiClient(),
        deviceIds = object : DeviceIdProvider {
            override val deviceId: String = "test-device"
            override val osDeviceId: String = "test-os-device"
        },
    )

    private fun lesson(
        id: Int,
        date: LocalDate,
        subject: String,
        timeStart: String,
        homework: String?,
    ) = Lesson(
        id = id,
        number = 1,
        timeStart = timeStart,
        timeEnd = "09:45",
        subject = subject,
        room = "101",
        teacher = "Вчитель",
        topic = "Тема",
        homework = homework,
        date = date,
    )

    @Test
    fun `homework due on lesson L_i comes from previous lesson L_i_minus_1`() = runBlocking {
        val weekStart = LocalDate.of(2026, 10, 12) // Понеділок
        val prevFriday = LocalDate.of(2026, 10, 9)
        val monday = LocalDate.of(2026, 10, 12)

        val schedule = mapOf(
            prevFriday to listOf(
                lesson(1, prevFriday, "Алгебра", "09:00", "№125, №126"),
            ),
            monday to listOf(
                lesson(2, monday, "алгебра ", "09:00", "№130 на наступний урок"),
            ),
        )

        val items = dummyApi.homework(pupilId = 1, weekStart = weekStart) { date ->
            schedule[date].orEmpty()
        }

        assertEquals(1, items.size)
        assertEquals("№125, №126", items.first().task)
        assertEquals(monday, items.first().dueDate)
    }

    @Test
    fun `first lesson of semester never uses its own homework as due`() = runBlocking {
        val weekStart = LocalDate.of(2026, 10, 12)
        val monday = LocalDate.of(2026, 10, 12)

        val schedule = mapOf(
            monday to listOf(
                lesson(1, monday, "Біологія", "10:00", "Прочитати §1 на наступний урок"),
            ),
        )

        val items = dummyApi.homework(pupilId = 1, weekStart = weekStart) { date ->
            schedule[date].orEmpty()
        }

        assertTrue(items.isEmpty())
    }

    @Test
    fun `paired lessons on the same day resolve homework chronologically`() = runBlocking {
        val weekStart = LocalDate.of(2026, 10, 12)
        val monday = LocalDate.of(2026, 10, 12)

        val schedule = mapOf(
            monday to listOf(
                lesson(1, monday, "Хімія", "09:00", "Завдання між парами"),
                lesson(2, monday, "Хімія", "10:00", "Завдання на п'ятницю"),
            ),
        )

        val items = dummyApi.homework(pupilId = 1, weekStart = weekStart) { date ->
            schedule[date].orEmpty()
        }

        assertEquals(1, items.size)
        assertEquals("Завдання між парами", items.first().task)
        assertEquals(monday, items.first().dueDate)
    }
}
