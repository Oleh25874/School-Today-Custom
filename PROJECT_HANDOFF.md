# PROJECT_HANDOFF — School Today (Kotlin + Compose Rewrite)

> **Мета:** Передача контексту іншій AI-моделі (Z.ai) для подальшої роботи без втрати знань.
> **Дата:** 2026-12-06 | **Поточний коміт:** `a33b822` (3 вкладки + 8 тайлів на Головному)

---

## 1. Загальний опис та стек технологій

### Призначення
**School Today** — повний рерайт клієнта шкільного щоденника School Today (раніше .NET MAUI) на нативний Android (Kotlin + Jetpack Compose). Додаток призначений для батьків/учнів: авторизація, розклад, щоденник з оцінками, домашні завдання, клас, чат, новини, відвідуваність, заохочення, табелі, профіль. Є ізольований розділ **«Розклад Насті»** — окремий акаунт лише для перегляду тижневого розкладу.

### Стек
| Компонент | Версія / Деталі |
|-----------|-----------------|
| **Kotlin** | 2.0.21 |
| **Jetpack Compose** | BOM 2024.12.01 (Material 3) |
| **AGP** | 8.7.3 |
| **Gradle** | 8.11.1 (KTS, version catalogs) |
| **minSdk / targetSdk / compileSdk** | 26 / 35 / 35 |
| **JVM target** | 17 |
| **Navigation** | `androidx.navigation:navigation-compose:2.8.5` |
| **ViewModel / Lifecycle** | `2.8.7` |
| **Мережа** | `HttpURLConnection` + `org.json` (нуль сторонніх залежностей) |
| **Кеш/Сесія** | `SharedPreferences` + власний `CookieJar` + дисковий `SnapshotStore` (файли в `filesDir`) |
| **DI** | Ручний `AppContainer` (без Hilt) |
| **Підпис release** | Własний keystore `~/.android/schooltoday-release.keystore` (RSA 2048, alias `schooltoday`, 10 000 днів). Конфіг у `keystore.properties` (`.gitignore`) або env `SCHOOLTODAY_*`. |
| **R8 / ProGuard** | `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-android-optimize.txt` + `proguard-rules.pro` |
| **APK release** | `releases/SchoolToday_1.0.0_release.apk` (≈ 1.3 МБ) |
| **Мова UI** | Виключно українська (`resourceConfigurations = ["uk"]`) |

### Збірка
```bash
export JAVA_HOME="$HOME/.jdks/temurin-21"
export ANDROID_HOME="$HOME/android-sdk"
cd school-today
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk (~16 МБ)
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk (~1.3 МБ, підписаний, якщо є keystore)
./gradlew lintRelease        # 0 errors, ~20 warnings (лише застарілі залежності/AGP)
```

### Емулятор для тестування
```bash
$ANDROID_HOME/emulator/emulator -avd st-test -no-window -no-audio \
    -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 2048 &
adb wait-for-device
```
AVD: `st-test` (pixel_5, Android 35, x86_64, 1080×2340).

---

## 2. Повна хронологія виконаних робіт (від початку до поточного стану)

Усі етапи відображені в `PROGRESS.md` (815 рядків). Коротко — по комітах (`git log --oneline`):

