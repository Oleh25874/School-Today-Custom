package com.schooltoday.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.schooltoday.app.data.AppContainer
import com.schooltoday.app.data.auth.Session
import com.schooltoday.app.data.repository.SchoolRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * База для екранів із даними: сама стежить за сесією й перезавантажує дані,
 * коли користувач увійшов, вийшов або змінив дитину.
 *
 * Підписка запускається явно — [observeSession] у кінці `init` підкласу.
 * Якщо почати збір у `init` базового класу, `StateFlow` віддасть поточне
 * значення одразу, ще до того, як поля підкласу (`_state`) будуть створені.
 */
abstract class SessionAwareViewModel(
    protected val container: AppContainer,
) : ViewModel() {

    protected val repository: SchoolRepository get() = container.repository.value
    protected val sessionFlow: StateFlow<Session?> get() = container.auth.session
    protected val session: Session? get() = container.auth.session.value

    /** Підписується на сесію; перше значення приходить одразу. */
    protected fun observeSession() {
        viewModelScope.launch {
            container.auth.session.collect { onSessionChanged(it) }
        }
    }

    /** Викликається одразу з поточним станом сесії і далі на кожну зміну. */
    protected abstract fun onSessionChanged(session: Session?)

    protected fun launchData(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
