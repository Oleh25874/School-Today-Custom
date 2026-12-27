# HANDOFF — School Today (Android)

## 1. Поточна мета та статус
Проєкт **School Today** (`/Users/oleh/Documents/Default Project/school-today`) — Android-клієнт на Jetpack Compose. Останній запушений реліз у `origin/main` — **`v3.5.0`**.

Реалізовано в релізі `v3.5.0`:
- **Розширений симулятор оцінок із тематичними, прогнозом річної та зворотним калькулятором (`GradeSimulatorLogic.kt`, `GradeSimulatorSheet.kt`, `SubjectGradesScreen.kt`, `ProgressViewModel.kt`, `GradeSimulatorLogicTest.kt`, `strings.xml`):**
  - Додано режим «Тематичні та річна» з автоматичним підтягуванням виставлених тематичних оцінок за поточний семестр, додаванням/редагуванням/видаленням симульованих тематичних (1–12) та прогнозом семестрової оцінки за українською шкільною формулою (середнє арифметичне, округлення ≥ 0.5 вгору).
  - Інтегровано підтягування оцінки за I семестр із табеля (`EvaluationSnapshot`) з можливістю ручного вводу/коригування як fallback і розрахунком прогнозу річної оцінки (`9.50 → 10`).
  - Додано зворотний калькулятор «Ціль на річну» (вибір цілі `7..12`): мінімальний потрібний бал за II семестр, кількість і значення наступних тематичних (напр. «1 тематична 11» або «2 темат. по 11») та чіткі статуси досягнення або математичної недосяжності.
  - Написано unit-тести для чистої бізнес-логіки (`GradeSimulatorLogicTest.kt`).

Попередній реліз `v3.4.1`:
- **Виправлення зниклих вкладень в оголошеннях Потоку Classroom (`HiddenClassroomScraper.kt`):** у `COURSE_STREAM_EXTRACTOR_JS` додано підтримку вкладень Word/Drive/PDF у мобільному SPA Google Classroom (`[data-drive-id]`, `[data-resource-id]`, `[data-url]`, `[jsdata]`, `[aria-label*="Вкладен|Word|PDF"]`, `/g/tg/`), які не обгорнуті у стандартний тег `<a href>`.

Попередній реліз `v3.4.0`:
- **Нативний переглядач PDF та офлайн-кеш файлів Classroom (`ClassroomPdfViewerScreen.kt`, `ClassroomFileCache.kt`, `ClassroomUrlUtils.kt`, `Routes.kt`, `SchoolTodayApp.kt`, `file_paths.xml`, `ClassroomPdfUrlTest.kt`):** презентації Google Slides, документи Google Docs/Sheets, файли Google Drive та прямі PDF автоматично завантажуються з Google cookies у локальний офлайн-кеш (`filesDir/classroom_files/`, до 150 МБ LRU) і відкриваються миттєво через нативний Android `PdfRenderer` із pinch/double-tap zoom, лічильником сторінок, шерингом через `FileProvider` та безшовним фолбеком у `ClassroomWebViewScreen` для не-PDF файлів.

Попередній реліз `v3.3.0`:
- **Оригінальна сітка тайлів (`HomeScreen.kt`):** повернуто початковий порядок 2×4 (Новини/Розклад, Щоденник/Оцінки, Світло/Табелі, Розклад Насті/Чат) та однакову висоту `120.dp` при збереженні живого Hero-блоку та метрик ДЗ/середнього балу зверху.
- **Виправлення багів зі скріншотів (`ClassroomViewModel.kt`, `SettingsScreen.kt`, `ClassroomDescriptionCleanTest.kt`):** очищено «Умову завдання» Classroom від сміття «Перейти до основного контенту / Обліковий запис Google / ім'я / email» (+ юніт-тест); виправлено обрізання кнопок «Перевірити зараз» і «Тестове сповіщення» в Налаштуваннях.
- **Новий горизонтальний віджет 2×1 (`CompactNextLessonWidgetProvider.kt`, `widget_compact_schedule.xml`, `compact_schedule_widget_info.xml`, `AndroidManifest.xml`, `AppContainer.kt`):** компактний віджет поточного/наступного уроку в один горизонтальний рядок.

Попередній реліз `v3.2.4`:
- Виправлено `ClassroomCourse.subtitle` та nullable `state.lastSyncedAtMs` у `ClassroomScreen.kt`.