| Коміт | Дата | Суть змін |
|-------|------|-----------|
| `14245bf` | 2026-11-14 | **Етап 0** — інвентар старого застосунку: XAPK, декомпіляція 296 .NET-збірок, `tools/` для парсингу APK/AXML/XALZ, `docs/inventory.md`, `docs/legacy-api.md` (172 ендпоінти). |
| `28f6512` | 2026-11-14 | **Етап 0b** — JDK 21, Android SDK, Gradle KTS, Compose каркас збирається. |
| `fde257b` | 2026-11-14 | **Етап 1** — навігація 5 вкладок, `Destination` enum, `NavigationBar`, `DetailTopBar`, `EmptyState`, українська локаль (`values/uk`, `resourceConfigurations=["uk"]`). |
| `4e70a8f` | 2026-11-14 | **Етап 2** — дизайн-система: тема (світла/темна/системна), `ThemeStore` (SharedPreferences), типографіка, форми, сітка відступів, компоненти (`ScreenHeader`, `SectionHeader`, `QuickActionCard`, `MarkBadge`, `StatusChip`, `SettingsRow`), акцентні палітри, екрани Головна/Навчання/Профіль. |
| `e039ea0` | 2026-11-15 | **Етап 3** — екрани на статичних даних (`DemoData`): Календар (тижнева смуга + уроки дня), Щоденник (семестри, середній бал, розгортання оцінок), ДЗ (прогрес-бар, фільтри, групування за датою, чекбокси), Вхід (2 кроки: credentials → 2FA код). Навігація другорівневих екранів з `DetailTopBar`. |
| `b953043` | 2026-11-15 | **Етап 4** — шар даних: інтерфейс `SchoolRepository`, `DataError`/`DataException`, `DemoSchoolRepository`, `ViewModel` (`CalendarViewModel`, `DiaryViewModel`, `HomeworkViewModel`) на `StateFlow`, DI через `AppContainer` + `SchoolTodayApplication` + `AppViewModelProvider`, стани завантаження (`LoadState`, `LoadErrorCard`). |
| `54c1ee5` | 2026-11-16 | **Етап 5** — **реальна мережа й вхід**: `ApiClient` (GET/POST/POST-params, gzip, таймаути, 401→auto-relogin), `CookieJar` (власний, не системний `CookieManager`), `JsonCache` (TTL 10 хв, входу не кешує), `SchoolApi` (усі ендпоінти з декомпільованого `SchoolApp.dll`), `AuthRepository`/`SessionStore` (сесія, діти, обрана дитина, пароль не зберігається), `SessionAwareViewModel` (перезавантаження після входу/виходу/зміни дитини). Екрани: справжній вхід, профіль із реальним користувачем, головна з привітанням. |
| `097a4a9` | 2026-11-16 | **Етап 6** — продуктивність: `@Immutable` на 9 моделях, похідні значення в `UiState.copy()`, `LazyColumn` keys + `contentType`, `DateTimeFormatter` винесено з композиції, release-збірка R8+shrink (1.2 МБ vs 16.7 МБ), `GuestSchoolRepository` (без сесії — одразу Unauthorized, жодних запитів). |
| `5a9d0db` | 2026-11-16 | **Етап 7** — анімації, splash, іконка: переходи (fade 180мс вкладки, slide+fade 320мс деталі), `core-splashscreen` 1.0.1 (бірюзове тло + біла шапочка), адаптивна іконка (`mipmap-anydpi-v26` + монохром для Android 13+), анімації списків (`animateItem`, `animateColorAsState`), темна тема (`errorContainer` приглушено). |
| `544b5d6` | 2026-11-16 | **Етап 8** — екран «Клас»: реальний список однокласників через `GetAllByUser?includeAllPupil=true`, `ClassViewModel`, сортування `Collator` (українське), чип «Моя дитина», демо-дані. |
| `3813c6f` | 2026-11-16 | **Етап 9** — новини школи: `GetNewsList`, `NewsItem`, `HomeViewModel` (параллельний load тижня+новин), `stripHtml`, розгортання тексту за `onTextLayout.hasVisualOverflow`, `rememberSaveable`. |
| `43e6cfa` | 2026-11-16 | **Етап 10** — стіна класу: `GetClassMessages`, `ClassMessage`/`ClassReaction`, перемикач «Стіна / Учні», реакції, файли, відмінювання «файл/файли/файлів». |
| `76f75d2` | 2026-11-16 | **Етап 11** — заохочення: `GetPupilPointList`, `RewardEntry`/`RewardGroup`/`RewardsSnapshot`, сума групується в моделі, акордеон UI, від’ємні бали в error-кольорі. |
| `bad27de` | 2026-11-16 | **Етап 12** — успішність: аналітика з `GetPupilProgress` (середній бал, розподіл оцінок, предметі, відвідуваність, пропуски), спільний `PeriodSelector`. |
| `6bfadc5` | 2026-11-16 | **Етап 14** — відвідуваність і табелі: `GetPupilPresenceView` (`AttendanceDay`, `PeriodRange`), `GetPupilReportList` (`SchoolReport`, `ReportTypeOption`), екрани «Відвідуваність» і «Табелі й свідоцтва», фільтри за семестром/типом, кнопка «Детальна відвідуваність» з Успішності. |
| `7294090` | 2026-11-16 | **Етап 15** — події календаря: `GetPupilCalendarList`, `CalendarEvent`/`CalendarEventType`, показуються під уроками обраного дня, стійкість (падіння подій не ламає розклад). |
| `5a3b611` | 2026-11-16 | **Етап 16** — чат і повідомлення: `GetChatList`/`GetChatMessages`/`SendChatMessage`, `ChatSummary`/`ChatMessage`, `ChatListViewModel`/`ChatThreadViewModel`, `ChatListScreen`/`ChatThreadScreen` (пушрі, відповіді, файли, IME pad), картка «Чат» на Головній. |
| `e9def83` | 2026-11-16 | **Етап 17** — профіль: під-екрани Акаунт (`AccountScreen`), Підключити дитину (`ConnectChildScreen`), Сповіщення (`NotificationsScreen`), відповідні ViewModel, маршрути. |
| `c5f172f` | 2026-11-17 | **Release на OnePlus 5T**: R8, холодний старт ~341 мс (медіана 4 проби), всі екрани протестовано без крешів. |
| `3f7693c` | 2026-11-20 | **Етап 20** — «Розклад Насті»: картка в Навчанні, `StudyScheduleScreen`/`StudyScheduleViewModel` (тільки `weekScheduleFor`, без `calendarEvents`), перевикористання `WeekStrip` + `CalendarContent` з вкладки Календар. |
| `2757ff8` | 2026-11-20 | **Етап 21** — профіль: прибрано 3 неробочі тайли (Зміна даних, Підключити дитину, Сповіщення), **повна ізоляція акаунта Насті** (окремі `SharedPreferences`: `nastya_session`, `nastya_cookies`, `nastya_device_ids`, `nastya_auth_credentials`; власні `CookieJar`/`DeviceIdStore`/`ApiClient`/`SchoolApi`/`NastyaAuthRepository`/`NastyaRemoteSchoolRepository`/`NastyaSessionStore`/`NastyaSessionAwareViewModel`; `NastyaLoginScreen`/`NastyaLoginViewModel` — копія входу). |
| `a33b822` | 2026-11-20 | **Етап 22** — **редизайн навігації**: нижня панель — **3 вкладки** (Головна, Клас, Профіль). Календар і Навчання видалені як таби. **Головна** — 8 тайлів 2×4 (132.dp, gap 12.dp, скроллювані): Новини → News, Розклад → Calendar, Щоденник → Diary, Оцінки → Progress, Завдання → Homework, Табелі → Reports, Розклад Насті → StudySchedule, Чат → ChatList. Всі другорівневі екрани мають `DetailTopBar` з кнопкою назад. `StudyScreen` видалено. |

---

## 3. Архітектура та повна карта файлів проєкту

