package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.auth.NastyaSession
import com.schooltoday.app.data.repository.SchoolRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * База для екранів Насті: стежить за її ізольованою сесією й перезавантажує дані,
 * коли Настя увійшла, вийшла або змінила дитину.
 */
abstract class NastyaSessionAwareViewModel(
    protected val container: AppContainer,
) : ViewModel() {

    protected val repository: SchoolRepository get() = container.nastyaRepository.value
    protected val sessionFlow: StateFlow<NastyaSession?> get() = container.nastyaAuth.session
    protected val session: NastyaSession? get() = container.nastyaAuth.session.value

    /** Підписується на сесію Насті; перше значення приходить одразу. */
    protected fun observeNastyaSession() {
        viewModelScope.launch {
            container.nastyaAuth.session.collect { onNastyaSessionChanged(it) }
        }
    }

    /** Викликається одразу з поточним станом сесії Насті і далі на кожну зміну. */
    protected abstract fun onNastyaSessionChanged(session: NastyaSession?)

    protected fun launchData(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}