Попередній реліз `v3.2.3`:
- Видалено дублікати `home_quick_homework` та `home_quick_homework_sub` у `strings.xml`.

Попередній реліз `v3.2.2`:
- Додано відсутній `import androidx.compose.runtime.remember` у `HomeworkScreen.kt`.

Попередній реліз `v3.2.1`:
- Додано відсутній імпорт `DataError` у `SubjectGradesScreen.kt`, `getValue` у `LoadState.kt`, безпечний `let` для `homeworkDue`/`homework` у `CalendarScreen.kt` та `android:exported="true"` для `TodayScheduleWidgetProvider` у `AndroidManifest.xml`.

Попередній реліз `v3.2.0`:
- **Дизайн-система та Shimmer-скелетони (`AppDesignSystem.kt`, `LoadState.kt`, `OutagesScreen.kt`, `strings.xml`):** вирівняно всі токени радіусів на строгу сітку `4.dp` (`EDITORIAL` `4/8.dp`, `LIQUID_GLASS` `8/12/20.dp`); оновлено `LoadingState` на анімовані Shimmer-скелетони для всіх екранів; винесено захардкоджений рядок черги світла у `strings.xml`.
- **Юніт-тести та CI/CD (`ProgressAnalyticsTest.kt`, `HomeworkDomainRuleTest.kt`, `libs.versions.toml`, `app/build.gradle.kts`, `.github/workflows/ci.yml`, `proguard-rules.pro`):** додано `JUnit 4` і тести критичної доменної логіки (`homeworkDue(L_i) = L_{i-1}.homework`, спарені уроки, агрегація оцінок); увімкнено `./gradlew testDebugUnitTest` у CI; обмежено `permissions: contents: write` лише джобом `create-release`, прибрано дубль кешування Gradle і заповнено `proguard-rules.pro`.

Попередній реліз `v3.1.0`:
- **Вибір акаунта Google (`/u/0`, `/u/1`, `/u/2`) (`ClassroomSettingsStore.kt`, `HiddenClassroomScraper.kt`, `ClassroomScreen.kt`, `SettingsScreen.kt`, `ProfileViewModel.kt`):** прибрано хардкод `/u/0/h`, додано селектор акаунта в Налаштуваннях.
- **Пошук курсів та свіжість кешу (`ClassroomScreen.kt`):** відображення «Оновлено щойно / X хв тому» у шапці й рядок пошуку по курсах/вчителях.
- **Плавні переходи й виправлення відступів (`ClassroomCourseScreen.kt`):** `Crossfade` при перемиканні `STREAM ↔ CLASSWORK`, `.navigationBarsPadding()` для плаваючої капсули `CourseBottomSwitcher` у `LIQUID_GLASS`, анімований double-tap zoom у `FullScreenImageDialog`.

Попередній реліз `v3.0.0`:
- **Віджет робочого столу (`TodayScheduleWidgetProvider.kt`, `widget_today_schedule.xml`, `today_schedule_widget_info.xml`, `widget_bg.xml`):** нативний AppWidget «Уроки сьогодні» (читає `DaybookCache` без мережевих блокувань, показує уроки сьогодні/завтра, відкриває Щоденник по тапу, автооновлюється після синхронізації).
- **App Shortcuts (`res/xml/shortcuts.xml`, `MainActivity.kt`, `AndroidManifest.xml`):** 4 швидкі ярлики на іконці застосунку — «Щоденник», «Домашні», «Оцінки», «Світло».
- **Вечірнє нагадування про ДЗ (`HomeworkReminderWorker.kt`, `GradeNotifications.kt`, `GradeNotificationScheduler.kt`):** щоденна перевірка о 19:00 на невиконані ДЗ на завтра з переходом на `Routes.Homework`.