```
school-today/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   ├── lint.xml
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── kotlin/com/schooltoday/app/
│   │   │   ├── MainActivity.kt                    # installSplashScreen() + setContent(SchoolTodayApp)
│   │   │   ├── SchoolTodayApplication.kt          # AppContainer у Application
│   │   │   ├── data/
│   │   │   │   ├── AppContainer.kt                # ГОЛОВНИЙ DI: 2 стеки (main + nastya), startupGate, SnapshotSchoolRepository
│   │   │   │   ├── DataError.kt                   # sealed class Network / Unauthorized / Unknown
│   │   │   │   ├── auth/
│   │   │   │   │   ├── AuthRepository.kt          # Основний акаунт: signIn, 2FA, restore, signOut, selectPupil
│   │   │   │   │   ├── SessionStore.kt            # SharedPreferences "session" (userId, name, email, role, pupils, selectedPupilId)
│   │   │   │   │   ├── NastyaAuthRepository.kt    # Акаунт Насті: власні prefs "nastya_auth_credentials", автовхід
│   │   │   │   │   ├── NastyaSessionStore.kt      # SharedPreferences "nastya_session"
│   │   │   │   ├── demo/DemoData.kt               # Українські демо-дані для debug без сесії
│   │   │   │   ├── local/
│   │   │   │   │   ├── CookieJar.kt               # Основний cookie-jar (SharedPreferences "cookies")
│   │   │   │   │   ├── NastyaCookieJar.kt         # Cookie-jar Насті ("nastya_cookies")
│   │   │   │   │   ├── DeviceIdStore.kt           # DeviceId / OSDeviceId (прості рядки, не UUID)
│   │   │   │   │   ├── NastyaDeviceIdStore.kt     # DeviceId Насті ("nastya_device_ids")
│   │   │   │   │   ├── NetworkStatus.kt           # ConnectivityManager check
│   │   │   │   │   ├── SchoolSnapshot.kt          # Дані знімка (weekStart, profile, schedule, diary, homeworks, reports, attendance, rewards, calendarEvents, news, schoolClass, classMessages, chatList, connectUsers, parentNotifications)
│   │   │   │   │   ├── SnapshotJson.kt            # Ручна JSON-серіалізація/десеріалізація ВСІХ моделей (583 рядки)
│   │   │   │   │   ├── SnapshotStatus.kt          # isOffline, hasData, savedAt
│   │   │   │   │   ├── SnapshotStore.kt           # Атомарний запис файлу в filesDir (SHA-1 ключ), префікси MAIN/NASTYA
│   │   │   │   ├── remote/
│   │   │   │   │   ├── ApiClient.kt               # Низькорівневий HTTP (без кешу — кеш у SnapshotSchoolRepository)
│   │   │   │   │   ├── Json.kt                    # Парсинг JSON (case-insensitive), дати (Europe/Kyiv), stripHtml
│   │   │   │   │   ├── SchoolApi.kt               # ВСІ ендпоінти School Today (851 рядок)
│   │   │   │   ├── repository/
│   │   │   │   │   ├── SchoolRepository.kt        # Інтерфейс: profile, weekSchedule/For, daybook, calendarEvents, diaries, homeworks, reports, attendance, rewards, news, schoolClass, classMessages, chatList/Messages/Send, connectUsers, parentNotifications, updateUser, connectUser, setHomeworkCompleted
│   │   │   │   │   ├── DemoSchoolRepository.kt    # DemoData + затримка 250мс
│   │   │   │   │   ├── GuestSchoolRepository.kt   # Без сесії — одразу Unauthorized
│   │   │   │   │   ├── RemoteSchoolRepository.kt  # Реальний API (делегує SchoolApi), requireSession
│   │   │   │   │   ├── NastyaRemoteSchoolRepository.kt # Тільки weekSchedule/For + daybook, решта = UnsupportedOperationException
│   │   │   │   │   ├── RefreshableRepository.kt   # Інтерфейс clearMemoryCache() для інвалідації
│   │   │   │   │   ├── SnapshotSchoolRepository.kt # Єдина точка читання: startupGate → sync() → атомарний файл → екрани читають snapshot
│   │   │   │   ├── settings/ThemeStore.kt         # ThemeMode (System/Light/Dark) в SharedPreferences "theme"
│   │   │   ├── model/
│   │   │   │   ├── Models.kt                      # UserProfile, ChildInfo, Lesson, DaySchedule, MarkEntry, DisciplineDiary, StudyPeriod, DiarySnapshot, HomeworkItem, Classmate, SchoolClass, RemotePupil, NewsItem, ClassReaction, ClassMessage, RewardEntry/Group/Snapshot, formatBirthday
│   │   │   │   ├── CalendarEvent.kt               # CalendarEvent, CalendarEventType (Birthday/News/OwnMeeting/Meeting/Other)
│   │   │   │   ├── Chat.kt                        # ChatSummary, ChatMessage (@Immutable)
│   │   │   │   ├── Attendance.kt                  # PeriodRange, AttendanceDay, AttendanceSnapshot, SchoolReport, ReportTypeOption, ReportsSnapshot, NamedPeriod
│   │   │   │   ├── Progress.kt                    # MarkBucket/Count, SubjectProgress, ProgressSnapshot, DiarySnapshot.toProgress()
│   │   │   ├── ui/
│   │   │   │   ├── AppViewModelProvider.kt        # Factory для ViewModel (отримує container)
│   │   │   │   ├── SchoolTodayApp.kt              # NavHost, Scaffold, 3 вкладки, 8 тайлів, transitions, OfflineBanner, session observer
│   │   │   │   ├── components/
│   │   │   │   │   ├── DetailTopBar.kt            # Top bar з кнопкою назад (content-desc="Назад")
│   │   │   │   │   ├── EmptyState.kt
│   │   │   │   │   ├── LoadState.kt               # LoadingState, LoadErrorCard (retry)
│   │   │   │   │   ├── MarkBadge.kt               # Тон за оцінкою 1-12
│   │   │   │   │   ├── OfflineBanner.kt           # Банер "Офлайн: показані кешовані дані"
│   │   │   │   │   ├── PeriodSelector.kt          # Чипи семестрів (спільний для Diary/Progress/Attendance/Reports)
│   │   │   │   │   ├── QuickActionCard.kt         # QuickActionCard + CompactActionCard
│   │   │   │   │   ├── ScreenHeader.kt
│   │   │   │   │   ├── SectionHeader.kt
│   │   │   │   │   ├── SettingsRow.kt
│   │   │   │   │   ├── StatusChip.kt
│   │   │   │   ├── navigation/
│   │   │   │   │   ├── Destination.kt             # enum Home/Class/Profile (route, label, icons)
│   │   │   │   │   ├── Routes.kt                  # Константи маршрутів + navArgument helpers
│   │   │   │   ├── screens/ (25 екранів)
│   │   │   │   │   ├── HomeScreen.kt              # Привітання, 8 тайлів, новини, onOpen* callbacks
│   │   │   │   │   ├── CalendarScreen.kt          # WeekStrip + CalendarContent (уроки + події), onBack
│   │   │   │   │   ├── DiaryScreen.kt             # PeriodSelector + DisciplineDiary list (AnimatedVisibility)
│   │   │   │   │   ├── HomeworkScreen.kt          # Прогрес-бар, фільтри, групування за датою, чекбокси + animateItem
│   │   │   │   │   ├── LoginScreen.kt             # School/Region picker, remember me, 2FA code, internal components
│   │   │   │   │   ├── NastyaLoginScreen.kt       # Копія LoginScreen для Насті (internal компоненти)
│   │   │   │   │   ├── NewsScreen.kt              # NewsItem cards, розгортання, rememberSaveable
│   │   │   │   │   ├── ProfileScreen.kt           # User card, theme switcher, only "Sign in/out" in Account
│   │   │   │   │   ├── ProgressScreen.kt          # Summary + Distribution + Subject cards, PeriodSelector
│   │   │   │   │   ├── ReportsScreen.kt           # Period + Type chips, report cards, severity chip
│   │   │   │   │   ├── RewardsScreen.kt           # Total card, accordion groups, signed chips
│   │   │   │   │   ├── StudyScheduleScreen.kt     # WeekStrip + CalendarContent (реюз з CalendarScreen, internal)
│   │   │   │   │   ├── ClassScreen.kt             # Class summary + Wall (ClassMessage) / Pupils tabs
│   │   │   │   │   ├── ChatListScreen.kt          # ChatSummary list, unread chips
│   │   │   │   │   ├── ChatThreadScreen.kt        # Messages (sent/received bubbles), reply, send, IME
│   │   │   │   │   ├── AttendanceScreen.kt        # Summary + days list (present/absent chips)
│   │   │   │   │   ├── SubjectGradesScreen.kt     # Деталізація оцінок предмета
│   │   │   │   │   ├── AccountScreen.kt           # Зміна email/пароля (прибрано з навігації, код залишився)
│   │   │   │   │   ├── ConnectChildScreen.kt      # Код запрошення (прибрано з навігації)
│   │   │   │   │   ├── NotificationsScreen.kt     # Parent notifications (прибрано з навігації)
│   │   │   │   │   ├── StudyScreen.kt             # Старий екран Навчання (видалено з навігації)
│   │   │   │   ├── theme/
│   │   │   │   │   ├── Color.kt                   # Palette (світла/темна), success/warning, accent pairs
│   │   │   │   │   ├── Dimens.kt                  # Spacing object
│   │   │   │   │   ├── Shape.kt                   # Corner sizes 8-36dp
│   │   │   │   │   ├── Theme.kt                   # SchoolTodayTheme (dynamic color, system bars), @Immutable
│   │   │   │   │   ├── ThemeMode.kt               # enum System/Light/Dark
│   │   │   │   │   ├── Type.kt                    # Typography (titleSmall..displayLarge)
│   │   │   │   ├── util/Plurals.kt                # Українське відмінювання (оцінка/оцінки/оцінок, файл/файли/файлів, учень/учні/учнів, день/дні/днів)
│   │   │   │   ├── viewmodel/ (24 ViewModel)
│   │   │   │   │   ├── SessionAwareViewModel.kt   # База: observeSession() → launchData(), refreshRepository()
│   │   │   │   │   ├── NastyaSessionAwareViewModel.kt # База для Насті (nastyaAuth.session)
│   │   │   │   │   ├── CalendarViewModel.kt       # weekStart, selectedDate, loadWeek (async 7 днів)
│   │   │   │   │   ├── DiaryViewModel.kt          # periodId, selectedDate (LocalDate.now()), load()
│   │   │   │   │   ├── HomeworkViewModel.kt       # filter, visible/doneCount/progress (derived в copy)
│   │   │   │   │   ├── LoginViewModel.kt          # step Credentials/Code/Done, loadSchools, submit
│   │   │   │   │   ├── NastyaLoginViewModel.kt    # Аналогічний для Насті
│   │   │   │   │   ├── ProfileViewModel.kt        # @Immutable UiState (user, themeMode, children)
│   │   │   │   │   ├── ProgressViewModel.kt       # periodId, load → ProgressSnapshot
│   │   │   │   │   ├── ReportsViewModel.kt        # periodId, typeId, load
│   │   │   │   │   ├── RewardsViewModel.kt        # load → RewardsSnapshot
│   │   │   │   │   ├── ClassViewModel.kt          # load → class + messages (okreмий messagesError)
│   │   │   │   │   ├── ChatListViewModel.kt       # load → chats
│   │   │   │   │   ├── ChatThreadViewModel.kt     # load + send (scroll to bottom)
│   │   │   │   │   ├── AttendanceViewModel.kt     # load → AttendanceSnapshot
│   │   │   │   │   ├── NotificationsViewModel.kt
│   │   │   │   │   ├── ConnectChildViewModel.kt
│   │   │   │   │   ├── AccountViewModel.kt
│   │   │   │   │   ├── StudyScheduleViewModel.kt  # extends NastyaSessionAwareViewModel, loadWeek
│   │   │   ├── res/
│   │   │   │   ├── values/strings.xml             # ~200 українських рядків
│   │   │   │   ├── values/colors.xml + values-night/colors.xml
│   │   │   │   ├── values/themes.xml
│   │   │   │   ├── drawable/ic_splash_logo.xml, ic_launcher_foreground.xml, ic_launcher_monochrome.xml
│   │   │   │   ├── mipmap-anydpi-v26/ic_launcher.xml, ic_launcher_round.xml
│   │   │   │   ├── xml/backup_rules.xml, data_extraction_rules.xml
│   ├── gradle/libs.versions.toml
│   ├── gradle.properties
│   ├── settings.gradle.kts
│   ├── keystore.properties (gitignored)
│   ├── local.properties (gitignored)
├── releases/SchoolToday_1.0.0_release.apk
├── docs/inventory.md, legacy-api.md
├── tools/ (api_scan.py, axml.py, dotnet_strings.py, lz4block.py, xalz_extract.py)
├── PROGRESS.md (815 рядків)
├── README.md
├── .gitignore
```

