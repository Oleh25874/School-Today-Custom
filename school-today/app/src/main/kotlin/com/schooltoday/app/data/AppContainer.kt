package com.schooltoday.app.data

import android.content.Context
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.auth.NastyaAuthRepository
import com.schooltoday.app.data.auth.NastyaSessionStore
import com.schooltoday.app.data.auth.SessionStore
import com.schooltoday.app.data.local.CookieJar
import com.schooltoday.app.data.local.DeviceIdStore
import com.schooltoday.app.data.local.JsonCache
import com.schooltoday.app.data.local.NastyaCookieJar
import com.schooltoday.app.data.local.NastyaDeviceIdStore
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.data.repository.DemoSchoolRepository
import com.schooltoday.app.data.repository.GuestSchoolRepository
import com.schooltoday.app.data.repository.NastyaRemoteSchoolRepository
import com.schooltoday.app.data.repository.RemoteSchoolRepository
import com.schooltoday.app.data.repository.SchoolRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Ручний DI-контейнер: один екземпляр на застосунок.
 * Свідомо без Hilt — залежностей мало, а кодогенератор лише сповільнює збірку.
 *
 * Містить два незалежних стеки даних:
 * 1. Основний акаунт (батьківський)
 * 2. Акаунт Насті — повністю ізольований (власні cookies, DeviceId, сесія, credentials, кеш)
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ===== Основний акаунт =====
    private val cache = JsonCache(appContext, "api")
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
        onSessionCleared = {
            cache.clear()
            cookies.clear()
        },
    )

    private val remote = RemoteSchoolRepository(api = api, auth = auth)

    // ===== Акаунт Насті (ізольований) =====
    private val nastyaCache = JsonCache(appContext, "api_nastya")
    private val nastyaCookies = NastyaCookieJar(appContext)
    private val nastyaDeviceIds = NastyaDeviceIdStore(appContext)
    private val nastyaApi = SchoolApi(
        ApiClient(cache = nastyaCache, cookies = nastyaCookies),
        deviceIds = nastyaDeviceIds,
    )

    val nastyaSessionStore = NastyaSessionStore(appContext)
    val nastyaAuth = NastyaAuthRepository(
        appContext,
        api = nastyaApi,
        store = nastyaSessionStore,
        onSessionCleared = {
            nastyaCache.clear()
            nastyaCookies.clear()
        },
    )

    private val nastyaRemote = NastyaRemoteSchoolRepository(api = nastyaApi, auth = nastyaAuth)

    // Демо/гостьові реалізації (тільки для основного акаунту)
    private val demo: SchoolRepository by lazy { DemoSchoolRepository() }
    private val guest: SchoolRepository by lazy { GuestSchoolRepository() }

    private val _repository = MutableStateFlow<SchoolRepository>(remote)
    val repository: StateFlow<SchoolRepository> = _repository.asStateFlow()

    // Репозиторій для Насті — окремий StateFlow
    private val _nastyaRepository = MutableStateFlow<SchoolRepository>(nastyaRemote)
    val nastyaRepository: StateFlow<SchoolRepository> = _nastyaRepository.asStateFlow()

    /** Викликати після входу/виходу основного акаунту. */
    fun refreshRepository() {
        val signedIn = auth.session.value != null
        _repository.value = when {
            signedIn -> remote
            BuildConfig.DEBUG -> demo
            else -> guest
        }
    }

    /** Викликати після входу/виходу акаунту Насті. */
    fun refreshNastyaRepository() {
        val signedIn = nastyaAuth.session.value != null
        _nastyaRepository.value = nastyaRemote
        // Для Насті немає демо/гостьового режиму — просто показуємоUnauthorized
    }

    init {
        // Основний акаунт: автологін при 401
        api.onUnauthorized = {
            appScope.launch {
                auth.restore()
            }
        }
        refreshRepository()

        // Акаунт Насті: автологін при 401
        nastyaApi.onUnauthorized = {
            appScope.launch {
                nastyaAuth.restore()
            }
        }
        refreshNastyaRepository()
    }
}
