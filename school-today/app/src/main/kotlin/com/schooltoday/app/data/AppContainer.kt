package com.schooltoday.app.data

import android.content.Context
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.data.auth.AuthRepository
import com.schooltoday.app.data.auth.NastyaAuthRepository
import com.schooltoday.app.data.auth.NastyaSessionStore
import com.schooltoday.app.data.auth.SessionStore
import com.schooltoday.app.data.local.CookieJar
import com.schooltoday.app.data.local.DaybookCache
import com.schooltoday.app.data.local.DeviceIdStore
import com.schooltoday.app.data.local.HomeworkCompletionStore
import com.schooltoday.app.data.local.NastyaCookieJar
import com.schooltoday.app.data.local.NastyaDeviceIdStore
import com.schooltoday.app.data.local.NetworkStatus
import com.schooltoday.app.data.local.OutageSettingsStore
import com.schooltoday.app.data.local.SnapshotStatus
import com.schooltoday.app.data.local.SnapshotStore
import com.schooltoday.app.data.remote.ApiClient
import com.schooltoday.app.data.remote.OutageApi
import com.schooltoday.app.data.remote.SchoolApi
import com.schooltoday.app.data.repository.DemoSchoolRepository
import com.schooltoday.app.data.repository.GuestSchoolRepository
import com.schooltoday.app.data.repository.NastyaRemoteSchoolRepository
import com.schooltoday.app.data.repository.OutageRepository
import com.schooltoday.app.data.repository.RemoteSchoolRepository
import com.schooltoday.app.data.repository.SchoolRepository
import com.schooltoday.app.data.repository.SnapshotSchoolRepository
import com.schooltoday.app.data.settings.ClassroomSettingsStore
import com.schooltoday.app.data.settings.DesignSettingsStore
import com.schooltoday.app.data.settings.SecondScheduleStore
import com.schooltoday.app.widget.CompactNextLessonWidgetProvider
import com.schooltoday.app.widget.TodayScheduleWidgetProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Ручний DI-контейнер: один екземпляр на застосунок.
 * Свідомо без Hilt — залежностей мало, а кодогенератор лише сповільнює збірку.
 *
 * Містить два незалежних стеки даних:
 * 1. Основний акаунт (батьківський)
 * 2. Акаунт Насті — повністю ізольований (власні cookies, DeviceId, сесія, credentials, кеш)
 *
 * На старті обидва стеки відновлюють сесію, після чого один раз синхронізують
 * свій єдиний офлайн-знімок. До завершення цієї підготовки ViewModel-і
 * чекають на стартовий бар'єр, тому екрани не бачать гонки між кешем і мережею.
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val startupGate = CompletableDeferred<Unit>()

    // ===== Спільні сховища =====
    private val snapshots = SnapshotStore(appContext)
    private val network = NetworkStatus(appContext)

    // Кешуючі репозиторії створюються в init: вони залежать від auth, який,
    // у свою чергу, посилається на них у колбеку виходу.
    private lateinit var cachedRemote: SnapshotSchoolRepository
    private lateinit var cachedNastyaRemote: SnapshotSchoolRepository

    // ===== Основний акаунт =====
    private val cookies = CookieJar(appContext)
    private val deviceIds = DeviceIdStore(appContext)
    private val api = SchoolApi(
        ApiClient(cookies = cookies),
        deviceIds = deviceIds,
    )

    private val daybookCache = DaybookCache(appContext)
    val homeworkCompletionStore = HomeworkCompletionStore(appContext)
    @Volatile
    private var lastMainSessionKey: String? = null

    val sessionStore = SessionStore(appContext)
    val auth = AuthRepository(
        appContext,
        api = api,
        store = sessionStore,
        onSessionCleared = { userId, explicit ->
            // Пам'ять скидаємо завжди, а файл видаляємо лише при явному виході.
            if (::cachedRemote.isInitialized) cachedRemote.reset()
            cookies.clear()
            if (explicit) {
                snapshots.clear(SnapshotStore.key(SnapshotStore.MAIN_PREFIX, userId))
                lastMainSessionKey?.let { key ->
                    snapshots.clear(SnapshotStore.key(SnapshotStore.MAIN_PREFIX, key))
                }
                lastMainSessionKey = null
                daybookCache.clear()
                homeworkCompletionStore.clearAll()
            }
        },
        onPupilSelected = {
            if (::cachedRemote.isInitialized) {
                cachedRemote.reset()
                appScope.launch { cachedRemote.sync(force = true) }
            }
        },
    )

    private val remote = RemoteSchoolRepository(
        api = api,
        auth = auth,
        daybookCache = daybookCache,
        homeworkCompletionStore = homeworkCompletionStore,
    )

    // ===== Акаунт Насті (ізольований) =====
    private val nastyaCookies = NastyaCookieJar(appContext)
    private val nastyaDeviceIds = NastyaDeviceIdStore(appContext)
    private val nastyaApi = SchoolApi(
        ApiClient(cookies = nastyaCookies),
        deviceIds = nastyaDeviceIds,
    )

    val nastyaSessionStore = NastyaSessionStore(appContext)
    val nastyaAuth = NastyaAuthRepository(
        appContext,
        api = nastyaApi,
        store = nastyaSessionStore,
        onSessionCleared = { userId, explicit ->
            if (::cachedNastyaRemote.isInitialized) cachedNastyaRemote.reset()
            nastyaCookies.clear()
            if (explicit) {
                snapshots.clear(SnapshotStore.key(SnapshotStore.NASTYA_PREFIX, userId))
            }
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

    // ===== Відключення світла (ізольований стек: Дім і Школа) =====
    val outageRepository: OutageRepository by lazy {
        OutageRepository(
            api = OutageApi(),
            store = OutageSettingsStore(appContext),
        )
    }

    val secondScheduleStore = SecondScheduleStore(appContext)
    val classroomSettingsStore = ClassroomSettingsStore(appContext)
    val designSettingsStore = DesignSettingsStore(appContext)

    /** Стан офлайн-кешу основного акаунта — для банера в UI. */
    val mainSnapshotStatus: StateFlow<SnapshotStatus>
        get() = cachedRemote.status

    /** Стан офлайн-кешу акаунта Насті. */
    val nastyaSnapshotStatus: StateFlow<SnapshotStatus>
        get() = cachedNastyaRemote.status

    /** Викликати після входу/виходу основного акаунту. */
    fun refreshRepository() {
        val signedIn = auth.session.value != null
        _repository.value = when {
            signedIn -> cachedRemote
            BuildConfig.DEBUG -> demo
            else -> guest
        }
        if (signedIn && startupGate.isCompleted) {
            appScope.launch { cachedRemote.sync() }
        }
    }

    /** Викликати після входу/виходу акаунту Насті. */
    fun refreshNastyaRepository() {
        _nastyaRepository.value = cachedNastyaRemote
        if (secondScheduleStore.config.value.enabled && nastyaAuth.session.value != null && startupGate.isCompleted) {
            appScope.launch { cachedNastyaRemote.sync() }
        }
    }

    suspend fun awaitStartup() {
        startupGate.await()
    }

    /**
     * Примусово перечитує знімок основного акаунта з мережі й оновлює
     * офлайн-кеш. Потрібно фоновій перевірці оцінок: звичайні `diaries()`
     * читають уже наявний знімок і не побачили б нову оцінку.
     */
    suspend fun refreshMainSnapshot(): Boolean {
        if (auth.session.value == null) return false
        return cachedRemote.sync(force = true)
    }

    /** Легке фонове оновлення лише оцінок і зауважень для `GradeCheckWorker`. */
    suspend fun refreshGradesLightweight(): Boolean {
        if (auth.session.value == null) return false
        return cachedRemote.syncGradesOnly()
    }

    init {
        cachedRemote = SnapshotSchoolRepository(
            remote = remote,
            store = snapshots,
            network = network,
            scope = SnapshotSchoolRepository.Scope.Main,
            sessionKey = {
                auth.session.value?.let { session ->
                    val pupilSuffix = session.selectedPupilId?.let { ":$it" }.orEmpty()
                    "${session.userId}$pupilSuffix".also { lastMainSessionKey = it }
                }
            },
            startupGate = { startupGate.await() },
        )
        cachedNastyaRemote = SnapshotSchoolRepository(
            remote = nastyaRemote,
            store = snapshots,
            network = network,
            scope = SnapshotSchoolRepository.Scope.Nastya,
            sessionKey = { nastyaAuth.session.value?.userId },
            startupGate = { startupGate.await() },
        )

        // Основний акаунт: автологін при 401 (через Mutex, щоб паралельні запити не дублювали restore)
        val restoreMutex = Mutex()
        api.onUnauthorized = {
            restoreMutex.withLock {
                auth.restore()
            }
        }
        refreshRepository()

        // Акаунт Насті: автологін при 401
        val nastyaRestoreMutex = Mutex()
        nastyaApi.onUnauthorized = {
            nastyaRestoreMutex.withLock {
                nastyaAuth.restore()
            }
        }
        refreshNastyaRepository()

        // Якщо локальна сесія вже є на диску, відкриваємо startupGate одразу,
        // щоб екрани миттєво показували кеш, а валідацію сесії та повний прогрів
        // кешу для всіх екранів виконуємо паралельно у фоні.
        val hasLocalSession = auth.session.value != null
        if (hasLocalSession) {
            startupGate.complete(Unit)
        }

        appScope.launch {
            try {
                auth.restore()
                if (secondScheduleStore.config.value.enabled) {
                    nastyaAuth.restore()
                }
                refreshRepository()
                refreshNastyaRepository()
            } finally {
                startupGate.complete(Unit)
            }
            if (auth.session.value != null) {
                launch {
                    cachedRemote.sync()
                    runCatching { TodayScheduleWidgetProvider.refreshAll(appContext) }
                    runCatching { CompactNextLessonWidgetProvider.refreshAll(appContext) }
                }
            }
            if (secondScheduleStore.config.value.enabled && nastyaAuth.session.value != null) {
                launch { cachedNastyaRemote.sync() }
            }
            launch { outageRepository.preloadCache() }
        }
    }
}
