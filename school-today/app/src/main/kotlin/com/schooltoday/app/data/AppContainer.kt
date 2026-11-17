package com.schooltoday.app.data

import android.content.Context
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.auth.SessionStore
import com.schooltoday.app.data.local.CookieJar
import com.schooltoday.app.data.local.DeviceIdStore
import com.schooltoday.app.data.local.JsonCache
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.data.repository.DemoSchoolRepository
import com.schooltoday.app.data.repository.GuestSchoolRepository
import com.schooltoday.app.data.repository.RemoteSchoolRepository
import com.schooltoday.app.data.repository.SchoolRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

/**
 * Ручний DI-контейнер: один екземпляр на застосунок.
 * Свідомо без Hilt — залежностей мало, а кодогенератор лише сповільнює збірку.
 *
 * Дані беруться з мережі. Демо-репозиторій вмикається тільки в debug-збірці
 * і лише поки немає сесії — так можна перевіряти екрани без шкільного акаунта.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val cache = JsonCache(appContext)
    private val cookies = CookieJar(appContext)
    private val deviceIds = DeviceIdStore(appContext)
    private val api = SchoolApi(
        ApiClient(cache = cache, cookies = cookies),
        deviceIds = deviceIds,
    )

    val sessionStore = SessionStore(appContext)
    val auth = AuthRepository(
        appContext,
        api = api,
        store = sessionStore,
        // Чужий кеш на спільному пристрої бачити не можна.
        onSessionCleared = {
            cache.clear()
            cookies.clear()
        },
    )

    private val remote = RemoteSchoolRepository(api = api, auth = auth)
    private val demo = DemoSchoolRepository()
    private val guest = GuestSchoolRepository()

    private val _repository = MutableStateFlow<SchoolRepository>(remote)
    val repository: StateFlow<SchoolRepository> = _repository.asStateFlow()

    /** Викликати після входу або виходу, щоб перемкнути джерело даних. */
    fun refreshRepository() {
        val signedIn = auth.session.value != null
        _repository.value = when {
            signedIn -> remote
            // Демо лише в debug, щоб можна було дивитися екрани без акаунта.
            BuildConfig.DEBUG -> demo
            // У release без входу — жодних мережевих запитів: одразу «Потрібен вхід».
            else -> guest
        }
    }

    init {
        // Автоматичний повторний вхід при 401: спробуємо відновити сесію із збереженими обліковими даними.
        api.onUnauthorized = {
            GlobalScope.launch(Dispatchers.IO) {
                auth.restore()
            }
        }
        refreshRepository()
    }
}