Попередній реліз `v2.9.0`:
- **Живий `HomeScreen` (`HomeScreen.kt`, `ProfileViewModel.kt`, `SchoolTodayApp.kt`):** Hero-картка «Зараз / Далі» з живим таймером і прогресом поточного уроку (або перерви / кількості уроків на завтра), смужка швидких метрик (активні ДЗ, середній бал), відновлено точки входу до «Домашні завдання» (`Routes.Homework`) та «Відвідуваність» (`Routes.Attendance`), прибрано фіксовану `height(120.dp)` у `HomeTile`.
- **Щоденник 2.0 (`DiaryScreen.kt`):** свайп вліво/вправо для перемикання днів, `48.dp` `IconButton` навігації + кнопка оновлення, прибрано дубль заголовка «Навчання», розгортання `homeworkDue` по тапу та кнопка копіювання ДЗ.
- **Домашні завдання 2.0 (`HomeworkScreen.kt`, `HomeworkViewModel.kt`):** рядок пошуку, кольорові бейджі дедлайну (`Прострочено / На сьогодні / На завтра / До дати`), кнопка копіювання тексту завдання та тактильний відгук (Haptic Feedback) на чекбокси.
- **Успішність 2.0 (`SubjectGradesScreen.kt`):** нативний Compose `Canvas` графік динаміки оцінок по предмету (`GradeTrendChartCard`) і розширений «what-if» симулятор до 10 гіпотетичних оцінок.
- **«Розклад Насті» 2.0 (`StudyScheduleScreen.kt`, `StudyScheduleViewModel.kt`):** українське форматування діапазону тижня замість ISO, кнопка «Сьогодні», кнопка оновлення та `IconButton` перемикання тижнів.

Попередній реліз `v2.8.0`:
- **OkHttp HTTP/2 пул з'єднань (`HttpClients.kt`, `ApiClient.kt`, `libs.versions.toml`, `app/build.gradle.kts`):** міграція з `HttpURLConnection` на спільний `OkHttpClient` (HTTP/2 мультиплексування, connection pool, gzip, exponential backoff retry для тимчасових мережевих збоїв/5xx).
- **Дедуплікація та легкий фоновий чек (`RemoteSchoolRepository.kt`, `SnapshotSchoolRepository.kt`, `AppContainer.kt`, `GradeCheckWorker.kt`, `DaybookCache.kt`):** in-flight коалесинг одночасних `daybook(pupilId, date)` запитів; винесено `warmupSecondaryCache()` за межі `syncMutex`; додано `syncGradesOnly()` / `refreshGradesLightweight()` для `GradeCheckWorker` (2 запити замість 35+); `DaybookCache` переведено на RAM-кеш із атомарним `Files.move`.
- **Безпечний `RemoteImage` (`RemoteImage.kt`):** переведено на спільний `OkHttpClient`, байтовий `LruCache` (до 15% heap, макс. 24 МБ), downsampling через `inSampleSize` (макс. 1600px), 50 МБ LRU дисковий кеш, дедуплікацію запитів, crossfade-анімацію та error-плейсхолдер із повтором по тапу.
- **Оптимізація Compose (`AppDesignComponents.kt`, `LiquidGlassEffects.kt`, `ClassroomViewModel.kt`, `ClassroomCourseScreen.kt`, `HiddenClassroomScraper.kt`):** `drawWithCache` замість перестворення градієнтів у `AppScaffold`; міграція `liquidGlassAgsl` на `ModifierNodeElement`/`DrawModifierNode` без `Modifier.composed`; перенесення JSON/regex-парсингу Classroom на `Dispatchers.Default` і розділення `refreshJob`; мемоізація `remember` і `rememberUpdatedState`.

