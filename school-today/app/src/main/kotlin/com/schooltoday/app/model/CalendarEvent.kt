package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/** Тип події календаря (як `CalendarType` у старому застосунку). */
enum class CalendarEventType { Birthday, News, OwnMeeting, Meeting, Other }

/** Подія календаря школи: зустріч, новина або день народження. */
@Immutable
data class CalendarEvent(
    val id: Int,
    val name: String,
    val date: LocalDate? = null,
    /** Час події, як його надіслав сервер («18:00»). */
    val time: String? = null,
    val notes: String? = null,
    val type: CalendarEventType = CalendarEventType.Other,
    /** Назва зустрічі, якщо це зустріч із батьками. */
    val meetingName: String? = null,
    val hasVideoConference: Boolean = false,
)
