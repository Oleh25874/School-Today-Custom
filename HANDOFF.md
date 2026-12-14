# HANDOFF — School Today (Android)

## 1. Поточна мета та статус
Проєкт **School Today** (`/Users/oleh/Documents/Default Project/school-today`) — Android-клієнт на Jetpack Compose. Останній запушений реліз у `origin/main` — **`v2.6.1`**.

Реалізовано в релізі `v2.6.1` (фікс компіляції `v2.6.0`):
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

## 2. Змінені файли та ключова логіка
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/SchoolTodayApp.kt`: спільний `ClassroomViewModel` для екранів `Classroom`, `ClassroomDetail` і `ClassroomWeb`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomDetailScreen.kt`: виправлено `LaunchedEffect`/`DisposableEffect` завантаження деталей, обробку редіректів/помилок/таймауту в `HiddenDetailExtractor`, fallback заголовка `img[alt]` у `DETAIL_EXTRACTOR_JS`, додано іконку для `ClassroomAttachmentType.IMAGE`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/viewmodel/ClassroomViewModel.kt`: додано `onDetailAuthRequired()`, `hasDetailContent()`, розпізнавання зображень у `detectAttachmentType()`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/model/Classroom.kt` і `school-today/app/src/main/res/values/strings.xml`: додано `ClassroomAttachmentType.IMAGE` та локалізований рядок `classroom_type_image`.

## 3. Архітектурні рішення та обмеження
- **Один таск — одна сесія:** щойно фіча зібрана й закомічена, потрібно коротко оновити `HANDOFF.md`; постійні правила проєкту зафіксовані в `AGENTS.md`.
- **Обов’язкове правило релізів:** кожен push у `origin/main` має супроводжуватися новим тегом `v*` — GitHub Actions (`.github/workflows/ci.yml`) автоматично збирає APK і створює Release.
- **Локальна збірка на цьому Mac:** встановлена лише JDK `25.0.1`, з якою Gradle `8.11.1` не запускається; локальні юніт-тести/збірка потребують JDK 17/21 або виконуються на CI.
- **Швидкість мережі:** `ApiClient` і `RemoteImage` досі використовують `HttpURLConnection` (без спільного HTTP/2 пулу `OkHttpClient`). За потреби прискорення паралельних запитів — це окремий крок.
- **Доменне правило (`AGENTS.md`):** домашнє завдання на урок `L_i` береться з `L_{i-1}.homework`; основний акаунт і «Розклад Насті» не змішувати.

## 4. Точний наступний крок
1. Перевірити статус CI-білду для тегу `v2.6.1` на GitHub Actions і переконатися, що lint, тести та збірка APK пройшли без помилок.
2. Перевірити на пристрої новий Класрум: завантаження карток курсів, стрічку курсу («Потік» із фото/вкладеннями/завданнями), вкладку «Завдання» та «Список завдань».
3. Якщо буде запит на подальшу оптимізацію мережі — почати з `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` (переведення з `HttpURLConnection` на спільний `OkHttpClient`).