Попередній реліз `v2.7.0`:
- **Мережа й автологін (`ApiClient.kt`, `SchoolApi.kt`, `AuthRepository.kt`, `NastyaAuthRepository.kt`):** усунуто дедлок `restoreMutex` при `401` (передача `allowRetry = false` усередині `restore()`), виправлено читання `errorStream` для HTTP 4xx/5xx, відокремлено `403`/`3xx` від `401 Unauthorized`.
- **Доменне правило ДЗ та аналітика (`CalendarScreen.kt`, `DiaryViewModel.kt`, `SchoolApi.kt`, `Progress.kt`, `ProgressViewModel.kt`, `SubjectGradesScreen.kt`, `SchoolTodayApp.kt`, `HomeworkViewModel.kt`, `HomeworkScreen.kt`):** виправлено показ `lesson.homework` у `CalendarScreen`/`StudyScheduleScreen` (тепер `homeworkDue` і «Задано на наступний урок» розділені); підтримано спарені уроки в один день; виправлено баг підрахунку розподілу оцінок (`sumOf { it.count }` замість `eachCount()`); спільний `ProgressViewModel` між `ProgressScreen` і `SubjectGradesScreen` зі збереженням семестру й назвою предмета у `DetailTopBar`; персистентні чекбокси ДЗ (`HomeworkCompletionStore`) і точний лічильник прогресу по `visible`.
- **Мульти-діти та чистий логаут (`AppContainer.kt`, `SnapshotStore.kt`, `DaybookCache.kt`):** `sessionKey` враховує `selectedPupilId` із пересинхронізацією при зміні дитини; при виході очищаються `school_chat_*`, `DaybookCache` і `HomeworkCompletionStore`.
- **Безпека та Android 14/15 (`KeystoreCipher.kt`, `CookieJar.kt`, `NastyaCookieJar.kt`, `ClassroomUrlUtils.kt`, `ClassroomWebViewScreen.kt`, `HiddenClassroomScraper.kt`, `network_security_config.xml`, `AndroidManifest.xml`, `GradeCheckWorker.kt`, `GradeNotifications.kt`, `GradeNotificationStore.kt`):** шифрування збережених облікових даних і cookies через Android Keystore (AES-256-GCM) із прозорою міграцією; санітизація `Intent.parseUri`, `allowFileAccess = false`, allowlist хостів через `Uri.host`, заборона cleartext-трафіку; `FOREGROUND_SERVICE_DATA_SYNC`, обмеження ретраїв, унікальні ID сповіщень на кожну оцінку, per-`pupilId` baseline і монохромна `smallIcon`.

Попередній реліз `v2.6.5`:
- **Виправлення порожньої стрічки курсу Classroom (`HiddenClassroomScraper.kt`):** `hasNonEmptyPayload()` тепер розпаковує JSON-рядок із `WebView.evaluateJavascript` через `ClassroomViewModel.unwrapJsString()` і перевіряє наявність елементів через `JSONObject("posts")` / `JSONArray` (раніше `raw.contains("\"posts\":[{")` не спрацьовувало на екранованому рядку `\"posts\":[{`, через що скрейпер чекав до таймауту й відкидав завантажені дописи).

Попередній реліз `v2.6.4`:
- **Виправлення зависання завантаження в `SharedClassroomScraperWebView` (`HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`):** `release(webView, ownerToken)` тепер зупиняє/від'єднує спільний `WebView` лише якщо `requestSeq == ownerToken`, тож `onDispose` попереднього екрана під час навігаційної анімації більше не скасовує завантаження нового екрана; збільшено запасний таймаут SPA-рендерингу (`4500ms` після `onPageFinished`, `10000ms` загальний) при збереженні `75ms` опитування DOM.

Попередній реліз `v2.6.3`:
- **Зображення високої роздільної здатності та cookies (`ClassroomUrlUtils.kt`, `RemoteImage.kt`, `HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`, `ClassroomViewModel.kt`, `ClassroomCache.kt`, `ClassroomCourseScreen.kt`, `ClassroomPostDetailScreen.kt`):** додано `upgradeClassroomImageUrl()` (`=s1600` для `googleusercontent.com` / `ggpht.com`, `sz=w1600` для `drive.google.com/thumbnail`), вибір `srcset` і батьківських `<a href>` у DOM, передачу об'єднаних cookies із `CookieManager` (включно з редіректами) в `RemoteImage`, а також pinch-to-zoom і double-tap zoom у `FullScreenImageDialog`.
- **Швидкий таргетований скрейпінг (`HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`, `ClassroomViewModel.kt`, `ClassroomScreen.kt`, `ClassroomCourseScreen.kt`, `ClassroomDetailScreen.kt`):** впроваджено спільний прогрітий `SharedClassroomScraperWebView` із `stopLoading()`, блокуванням зображень/шрифтів/CSS/аналітики через `shouldInterceptRequest` та `blockNetworkImage`, швидкий 75 мс DOM-полінг із кепом 2500 мс і миттєвим скасуванням попереднього `refreshJob` при новому оновленні чи навігації.

