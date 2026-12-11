# HANDOFF — School Today (Android)

## 1. Поточна мета та статус
Проєкт **School Today** (`/Users/oleh/Documents/Default Project/school-today`) — Android-клієнт на Jetpack Compose. Останній запушений реліз у `origin/main` — **`v2.5.3`**.

Реалізовано в релізі `v2.5.3`:
- **Офлайн-режим і кеш:** виправлено `OfflineBanner` (показує «Дані з кешу» лише коли кеш для поточного запиту реально існує, інакше «Офлайн-режим»), додано індивідуальні таймаути для секцій `fetchSnapshot()` (`10с`), щоб повільний запит не блокував збереження інших секцій («Успішність», «Табелі й свідоцтва»).
- **Повний фоновий прогрів кешу всіх екранів:** `startupGate` відкривається одразу за наявності локальної сесії; `currentSnapshot()` не блокується на `syncMutex`; у фоні прогріваються сусідні тижні розкладу/щоденника, повідомлення всіх чатів та графіки відключень світла (`OutageRepository.preloadCache()`).
- **Вчителі та HTML-сутності:** `decodeHtmlEntities()` застосовується при парсингу `pupilGroups()` і `daybook()` у `SchoolApi`, а `ClassViewModel.mergeTeachers()` нормалізує імена та дедуплікує предмети (прибираючи суфікси підгруп `[...]`).
- **Шкала відключень світла (`OutagesScreen`):** у `TimelineAxisLabels` увімкнено перевірку `!overlaps` для всіх міток, щоб сусідні інтервали не накладалися.

## 2. Змінені файли та ключова логіка
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/SchoolApi.kt`:
  - `extractImageFromAttachment()` спершу читає `StorageURL`/`PreviewStorageURL` і пропускає `id`/`name`/`fileName`.
  - `extractAvatarCandidate()` розбирає вкладений `JSONObject` (`Photo` тощо) замість `optString()`.
  - `pupilTeachersFromPartial()` парсить HTML `PupilTeachersPartial` (ПІБ, предмети, фото Azure Blob, `recipientID`).
  - `homework()` приймає `loadDay` для перевикористання кешу `daybook`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/Json.kt`: `decodeHtmlEntities()` декодує `&#x...;` і `&#...;` (фікс `Старак Мар&#x27;ян`).
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` та `AppContainer.kt`: `onUnauthorized` зроблено `suspend` під `Mutex`, повтор запиту обмежено однією спробою (`allowRetry = false`); `startupGate.complete(Unit)` відкривається одразу після `auth.restore()`, а `cachedRemote.sync()` і `cachedNastyaRemote.sync()` ідуть паралельно у фоні.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/repository/SnapshotSchoolRepository.kt`, `RemoteSchoolRepository.kt`, `SnapshotStore.kt`, `SnapshotJson.kt`: піднято `SnapshotJson.VERSION = 3`, додано кеш `chatMessages`, таймаути `sync()` (`12с`/`20с`), неблокуючий `currentSnapshot()`, прибрано `fd.sync()`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/components/RemoteImage.kt`: додано дисковий кеш і прибрано діагностику.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/OutagesScreen.kt`: стрілка часу в `HourlyTimelineBar` і `TimelineAxisLabels` на `Layout`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/components/AppDesignComponents.kt`: прибрано `.blur(56.dp)` у `AppScaffold`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/SettingsScreen.kt`: видалено секцію діагностики API (`ApiDiagnostics.kt` видалено).

## 3. Архітектурні рішення та обмеження
- **Один таск — одна сесія:** щойно фіча зібрана й закомічена, потрібно коротко оновити `HANDOFF.md`; постійні правила проєкту зафіксовані в `AGENTS.md`.
- **Обов’язкове правило релізів:** кожен push у `origin/main` має супроводжуватися новим тегом `v*` — GitHub Actions (`.github/workflows/ci.yml`) автоматично збирає APK і створює Release.
- **Локальна збірка на цьому Mac:** встановлена лише JDK `25.0.1`, з якою Gradle `8.11.1` не запускається; локальні юніт-тести/збірка потребують JDK 17/21 або виконуються на CI.
- **Швидкість мережі:** `ApiClient` і `RemoteImage` досі використовують `HttpURLConnection` (без спільного HTTP/2 пулу `OkHttpClient`). За потреби прискорення паралельних запитів — це окремий крок.
- **Доменне правило (`AGENTS.md`):** домашнє завдання на урок `L_i` береться з `L_{i-1}.homework`; основний акаунт і «Розклад Насті» не змішувати.

## 4. Точний наступний крок
1. Перевірити статус CI-білду для тегу `v2.5.3` на GitHub Actions і переконатися, що APK зібрався без помилок.
2. Перевірити на пристрої офлайн-режим на екранах «Успішність» / «Табелі й свідоцтва», відсутність дублікатів у вкладці «Вчителі» та відсутність накладання міток часу на екрані «Відключення світла».
3. Якщо буде запит на подальшу оптимізацію мережі — почати з `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` (переведення з `HttpURLConnection` на спільний `OkHttpClient`).
