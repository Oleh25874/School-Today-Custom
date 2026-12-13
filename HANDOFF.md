# HANDOFF — School Today (Android)

## 1. Поточна мета та статус
Проєкт **School Today** (`/Users/oleh/Documents/Default Project/school-today`) — Android-клієнт на Jetpack Compose. Останній запушений реліз у `origin/main` — **`v2.5.4`**.

Реалізовано в релізі `v2.5.4`:
- **Надійні фонові сповіщення про оцінки:** переведено планування перевірок на гібридну схему `AlarmManager.setAndAllowWhileIdle` (`GradeCheckAlarmReceiver`) + expedited `OneTimeWorkRequest` із резервним `PeriodicWorkRequest` (`KEEP` при старті застосунку, щоб відкриття не скидало таймер). Додано відновлення розкладу після `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`, дедуплікацію частих перевірок (`lastCheckAtMs`), `getForegroundInfo()` у `GradeCheckWorker` та кнопку «Дозволити роботу у фоні» (`BatteryOptimizationHint`) у налаштуваннях профілю.

## 2. Змінені файли та ключова логіка
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/notifications/GradeCheckAlarmReceiver.kt`: ресивер для `ACTION_CHECK_GRADES`, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/notifications/GradeNotificationScheduler.kt`: гібридний планувальник (`AlarmManager.setAndAllowWhileIdle` + `WorkManager` `KEEP` при `syncIfEnabled()` + `OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`).
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/notifications/GradeCheckWorker.kt`: `KEY_FORCE`, дедуплікація за `lastCheckAtMs` (`wasCheckedRecently()`), `getForegroundInfo()`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/data/settings/GradeNotificationStore.kt`: збереження `lastCheckAtMs`.
- `school-today/app/src/main/AndroidManifest.xml`: дозволи `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` та реєстрація `GradeCheckAlarmReceiver`.
- `school-today/app/src/main/kotlin/com/schooltoday/app/ui/screens/SettingsScreen.kt`, `school-today/app/src/main/res/values/strings.xml`: `BatteryOptimizationHint` у `GradeNotificationsSection`.

## 3. Архітектурні рішення та обмеження
- **Один таск — одна сесія:** щойно фіча зібрана й закомічена, потрібно коротко оновити `HANDOFF.md`; постійні правила проєкту зафіксовані в `AGENTS.md`.
- **Обов’язкове правило релізів:** кожен push у `origin/main` має супроводжуватися новим тегом `v*` — GitHub Actions (`.github/workflows/ci.yml`) автоматично збирає APK і створює Release.
- **Локальна збірка на цьому Mac:** встановлена лише JDK `25.0.1`, з якою Gradle `8.11.1` не запускається; локальні юніт-тести/збірка потребують JDK 17/21 або виконуються на CI.
- **Швидкість мережі:** `ApiClient` і `RemoteImage` досі використовують `HttpURLConnection` (без спільного HTTP/2 пулу `OkHttpClient`). За потреби прискорення паралельних запитів — це окремий крок.
- **Доменне правило (`AGENTS.md`):** домашнє завдання на урок `L_i` береться з `L_{i-1}.homework`; основний акаунт і «Розклад Насті» не змішувати.

## 4. Точний наступний крок
1. Перевірити статус CI-білду для тегу `v2.5.4` на GitHub Actions і переконатися, що APK зібрався без помилок.
2. Перевірити на пристрої, що фонові сповіщення приходять за розкладом (кожні 2 години) при вимкненому екрані, а також роботу кнопки «Дозволити роботу у фоні».
3. Якщо буде запит на подальшу оптимізацію мережі — почати з `school-today/app/src/main/kotlin/com/schooltoday/app/data/remote/ApiClient.kt` (переведення з `HttpURLConnection` на спільний `OkHttpClient`).
