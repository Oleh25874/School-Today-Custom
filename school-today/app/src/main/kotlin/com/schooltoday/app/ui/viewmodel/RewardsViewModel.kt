package com.schooltoday.app.ui.viewmodel

import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.RewardGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Заохочення обраної дитини: групи балів і загальна сума. */
data class RewardsUiState(
    val groups: List<RewardGroup> = emptyList(),
    val total: Double = 0.0,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    val isInitialLoading: Boolean get() = groups.isEmpty() && isLoading
}

class RewardsViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(RewardsUiState())
    val state: StateFlow<RewardsUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        launchData {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val rewards = repository.rewards()
                _state.value = RewardsUiState(
                    groups = rewards.groups,
                    total = rewards.total,
                    isLoading = false,
                )
            } catch (throwable: Throwable) {
                _state.value = RewardsUiState(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }
}
