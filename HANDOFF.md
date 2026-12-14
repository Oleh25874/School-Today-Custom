# HANDOFF — School Today (Android)

## 1. Поточна мета та статус
Проєкт **School Today** (`/Users/oleh/Documents/Default Project/school-today`) — Android-клієнт на Jetpack Compose. Останній запушений реліз у `origin/main` — **`v2.5.5`**.

Реалізовано в релізі `v2.5.5`:
- **Виправлення парсингу та UI деталей Google Classroom:** розділено назву завдання (`title`), предмет (`courseName`) і дату публікації (`publishedDate`) у `ASSIGNMENTS_EXTRACTOR_JS` / `DETAIL_EXTRACTOR_JS` через `TreeWalker` без злиття сусідніх текстових вузлів; виправлено витяг тексту умови завдання (`Умова завдання`) із повторними спробами для SPA; очищено назви вкладень від префіксів доступності (`"Вкладений файл:"`) та типів (`"PDF:"`, `"Документ:"` тощо); піднято `ClassroomCache` (`CACHE_VERSION = 2`) для автоматичного оновлення кешу.

Попередній реліз `v2.5.4`:
- Надійні фонові сповіщення про оцінки (`AlarmManager` + `WorkManager`).

## 2. Змінені файли та ключова логіка
- `school-today/app/src/main/kotlin/com/schooltoday/app/model/Classroom.kt`: додано `publishedDate` у `ClassroomAssignment`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/local/ClassroomCache.kt`: додано `CACHE_VERSION = 2` та збереження/читання `publishedDate`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomScreen.kt`: оновлено `ASSIGNMENTS_EXTRACTOR_JS` (`TreeWalker` + роздільні поля) та `ClassroomAssignmentCard`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/ClassroomDetailScreen.kt`: оновлено `HiddenDetailExtractor` (повторні спроби), `DETAIL_EXTRACTOR_JS` (витяг `title`, `courseName`, `publishedDate`, `dueText`, `description`), та UI-відображення окремих полів.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/viewmodel/ClassroomViewModel.kt`: додано `splitConcatenatedMeta()`, `cleanAttachmentTitle()` та оновлено `parseDetailJson()` / `onDetailExtracted()`.

## 3. Архітектурні рішення та обмеження
- **Один таск — одна сесія:** щойно фіча зібрана й закомічена, потрібно коротко оновити `HANDOFF.md`; постійні правила проєкту зафіксовані в `AGENTS.md`.
- **Обов’язкове правило релізів:** кожен push у `origin/main` має супроводжуватися новим тегом `v*` — GitHub Actions (`.github/workflows/ci.yml`) автоматично збирає APK і створює Release.
- **Локальна збірка на цьому Mac:** встановлена лише JDK `25.0.1`, з якою Gradle `8.11.1` не запускається; локальні юніт-тести/збірка потребують JDK 17/21 або виконуються на CI.
- **Швидкість мережі:** `ApiClient` і `RemoteImage` досі використовують `HttpURLConnection` (без спільного HTTP/2 пулу `OkHttpClient`). За потреби прискорення паралельних запитів — це окремий крок.
- **Доменне правило (`AGENTS.md`):** домашнє завдання на урок `L_i` береться з `L_{i-1}.homework`; основний акаунт і «Розклад Насті» не змішувати.

## 4. Точний наступний крок
1. Перевірити статус CI-білду для тегу `v2.5.5` на GitHub Actions і переконатися, що APK зібрався без помилок.
2. Перевірити на пристрої екран списку й деталей Google Classroom (розділення `title`/`courseName`/`publishedDate`, текст умови завдання та очищені назви вкладень).
3. Якщо буде запит на подальшу оптимізацію мережі — почати з `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` (переведення з `HttpURLConnection` на спільний `OkHttpClient`).