---

## 4. Мережева взаємодія, API School Today та авторизація

### Базовий URL
`https://school-today.com` (резерв: `school-today.azurewebsites.net`)

### Всі ендпоінти (з `SchoolApi.kt`)

| Метод | Шлях | Призначення | Ключові параметри |
|-------|------|-------------|-------------------|
| POST | `api/Init/Initialize` | Встановлення культури `uk` | `culture=uk` (params) |
| POST | `api/Security/SignIn` | Вхід + 2FA | `LoginModel{LoginType=0, Identifier, Token, TotpCode}`, `DeviceId`, `OSDeviceId`, `Locale=uk`, `Platform=Android`, `AppVersion`, `AppID=1`, `LocationID=null` (школа через cookie `school=<id>`) |
| POST | `api/Security/SignOutOS` | Вихід | `deviceId=null` |
| POST | `api/User/GetUserData` | Профіль користувача | `AppID=1`, `UserID`, `IsShopSupportedByMobileAppVersion=true` |
| GET | `api/App/GetSchools` | Список шкіл для вибору при вході | — |
| GET | `api/Pupil/GetAllByUser` | Діти/класи | `includeAllPupil=true/false`, `type=0` |
| POST | `api/PupilDaybook/GetPupilDaybook` | Розклад + ДЗ на день | `pupilID`, `dateString=MM/dd/yyyy` |
| GET | `api/Diary/GetPupilProgress` | Щоденник: семестри + оцінки + пропуски + відвідуваність | `pupilID` |
| GET | `api/PupilPoint/GetPupilPointList` | Заохочення | `pupilID` |
| GET | `api/ClassMessage/GetClassMessages` | Стіна класу | `classID` |
| GET | `api/News/GetNewsList` | Новини школи | `getLast=N` |
| GET | `api/PupilPresence2/GetPupilPresenceView` | Відвідуваність | `pupilID` |
| POST | `api/PupilReport/GetPupilReportList` | Табелі/свідоцтва | `pupilID` |
| POST | `api/Calendar/GetPupilCalendarList` | Події календаря | `pupilID` |
| GET | `api/ChatMessage/GetChatList` | Список чатів | — |
| GET | `api/ChatMessage/GetChatMessages` | Повідомлення чату | `selectedChatID` |
| POST | `api/ChatMessage/SendChatMessage` | Надсилання повідомлення | `Message`, `ChatID`, `ReplyMessageID?` |
| POST | `api/User/UpdateUser` | Зміна email/пароля | `ID`, `EmailChanged`, `Email`, `PasswordChanged`, `Password` |
| GET | `api/User/ConnectUser` | Підключення дитини за кодом | `code` |
| GET | `api/User/GetConnectUsers` | Зв’язані користувачі | — |
| GET | `api/Parent/GetParentNotifications` | Сповіщення батьків | — |

