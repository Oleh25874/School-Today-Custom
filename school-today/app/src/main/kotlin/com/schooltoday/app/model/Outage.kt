package com.schooltoday.app.model

import androidx.compose.runtime.Immutable

/**
 * Оператор системи розподілу (обленерго) з бекенду ElectricityOff.
 */
@Immutable
data class OutageProvider(
    val guid: String,
    val name: String,
    val shortName: String,
    val cityName: String,
)

/**
 * Черга / підчерга відключень конкретного обленерго.
 */
@Immutable
data class OutageQueue(
    val guid: String,
    val number: String,
    val providerGuid: String,
)

/**
 * Стан електропостачання в інтервалі.
 */
enum class OutageSlotState {
    ON,
    OFF,
    MAYBE,
    UNKNOWN,
}

/**
 * Інтервал відключення або можливого відключення.
 */
@Immutable
data class OutageEvent(
    val id: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val state: OutageSlotState,
    val queueGuid: String,
)

/**
 * Тип закріпленої локації в застосунку.
 */
enum class OutageLocationType {
    HOME,
    SCHOOL,
}

/**
 * Збережені налаштування провайдера та черги для «Дому» або «Школи».
 */
@Immutable
data class OutageLocationConfig(
    val type: OutageLocationType,
    val providerGuid: String? = null,
    val providerName: String? = null,
    val queueGuid: String? = null,
    val queueNumber: String? = null,
) {
    val isConfigured: Boolean
        get() = !providerGuid.isNullOrBlank() && !queueGuid.isNullOrBlank()
}

/**
 * Графік на одну дату (сьогодні або завтра).
 */
@Immutable
data class DayOutageSchedule(
    val date: String,
    val intervals: List<OutageEvent>,
    val isPublished: Boolean,
)

/**
 * Повний обчислений стан відключень для однієї локації.
 */
@Immutable
data class LocationOutageState(
    val config: OutageLocationConfig,
    val today: DayOutageSchedule? = null,
    val tomorrow: DayOutageSchedule? = null,
    val currentState: OutageSlotState = OutageSlotState.UNKNOWN,
    val currentIntervalEnd: String? = null,
    val nextChangeTime: String? = null,
    val nextChangeState: OutageSlotState? = null,
)
