package com.schooltoday.app.ui.viewmodel

import androidx.annotation.StringRes
import com.schooltoday.app.R
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.toDataError
import com.schooltoday.app.model.HomeworkItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Фільтр списку завдань. */
enum class HomeworkFilter(@StringRes val labelRes: Int) {
    All(R.string.filter_all),
    Active(R.string.filter_active),
    Done(R.string.filter_done),
}

data class HomeworkUiState(
    val items: List<HomeworkItem> = emptyList(),
    val filter: HomeworkFilter = HomeworkFilter.All,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val error: DataError? = null,
) {
    /**
     * Похідні значення рахуються один раз на стан, а не на кожну рекомпозицію:
     * фільтр і сортування списку в гетері виконувались би кілька разів за кадр.
     */
    private val activeWindow: List<HomeworkItem> = items
        .filter {
            // 7-day expiration filter: remove tasks older than 1 week past due
            it.dueDate >= LocalDate.now().minusDays(7)
        }
        .sortedBy { it.dueDate }

    val visible: List<HomeworkItem> = activeWindow
        .filter {
            when (filter) {
                HomeworkFilter.All -> true
                HomeworkFilter.Active -> !it.isCompleted
                HomeworkFilter.Done -> it.isCompleted
            }
        }
        .filter { item ->
            val q = searchQuery.trim()
            q.isEmpty() ||
                item.subject.contains(q, ignoreCase = true) ||
                item.task.contains(q, ignoreCase = true) ||
                item.teacher.contains(q, ignoreCase = true)
        }

    val totalCount: Int = activeWindow.size

    val doneCount: Int = activeWindow.count { it.isCompleted }

    val progress: Float = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
}

class HomeworkViewModel(container: AppContainer) : SessionAwareViewModel(container) {

    private val _state = MutableStateFlow(HomeworkUiState())
    val state: StateFlow<HomeworkUiState> = _state.asStateFlow()

    init {
        observeSession()
    }

    override fun onSessionChanged(session: Session?) {
        load()
    }

    fun load() {
        launchData {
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

    fun updateSearch(query: String) {
        _state.update { it.copy(searchQuery = query) }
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
        launchData {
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