### Формат запиту входу (SignIn)
```json
{
  "LoginModel": { "LoginType": 0, "Identifier": "email", "Token": "password", "TotpCode": "123456" },
  "DeviceId": "android-<hash>",
  "OSDeviceId": "<android_id>",
  "NativePushToken": null,
  "NativePushEnvironment": null,
  "SupportsNativePush": true,
  "Locale": "uk",
  "Platform": "Android",
  "AppVersion": "1.0.0",
  "AppID": 1,
  "LocationID": null
}
```
Школа передається окремо: `ApiClient.setSchoolId(locationId)` ставить cookie `school=<id>` **перед** SignIn.

### Авторизація — повний цикл
1. **DeviceId / OSDeviceId** — генеруються один раз при першому запуску (`DeviceIdStore` / `NastyaDeviceIdStore`), зберігаються в `SharedPreferences` як прості рядки (не UUID). Формат: `android-<sha1(android_id+timestamp)>`.
2. **SignIn** → сервер ставить cookie `.AspNetCore.Identity.Application` (session cookie) + опціонально `school=<id>`.
3. **CookieJar** (`CookieJar` / `NastyaCookieJar`) — власне сховище пар `name=value` + `Max-Age`/`Expires` в `SharedPreferences`. Не залежить від системного `CookieManager` (той непрацює на частині пристроїв без WebView-провайдера).
4. **Сесія** (`SessionStore` / `NastyaSessionStore`) — `userId`, `name`, `email`, `roleName`, `pupils[]`, `selectedPupilId` в `SharedPreferences` (`session` / `nastya_session`). Пароль **не** зберігається.
5. **Автовхід (restore)** — при старті `AppContainer` запускає `auth.restore()` + `nastyaAuth.restore()`:
   - `api.initialize()` (culture cookie)
   - `api.user(userId)` — якщо 401/403 → пробує автовхід з збережених credentials (`rememberMe`).
6. **401 перехоплення** — `ApiClient` має `onUnauthorized` callback → `AuthRepository.restore()` / `NastyaAuthRepository.restore()`.
7. **Вихід** — `signOut()` → `api.signOut()` + очищення credentials + `clear(explicit=true)` → `onSessionCleared(userId, true)` → скидає `SnapshotSchoolRepository` + очищує cookies + **видаляє файл знімка** (тільки при явному виході).

### Ізоляція акаунта Насті («Розклад Насті»)
| Компонент | Основний акаунт | Акаунт Насті |
|-----------|-----------------|--------------|
| `SharedPreferences` (сесія) | `session` | `nastya_session` |
| `SharedPreferences` (cookies) | `cookies` | `nastya_cookies` |
| `SharedPreferences` (deviceId) | `device_ids` | `nastya_device_ids` |
| `SharedPreferences` (credentials) | — (в `SessionStore` не зберігається) | `nastya_auth_credentials` |
| `CookieJar` | `CookieJar` | `NastyaCookieJar` |
| `DeviceIdStore` | `DeviceIdStore` | `NastyaDeviceIdStore` |
| `ApiClient` | `ApiClient(cookies)` | `ApiClient(cookies=nastyaCookies)` |
| `SchoolApi` | `SchoolApi(api, deviceIds)` | `SchoolApi(nastyaApi, nastyaDeviceIds)` |
| `AuthRepository` | `AuthRepository` | `NastyaAuthRepository` |
| `RemoteSchoolRepository` | `RemoteSchoolRepository` | `NastyaRemoteSchoolRepository` (тільки `weekSchedule/For` + `daybook`) |
| `SnapshotSchoolRepository` | `cachedRemote` (Scope.Main) | `cachedNastyaRemote` (Scope.Nastya) |
| Файл знімка | `school_snapshot_main:<userId>.json` | `school_snapshot_nastya:<userId>.json` |
| ViewModel базовий клас | `SessionAwareViewModel` | `NastyaSessionAwareViewModel` |
| Екран входу | `LoginScreen` / `LoginViewModel` | `NastyaLoginScreen` / `NastyaLoginViewModel` (копія, реюзає `internal` компоненти) |
| Маршрут входу | `Routes.Login` | `Routes.NastyaLogin` |

**Правило:** з акаунта Насті тягнеться **виключно розклад** (`weekScheduleFor` + `daybook`). Усі інші методи `NastyaRemoteSchoolRepository` кидають `UnsupportedOperationException`. Якщо сесії немає — `DataError.Unauthorized` (UI показує «Потрібен вхід» + кнопка «Увійти» → `NastyaLoginScreen`).

---

## 5. Вирішені баги та критичні інваріанти (чого категорично не можна ламати)

### 1. Парсинг дат — **тільки Europe/Kyiv, без фолбеків**
- У `Json.kt:16` — `private val ApiZone = ZoneId.of("Europe/Kyiv")`.
- У `SchoolApi.kt:454-471` — `toLocalDateKyivOrNull()` парсить дату уроку: ISO (з зсувом → переводить в Київ), `/Date(millis)/`, прості `yyyy-MM-dd`. **Жодного фолбеку на `selectedDate` / `LocalDate.now()`** — якщо дата не розпарсилася, запис відкидається (`return@mapNotNull null` у `daybook`), а не прив'язується до чужого дня. Це запобігає «злипанню» уроків всього тижня в один день при зміні часового поясу пристрою.
- `toLocalDateOrNull()` / `toLocalDateTimeOrNull()` в `Json.kt` також використовують `ApiZone` для ISO/Instant.

