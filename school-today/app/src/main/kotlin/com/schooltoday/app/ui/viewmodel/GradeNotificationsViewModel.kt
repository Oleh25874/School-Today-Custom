package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.notifications.GradeNotificationScheduler
import com.schooltoday.app.data.notifications.GradeNotifications
import com.schooltoday.app.data.settings.GradeNotificationStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Стан блоку «Сповіщення про оцінки» на екрані профілю. */
@Immutable
data class GradeNotificationsUiState(
    val enabled: Boolean = false,
    val intervalMinutes: Long = GradeNotificationStore.DEFAULT_INTERVAL_MINUTES,
    val isSignedIn: Boolean = false,
)

/**
 * Перемикач і розклад фонових перевірок оцінок. Сама перевірка живе
 * в [com.schooltoday.app.data.notifications.GradeCheckWorker]; тут лише
 * налаштування, ручний запуск і тестове сповіщення.
 */
class GradeNotificationsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val store = GradeNotificationStore(container.appContext)

    private val _state = MutableStateFlow(
        GradeNotificationsUiState(
            enabled = store.isEnabled(),
            intervalMinutes = store.intervalMinutes(),
            isSignedIn = container.auth.session.value != null,
        ),
    )
    val state: StateFlow<GradeNotificationsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.auth.session.collect { session ->
                _state.value = _state.value.copy(isSignedIn = session != null)
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled) {
            // Нове ввімкнення = новий baseline: історія оцінок не має спамити.
            store.resetBaseline()
        }
        store.setEnabled(enabled)
        GradeNotificationScheduler.syncIfEnabled(
            context = container.appContext,
            enabled = enabled,
            intervalMinutes = store.intervalMinutes(),
        )
        if (enabled) {
            // Одразу фіксуємо поточний baseline, не чекаючи першого періодичного запуску.
            GradeNotificationScheduler.checkNow(container.appContext)
        }
        refresh()
    }

    fun setInterval(minutes: Long) {
        store.setIntervalMinutes(minutes)
        if (store.isEnabled()) {
            GradeNotificationScheduler.schedule(container.appContext, minutes)
        }
        refresh()
    }

    fun checkNow() {
        GradeNotificationScheduler.checkNow(container.appContext)
    }

    fun sendTestNotification() {
        GradeNotifications.showTest(container.appContext)
    }

    private fun refresh() {
        _state.value = _state.value.copy(
            enabled = store.isEnabled(),
            intervalMinutes = store.intervalMinutes(),
        )
    }
}