Реалізовано в релізі `v2.6.2`:
- **Мінімалістичні плитки курсів (`ClassroomScreen.kt`, `HiddenClassroomScraper.kt`):** перероблено громіздкі банери на компактні плитки (`CourseTileCard`, ~76.dp) з акцентною смужкою, основним заголовком (`назва • предмет`) та окремим рядком викладача (`teacherName`) без підміни назви курсу.
- **Клікабельні дописи у «Потоці» та очищення DOM (`ClassroomPostDetailScreen.kt`, `ClassroomCourseScreen.kt`, `ClassroomViewModel.kt`, `Routes.kt`, `SchoolTodayApp.kt`):** тап по будь-якому оголошенню відкриває екран деталей допису з автором, датою, повним текстом із клікабельними посиланнями, галереєю зображень та вкладеннями; прибрано DOM-сміття (`"Автор допису:"`, дубль автора, `"Створено"`, дублікати дат, `"–"`, `"Видалені"`, `"Немає коментарів до курсу"`). Мультифото у потоці переведено на `LazyRow` (`StreamImagesGallery`) з індикатором сторінки `1 / N`.
- **Завдання у «Потоці» та деталях (`HiddenDetailExtractor.kt`, `ClassroomDetailScreen.kt`, `Classroom.kt`, `strings.xml`):** пости `"публікує нове завдання"` класифікуються як `StreamPostType.ASSIGNMENT` зі статусним бейджем; прибрано підстановку статусних слів (`"Виконано"`) у заголовок завдання; очищено `"Умова завдання"` від службового тексту, а дедлайн, дату публікації та бали (`pointsText`) винесено в окремі чіпи.
- **Google Meet `intent://` (`ClassroomUrlUtils.kt`, `ClassroomWebViewScreen.kt`, `ClassroomCourseScreen.kt`, `SchoolTodayApp.kt`):** додано розбір `intent://` / `meet.app.goo.gl/?link=...` у чистий `https://meet.google.com/...` і зовнішній запуск через `Intent.ACTION_VIEW` (замість падіння WebView з `ERR_UNKNOWN_URL_SCHEME`); прибрано дубль кнопки Meet у верхній панелі курсу.
- **Прискорення завантаження стрічки (`ClassroomCache.kt`, `ClassroomViewModel.kt`, `HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`):** додано per-course кешування стрічки (`loadCourseStream` / `saveCourseStream`) для stale-while-revalidate і швидке опитування DOM (100ms старт + 150ms інтервал замість довгих статичних затримок).