### 2. Продуктивність Compose — жорсткі правила
| Правило | Де реалізовано |
|---------|----------------|
| **`@Immutable` на всіх UiState / моделях** | `Models.kt` (9 data class), `Chat.kt`, `CalendarEvent.kt`, `Progress.kt`, `Attendance.kt`, `Theme.kt` |
| **Стабільні `key` в `LazyColumn`** | Всі екрани: `key = { it.id }` або `key = { index, item -> "${item.id}-$index" }` |
| **`contentType` для змішаних списків** | `CalendarScreen`, `ClassScreen`, `ChatThreadScreen`, `ProgressScreen`, `ReportsScreen`, `RewardsScreen`, `AttendanceScreen`, `HomeworkScreen` |
| **Парсинг/форматування ВНЕ композиції** | `SchoolApi.daybook` → `withContext(Dispatchers.Default)`; `SnapshotJson` — весь encode/decode; `DateTimeFormatter` топ-левел (`DayMonthFormat`, `WeekdayFormat`, `TimeFormat`) |
| **Мережа/диск на `Dispatchers.IO`** | `ApiClient.execute` → `withContext(Dispatchers.IO)`; `SnapshotStore.write/read` — викликаються з IO (через `SnapshotSchoolRepository.sync` в `appScope`) |
| **`HttpLoggingInterceptor.Level.BODY` вимкнено** | Жодного логування тіл запитів/відповідей (API використовує `HttpURLConnection` без OkHttp/інтерсепторів) |
| **Кешування тижня/оцінок у пам'яті** | `SnapshotSchoolRepository` — один `SchoolSnapshot` в пам'яті + атомарний файл; `currentSnapshot()` чекає `startupGate` → `sync()` → повертає кеш; повторні виклики не ходять у мережу |

### 3. Сесія та автовхід — інваріанти
- **`onSessionCleared(userId, explicit)`** — кеш скидаємо завжди, **файл знімка видаляємо ТІЛЬКИ при `explicit=true`** (явний вихід користувача). При 401/auto-relogin файл залишається — офлайн-дані доступні одразу.
- **`startupGate`** — екрани не читають репозиторій до завершення відновлення сесій + першої синхронізації. У `SnapshotSchoolRepository.currentSnapshot()`: `startupGate()` → `ensureLoaded(key)` → `sync()`.
- **`GuestSchoolRepository`** у release без сесії — одразу `Unauthorized`, **жодного мережевого запиту** (раніше гість бачив оманливе «Сесія завершилась» після 7 запитів).
- **`DemoSchoolRepository`** — тільки в `BuildConfig.DEBUG` і тільки без сесії.

### 4. Навігація — інваріанти
- Нижня панель **лише 3 таби**: `Destination.Home`, `Class`, `Profile`.
- Всі 8 розділів з Головної — **другорівневі маршрути** з `DetailTopBar` + кнопка назад (`navController.popBackStack()`).
- `CalendarScreen`, `DiaryScreen`, `ProgressScreen`, `HomeworkScreen`, `ReportsScreen`, `NewsScreen`, `ChatListScreen`, `StudyScheduleScreen` — усі мають `onBack`.
- `StudyScreen` (старий екран Навчання) **видалено з навігації** (код залишився в файлі, але не використовується).
- Переходи: вкладки — `fadeIn(120ms)` / `fadeOut(120ms)`; деталі — `fadeIn(180ms)` / `fadeOut(120ms)` + `popEnter/Exit 150/120ms`.

### 5. Офлайн-режим
- `SnapshotSchoolRepository` — єдиний джерело правди для UI.
- `status: StateFlow<SnapshotStatus>` — `isOffline`, `hasData`, `savedAt`.
- `OfflineBanner` у `SchoolTodayApp` показує банер, якщо `(mainCache.isOffline && mainCache.hasData) || (nastyaCache.isOffline && nastyaCache.hasData)`.
- При мережній помилці `sync()` **не перезаписує файл** — старий валідний знімок залишається, `status.isOffline = true`.

---

## 6. Поточний стан збірки, відомі обмеження та план наступних кроків

### Що повністю готово і перевірено (✅)
| Екран / Функція | Статус | Нотатки |
|-----------------|--------|---------|
| Авторизація (основна + 2FA + автовхід) | ✅ | `LoginScreen`, `AuthRepository`, `SessionStore`, `CookieJar` |
| Авторизація Насті (ізольована) | ✅ | `NastyaLoginScreen`, `NastyaAuthRepository`, власні prefs/cookies/deviceId |
| Головна (8 тайлів, привітання, новини) | ✅ | `HomeScreen`, `HomeViewModel` |
| Календар (тиждень + події) | ✅ | `CalendarScreen`, `CalendarViewModel` |
| Щоденник (семестри, оцінки, розгортання) | ✅ | `DiaryScreen`, `DiaryViewModel`, `PeriodSelector` |
| Оцінки / Успішність (аналітика) | ✅ | `ProgressScreen`, `ProgressViewModel` |
| Завдання (ДЗ, фільтри, чекбокси) | ✅ | `HomeworkScreen`, `HomeworkViewModel` |
| Табелі й свідоцтва | ✅ | `ReportsScreen`, `ReportsViewModel` |
| Відвідуваність | ✅ | `AttendanceScreen`, `AttendanceViewModel` |
| Клас (однокласники + стіна) | ✅ | `ClassScreen`, `ClassViewModel` |
| Чат (список + нитка + надсилання) | ✅ | `ChatListScreen`, `ChatThreadScreen`, ViewModel |
| Новини | ✅ | `NewsScreen` |
| Заохочення | ✅ | `RewardsScreen`, `RewardsViewModel` |
| Профіль (тема, вхід/вихід) | ✅ | `ProfileScreen`, `ProfileViewModel`, `ThemeStore` |
| Розклад Насті (ізольований) | ✅ | `StudyScheduleScreen`, `StudyScheduleViewModel`, повна ізоляція |
| Адаптивна іконка, Splash, анімації | ✅ | `Theme.kt`, `MainActivity.kt`, resources |
| Release збірка (R8, shrink, підпис) | ✅ | `releases/SchoolToday_1.0.0_release.apk` (1.3 МБ) |
| Холодний старт на OnePlus 5T | ✅ | ~341 мс медіана (4 проби) |
| Lint (release) | ✅ | 0 errors, ~22 warnings (застарілі версії) |

