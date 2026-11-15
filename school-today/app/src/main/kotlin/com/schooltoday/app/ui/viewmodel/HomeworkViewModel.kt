package com.schooltoday.app.ui.viewmodel

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.repository.SchoolRepository
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.HomeworkItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Фільтр списку завдань. */
enum class HomeworkFilter(@StringRes val labelRes: Int) {
    All(R.string.filter_all),
    Active(R.string.filter_active),
    Done(R.string.filter_done),
}

data class HomeworkUiState(
    val items: List<HomeworkItem> = emptyList(),
    val filter: HomeworkFilter = HomeworkFilter.All,
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /** Завдання після фільтра, найближчий дедлайн першим. */
    val visible: List<HomeworkItem>
        get() = items
            .filter {
                when (filter) {
                    HomeworkFilter.All -> true
                    HomeworkFilter.Active -> !it.isCompleted
                    HomeworkFilter.Done -> it.isCompleted
                }
            }
            .sortedBy { it.dueDate }

    val doneCount: Int get() = items.count { it.isCompleted }

    val progress: Float
        get() = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size
}

class HomeworkViewModel(
    private val repository: SchoolRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeworkUiState())
    val state: StateFlow<HomeworkUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val items = repository.homeworks()
                _state.update { it.copy(items = items, isLoading = false) }
            } catch (throwable: Throwable) {
                _state.update { it.copy(isLoading = false, error = throwable.toDataError()) }
            }
        }
    }

    fun selectFilter(filter: HomeworkFilter) {
        _state.update { it.copy(filter = filter) }
    }

    /**
     * Спершу оновлюємо стан (перемикач реагує одразу),
     * потім зберігаємо зміну в репозиторії.
     */
    fun toggleCompleted(id: String, completed: Boolean) {
        _state.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.id == id) item.copy(isCompleted = completed) else item
                },
            )
        }
        viewModelScope.launch {
            runCatching { repository.setHomeworkCompleted(id, completed) }
                .onFailure { throwable ->
                    _state.update {
                        it.copy(
                            items = it.items.map { item ->
                                if (item.id == id) item.copy(isCompleted = !completed) else item
                            },
                            error = throwable.toDataError(),
                        )
                    }
                }
        }
    }
}