Попередній реліз `v2.6.1`:
- **Повний редизайн вкладки «Класрум» у стилі Google Classroom:**
  - Головний екран `ClassroomScreen` тепер показує картки активних курсів (`ClassroomCourse`: темний детермінований градієнтний банер, назва, предмет/секція, ім'я вчителя) та кнопку швидкого доступу до глобального `Список завдань` (`ClassroomTodoScreen`).
  - Додано екран курсу `ClassroomCourseScreen` (`Routes.ClassroomCourse`) із шапкою, банером курсу, кнопкою Google Meet (якщо є посилання) і нижнім перемикачем **`Потік`** (хронологічна стрічка оголошень вчителя з розгортанням тексту, inline прев'ю зображень із повноекранним переглядачем, вкладеннями та постами-завданнями) та **`Завдання`** (відфільтровані завдання курсу зі статусами *Призначено / Здано / Пропущено* і дедлайнами).
  - Винесено приховані скрейпери в окремі файли `HiddenClassroomScraper.kt` (курси, стрічка курсу, classwork курсу, глобальний To-Do) та `HiddenDetailExtractor.kt`.
  - Оновлено `ClassroomCache.kt` (`CACHE_VERSION = 3`, потокобезпечний через `Mutex` на `Dispatchers.IO`, кешує курси, стрічки по курсах та завдання) і `RemoteImage.kt` (передає cookies із `CookieManager` для зображень Google Classroom/Drive).

Попередній реліз `v2.5.6`:
- **Виправлення завантаження деталей завдання Google Classroom:** використано спільний `ClassroomViewModel` для `ClassroomScreen`, `ClassroomDetailScreen` і `ClassroomWebViewScreen`; виправлено перезапуск `LaunchedEffect` при асинхронному завантаженні кешу та скидання `isLoadingDetail` при виході; виправлено перевірку `hasDetailContent` через `JSONObject` після розпаковки JS-рядка; додано обробку редіректів на `accounts.google.com`, `onReceivedError`, таймаут 15 с та підтримку типу вкладень `IMAGE`.

Попередній реліз `v2.5.5`:
- **Виправлення парсингу та UI деталей Google Classroom:** розділено назву завдання (`title`), предмет (`courseName`) і дату публікації (`publishedDate`) у `ASSIGNMENTS_EXTRACTOR_JS` / `DETAIL_EXTRACTOR_JS` через `TreeWalker` без злиття сусідніх текстових вузлів; виправлено витяг тексту умови завдання (`Умова завдання`) із повторними спробами для SPA; очищено назви вкладень від префіксів доступності (`"Вкладений файл:"`) та типів (`"PDF:"`, `"Документ:"` тощо); піднято `ClassroomCache` (`CACHE_VERSION = 2`) для автоматичного оновлення кешу.

Попередній реліз `v2.5.4`:
- Надійні фонові сповіщення про оцінки (`AlarmManager` + `WorkManager`).

## 2. Змінені файли та ключова логіка (`v2.6.3`)
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomUrlUtils.kt`: додано `upgradeClassroomImageUrl()`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/components/RemoteImage.kt`: об'єднані Google cookies із `CookieManager` та обробка редіректів.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`: `SharedClassroomScraperWebView`, блокування зайвих ресурсів, 75 мс опитування DOM, екстракція `srcset` / `<a href>`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/viewmodel/ClassroomViewModel.kt`, `ClassroomCache.kt`: `refreshJob?.cancel()`, апгрейд URL зображень при парсингу та читанні з кешу.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomCourseScreen.kt`, `ClassroomDetailScreen.kt`, `ClassroomScreen.kt`: зум у `FullScreenImageDialog`, миттєвий таргетований refresh.
- `AGENTS.md`: зафіксовано правило автокоміту, push і реліз-тегу після кожного виправлення.

Попередня версія (`v2.6.2`):
- `school-today/app/src/main/kotlin/com/schooltoday/app/model/Classroom.kt`: додано `StreamPost.status` і `ClassroomAssignment.pointsText`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/local/ClassroomCache.kt`: `CACHE_VERSION = 4` (зворотна сумісність з v3), додано `loadCourseStream` / `saveCourseStream` для per-course кешу.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomUrlUtils.kt`: нормалізація `intent://` та `meet.app.goo.gl` у `https://meet.google.com/...` і запуск через `ACTION_VIEW`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomPostDetailScreen.kt`: новий екран деталей оголошення зі стрічки курсу.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomScreen.kt`, `ClassroomCourseScreen.kt`, `ClassroomDetailScreen.kt`, `ClassroomWebViewScreen.kt`, `HiddenClassroomScraper.kt`, `HiddenDetailExtractor.kt`, `ClassroomViewModel.kt`, `Routes.kt`, `SchoolTodayApp.kt`, `strings.xml`: оновлення UI, парсингу, навігації та локалізації.

## 3. Архітектурні рішення та обмеження
- **Один таск — одна сесія:** щойно фіча зібрана й закомічена, потрібно коротко оновити `HANDOFF.md`; постійні правила проєкту зафіксовані в `AGENTS.md`.
- **Обов’язкове правило релізів:** кожен push у `origin/main` має супроводжуватися новим тегом `v*` — GitHub Actions (`.github/workflows/ci.yml`) автоматично збирає APK і створює Release.
- **Локальна збірка на цьому Mac:** встановлена лише JDK `25.0.1`, з якою Gradle `8.11.1` не запускається; локальні юніт-тести/збірка потребують JDK 17/21 або виконуються на CI.
- **Швидкість мережі:** `ApiClient` і `RemoteImage` досі використовують `HttpURLConnection` (без спільного HTTP/2 пулу `OkHttpClient`). За потреби прискорення паралельних запитів — це окремий крок.
- **Доменне правило (`AGENTS.md`):** домашнє завдання на урок `L_i` береться з `L_{i-1}.homework`; основний акаунт і «Розклад Насті» не змішувати.

## 4. Точний наступний крок
1. Перевірити статус CI-білду для тегу `v2.6.2` на GitHub Actions і переконатися, що lint, тести та збірка Release APK пройшли без помилок.
2. Перевірити на пристрої оновлений Класрум: мінімалістичні плитки курсів, відкриття звичайних дописів у `ClassroomPostDetailScreen`, мультифото у `LazyRow`, картки завдань, запуск Google Meet без `ERR_UNKNOWN_URL_SCHEME` та миттєве відкриття кешованої стрічки.
3. Якщо буде запит на подальшу оптимізацію мережі — почати з `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` (переведення з `HttpURLConnection` на спільний `OkHttpClient`).