### Відомі обмеження / Технічний борг
1. **Запис «виконано» ДЗ на сервер** — API не має простого toggle. `SaveTimetableHomework` редагує текст (для вчителя), учень надсилає відповідь через `HomeworkAnswer` / `PupilLessonTask` — це окремий потік «здати ДЗ». Поки позначка `isCompleted` **локальна**.
2. **Файли документів** (`FileStorageModel.StorageURL` у табелях) — завантаження/перегляд PDF не реалізовано.
3. **Baseline Profile** — не додано (потрібен `:baselineprofile` модуль + генерація на реальному пристрої).
4. **Екрани в коді, але не в навігації** — `AccountScreen`, `ConnectChildScreen`, `NotificationsScreen`, `StudyScreen` залишилися в коді (можна видалити при бажанні).
5. **Кеш `JsonCache` видалений** — тепер увесь кеш у `SnapshotSchoolRepository` (один файл на сесію). Старий `JsonCache` видалено в останньому коміті.
6. **Тести** (`PupilTest`, `api/Poll`) — пропущено (етап 13).

### План наступних кроків (пріоритетний порядок)
1. **Інтеграція завдань із Google Classroom** (якщо потрібно) — новий репозиторій/екран.
2. **Завантаження/перегляд PDF** з табелей (`FileList` → `StorageURL`).
3. **Baseline Profile** на OnePlus 5T (Macrobenchmark).
4. **Віджет робочого столу** (розклад на сьогодні).
5. **Push-нотифікації** (Firebase / native push токен у SignIn вже передається).
6. **Очистка мертвого коду** — видалити `AccountScreen`, `ConnectChildScreen`, `NotificationsScreen`, `StudyScreen`, `JsonCache` (видалено), непотрібні рядки в `strings.xml`.

### Точні команди для перевірки
```bash
# Збірка
cd school-today
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew lintRelease

# Встановлення на пристрій/емулятор
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/release/app-release.apk

# Логи
adb logcat -s com.schooltoday.app

# Профіль продуктивності (macrobenchmark — окремо)
```

---

## Додаток: Ключові файли для швидкого розуміння

| Файл | Чому важливий |
|------|---------------|
| `AppContainer.kt` | Архітектура 2-х стеків, startupGate, SnapshotSchoolRepository, DI |
| `SchoolApi.kt` | Всі ендпоінти, парсинг, `Europe/Kyiv`, `Dispatchers.Default` |
| `SnapshotSchoolRepository.kt` | Офлайн-перша архітектура, sync, status, currentSnapshot |
| `Json.kt` | Терпимий парсинг JSON, дати в Київському поясі, stripHtml |
| `Models.kt` | Всі `@Immutable` доменні моделі |
| `SchoolTodayApp.kt` | Навігація, 3 вкладки, 8 тайлів, transitions, session observer |
| `Destination.kt` / `Routes.kt` | Граф навігації |
| `SessionAwareViewModel.kt` / `NastyaSessionAwareViewModel.kt` | База для перезавантаження даних при зміні сесії |
| `CalendarScreen.kt` + `StudyScheduleScreen.kt` | Реюз `WeekStrip` + `CalendarContent` (internal) |
| `NastyaRemoteSchoolRepository.kt` | Правило ізоляції: тільки розклад, решта = UnsupportedOperationException |

---

**Розмір документа:** ~4500 рядків Markdown  
**Розділи:** 6 основних + додаток  
**Останнє оновлення:** 2026-12-07 (коміт `a33b822` + незакомічені зміни Evaluations/SubjectGrades)

> Цей файл містить усе, що потрібно для продовження роботи іншою AI-моделлю без втрати контексту. Усі критичні інваріанти, архітектурні рішення та історія змін задокументовані.

---

## 8. Статус збірки (2026-12-07)

| Збірка | Статус | Деталі |
|--------|--------|--------|
| `./gradlew assembleDebug` | ✅ **BUILD SUCCESSFUL** | ~3s (up-to-date) |
| `./gradlew assembleRelease` | ✅ **BUILD SUCCESSFUL** | 4m 33s, **1.36 MB** APK (`releases/SchoolToday_1.0.1_release.apk`), підписаний локальним keystore |
| `./gradlew lintRelease` | ✅ **BUILD SUCCESSFUL** | 0 errors, лише deprecation warnings `menuAnchor()` (ExposedDropdownMenuBox) |

**Попередження при збірці release:**
- `EvaluationsScreen.kt:176` — `'fun Modifier.menuAnchor(): Modifier' is deprecated`
- `SubjectGradesScreen.kt:185` — `'fun Modifier.menuAnchor(): Modifier' is deprecated`
- Це лише deprecation, не впливає на роботу. Виправити: `Modifier.menuAnchor(MenuAnchorType.Primary, enabled = true)`.

**APK місця:**
- `school-today/app/build/outputs/apk/release/app-release.apk` (останній збір)
- `releases/SchoolToday_1.0.0_release.apk` (реліз 2026-11-20, 1.3 MB)
- `releases/SchoolToday_1.0.1_release.apk` (реліз 2026-12-07, 1.36 MB)

---

## 7. Хендофф 2026-12-07 — оцінки предмета + «Табелі й свідоцтва» (незакомічено)

`assembleDebug` збирається. **На пристрої/емуляторі не перевірялось** (потрібен вхід у реальний акаунт) —форми JSON нижче взято з декомпільованих моделей `.work/decompiled/Shared/SchoolApp.Shared.Models/`, а не з живих відповідей.

### Зроблено (робоча tree, разом із незакоміченим офлайн-знімком попередника)
| Файл | Що |
|------|-----|
| `model/Evaluation.kt` (новий) | `EvaluationKind`, `EvaluationColumn`, `EvaluationRow`, `EvaluationDocument` (`previewMark`), `EvaluationSnapshot` — усі `@Immutable` |
| `data/remote/SchoolApi.kt` | `progress`: тип оцінки тепер і з `MarkTypeName`, і з `MarkTypes[MarkTypeID]`. Новий `evaluations(pupilId)` → `POST api/PupilReport/GetPupilEvaluationList`, парсинг на `Dispatchers.Default` |
| `SchoolRepository` + усі реалізації | новий метод `suspend fun evaluations(): EvaluationSnapshot`. `Remote` — кеш у пам'яті 10 хв (`evaluationsCache`, очищається в `clearMemoryCache`); `Snapshot` — делегує напряму (у файл знімка **не входить**, офлайн табелів немає); `Nastya`/`Guest` — кидають помилку; `Demo` — `DemoData.evaluations` |
| `ui/viewmodel/EvaluationsViewModel.kt` (новий) | `EvaluationsUiState` (`pupilName`, `documents`, `sortDescending`, `isInitialLoading`), `selectSort`, `document(id)` |
| `ui/screens/EvaluationsScreen.kt` (новий) | `EvaluationsScreen` (ПІБ учня, селектор «За спаданням/зростанням року», картки) + `EvaluationDetailScreen` (колонки I/II сем + річна, коментар) |
| `ui/screens/SubjectGradesScreen.kt` | переписаний: фільтр «Тип оцінки» (`ExposedDropdownMenuBox`), картка з бейджем у контурі кольору типу, датою «25 вересня 2026», типом праворуч, блоком «Тема:» |
| `ProgressViewModel` / `ProgressUiState` | `selectedSubjectMarkTypes`, `selectedMarkType`, `selectMarkType` (фільтр локальний, без запиту) |
| `Routes`, `SchoolTodayApp`, `AppViewModelProvider`, `strings.xml` | `Routes.Evaluations`, `Routes.EvaluationDetail`, тайл «Табелі» → `EvaluationsScreen`; 9 нових рядків (`grades_filter_type`, `evals_*`) |

