package com.schooltoday.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.EvaluationDocument
import com.schooltoday.app.model.EvaluationSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Архів табелів і свідоцтв учня за всі навчальні роки. */
@Immutable
data class EvaluationsUiState(
    val pupilName: String = "",
    val documents: List<EvaluationDocument> = emptyList(),
    val sortDescending: Boolean = true,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    val isInitialLoading: Boolean get() = isLoading && documents.isEmpty()
}

class EvaluationsViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private var snapshot: EvaluationSnapshot = EvaluationSnapshot()

    private val _state = MutableStateFlow(EvaluationsUiState())
    val state: StateFlow<EvaluationsUiState> = _state.asStateFlow()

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
                snapshot = repository.evaluations()
                _state.value = applySort(_state.value.sortDescending)
            } catch (throwable: Throwable) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = throwable.toDataError(),
                )
            }
        }
    }

    /** Перемикає порядок року: за спаданням (нові зверху) або зростанням. */
    fun selectSort(descending: Boolean) {
        if (descending == _state.value.sortDescending) return
        _state.value = applySort(descending)
    }

    /**
     * Ключ сортування за навчальним роком: спершу рік із назви («2025/2026»),
     * потім дата документа. Свідоцтва без дати не провалюються в кінець списку.
     */
    private fun EvaluationDocument.sortKey(): Long {
        val namedYear = Regex("(20\\d{2})").find(name)?.groupValues?.get(1)?.toIntOrNull()
        val year = namedYear ?: date?.year ?: 0
        return year * 10_000L + (date?.dayOfYear ?: 0)
    }

    /** Документ за ID — для екрана перегляду табеля. */
    fun document(id: Int): EvaluationDocument? = snapshot.documents.firstOrNull { it.id == id }

    private fun applySort(descending: Boolean): EvaluationsUiState {
        val sorted = snapshot.documents.sortedWith(
            compareBy<EvaluationDocument> { it.sortKey() }
                .let { if (descending) it.reversed() else it },
        )
        return EvaluationsUiState(
            pupilName = session?.selectedPupil?.name.orEmpty(),
            documents = sorted,
            sortDescending = descending,
            isLoading = false,
        )
    }
}