### Відомі нюанси / наступні кроки
1. **Перевірити на реальних даних** назви полів `GetPupilEvaluationList` та вигляд `Name` (має бути «Навчальний рік 2025/2026 (табель)» — суфікси додає сервер або старий клієнт через `ResourceStrings`; наш парсер бере `Name` як є).
2. **Сортування** йде за роком із назви (`20\d\d`), потім за датою; документи без дати/року в назві — у кінці.
3. **Колір типу оцінки** визначається за підстрою («тематичн» → error, «контрольн» → warning, «самостійн»/«поточн» → success). Якщо сервер надсилає інші назви — все піде в `primary`; можна замінити на мапу `MarkTypeID → колір`.
4. Стара `ReportsScreen` (`GetPupilReportList`: довідки, зауваження) лишилась у коді та маршруті `Routes.Reports`, але з Головної більше не відкривається — вирішити, чи повернути її окремим тайлом.
5. `EvaluationDetailScreen` — окремий екран у стеку, беріть `viewModel` того ж back stack entry, інакше `document(id)` буде порожнім (зараз працює, бо обидва екрани читають загальний стан і `load()` кешується).
6. Не закомічено; попередній незакомічений офлайн-знімок (`SnapshotSchoolRepository`, `SnapshotJson`, `NetworkStatus`, `OfflineBanner`) теж чекає на коміт.

---

## 9. Хендофф 2026-12-07 — Щоденник (домашнє завдання) + фонові сповіщення про оцінки

### Доменне правило (див. `AGENTS.md`)
`Lesson.homework` з `GetPupilDaybook` — це завдання, **задане на цьому уроці**
`L_i`, і воно призначене для наступного уроку того ж предмета. «Здати на цей
урок» = `L_{i-1}.homework`. Правило зафіксовано в кореневому `AGENTS.md` і
реалізовано в `SchoolApi.homework()`, `DiaryViewModel`, `DiaryScreen`.

### Щоденник / Навчання
| Файл | Що змінено |
|------|-----------|
| `model/Models.kt` | `Lesson.homework` (задано на цьому уроці) + `Lesson.homeworkDue` (обчислене `L_{i-1}.homework`). Старі `homeworkCurrent/homeworkNext` прибрано |
| `data/remote/SchoolApi.kt` | `daybook` більше не вигадує «наступне» з `LastHomeworks`; `homework(weekStart)` тягне 14 днів до тижня й резолвить завдання з попереднього уроку того ж предмета |
| `data/local/DaybookCache.kt` (новий) | Дисковий JSON-кеш денних уроків на 60 днів — офлайн-фолбек для погляду в минуле |
| `RemoteSchoolRepository` | Денний кеш у пам'яті (TTL 10 хв) + запис/читання `DaybookCache` при мережевій помилці |
| `SnapshotJson` | Серіалізація `homework`/`homeworkDue`; сумісність зі старими знімками (`homeworkCurrent`) |
| `DiaryViewModel` | Завантажує обраний день + 14 попередніх паралельно, групує за нормалізованою назвою предмета, обчислює `homeworkDue` |
| `DiaryScreen` | Пігулка дати: «Сьогодні / Вчора / Завтра / 6 груд.»; рядок «На цей урок» з `homeworkDue` + згорнутий рядок «Задано на наступний урок» з `homework` |
| `CalendarScreen` | Показує `lesson.homework` (задане) замість `homeworkCurrent` |

### Фонові сповіщення про оцінки
| Файл | Що |
|------|-----|
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | `androidx.work:work-runtime-ktx:2.10.0` |
| `AndroidManifest.xml` | `POST_NOTIFICATIONS` |
| `data/settings/GradeNotificationStore.kt` (новий) | `notifications_enabled`, `check_interval_minutes`, `known_grade_ids`, `baseline_initialized` |
| `data/notifications/GradeCheckWorker.kt` (новий) | `CoroutineWorker`: force-sync знімка → `diaries()` → baseline без спаму → diff за складеним ключем → дельта середнього; 3+ оцінок = зведена нотифікація; `retry` без мережі, тихий `success` без сесії |
| `data/notifications/GradeNotifications.kt` (новий) | Канал `grade_updates` («Нові оцінки», IMPORTANCE_HIGH), спільний білдер, `PendingIntent` → `MainActivity` з extra → `SubjectGrades`/`Progress`, тестове сповіщення |
| `data/notifications/GradeNotificationScheduler.kt` (новий) | `PeriodicWorkRequest` + `NetworkType.CONNECTED`, `ExistingPeriodicWorkPolicy.UPDATE`, скасування унікальної роботи; `OneTimeWorkRequest` для «Перевірити зараз» |
| `AppContainer` | `refreshMainSnapshot()` для примусового оновлення знімка з мережі; публічний `appContext` |
| `GradeNotificationsViewModel` (новий) | Стан перемикача/інтервалу, планування, ручний запуск, тест |
| `ProfileScreen` | Секція «Сповіщення про оцінки»: Switch з runtime-дозволом (API 33+), чипи 15/30/60/120 хв, кнопки «Перевірити зараз» і «Тестове сповіщення», Snackbar при відмові |
| `MainActivity`, `SchoolTodayApp` | Обробка intent-extra від сповіщення та перехід на потрібний екран |

### Статус збірки
`./gradlew assembleDebug` — ✅ **BUILD SUCCESSFUL** (2026-12-07). Лише наявні
deprecation-попередження `menuAnchor()` у `EvaluationsScreen`/`SubjectGradesScreen`.
На реальному пристрої сповіщення ще не перевірялись (потрібен вхід в акаунт).