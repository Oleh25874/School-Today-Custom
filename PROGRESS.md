# PROGRESS — School Today (переписування на Kotlin + Compose)

Останнє оновлення: 2026-11-14

## Як відновлювати роботу

1. Прочитати цей файл повністю.
2. Подивитися `git log --oneline -10` — фактичний стан коду.
3. Взяти **рівно один** перший незавершений пункт із чекліста.
4. Наприкінці оновити статуси, дописати «Наступний крок» і зробити коміт.

Робоча папка: `/Users/oleh/Documents/Default Project`

## Структура

| Шлях | Що там |
| --- | --- |
| `.work/` | проміжні артефакти: XAPK, розпакований APK, .NET-збірки, декомпільований код (не в git) |
| `tools/` | власні Python-інструменти розбору APK/AXML/XALZ і сканер API |
| `docs/` | `inventory.md` (інвентар) і `legacy-api.md` (відновлений API) |
| `school-today/` | майбутній Android-проєкт (Kotlin + Compose) |

## Середовище

| Інструмент | Стан |
| --- | --- |
| Java | 25 у `/usr/bin`, для збірки потрібен JDK 21 → `~/.jdks/temurin-21` |
| Android SDK | `~/android-sdk` (встановлюється `tools/setup-build-tools.sh`) |
| .NET SDK 9 | `~/.dotnet` (потрібен лише для декомпіляції, у проєкті не використовується) |
| ilspycmd | `~/.dotnet/tools/ilspycmd`, запускати з `DOTNET_ROLL_FORWARD=Major` |

## Чекліст

| # | Етап | Статус |
| --- | --- | --- |
| 0 | Інвентар старого застосунку | **готово** |
| 0b | Середовище збірки (JDK 21 + Android SDK + перевірочна збірка) | **готово** |
| 1 | Каркас проєкту: Gradle KTS, version catalog, Compose, навігація, тема | **частково**: проєкт збирається, навігації ще немає |
| 2 | Дизайн-система: типографіка, відступи, компоненти, світла/темна тема | не розпочато |
| 3 | Екрани на статичних даних: розклад, оцінки, ДЗ, профіль, вхід | не розпочато |
| 4 | Шар даних: Room + DataStore, репозиторії за інтерфейсами | не розпочато |
| 5 | Мережа й вхід: OkHttp + cookie-сесія, `/api/Auth`, 2FA | не розпочато |
| 6 | Продуктивність: ключі LazyColumn, стабільні моделі, baseline profile | не розпочато |
| 7 | Полірування: анімації, splash, іконка, локалізація uk | не розпочато |
| 8 | README + збірка debug APK | не розпочато |

## Збірка (перевірено)

```sh
export JAVA_HOME="$HOME/.jdks/temurin-21"
export ANDROID_HOME="$HOME/android-sdk"
cd school-today
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk  (16 МБ debug)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Перевірено: `BUILD SUCCESSFUL`, APK `com.schooltoday.app`, minSdk 26, targetSdk 35,
compileSdk 35, AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, Gradle 8.11.1.

Пастка з wrapper: `gradle wrapper` падає на перевірці URL дистрибутива
(JVM не проходить HEAD до `services.gradle.org`), тому в
`gradle-wrapper.properties` стоїть `validateDistributionUrl=false`, а
дистрибутив закешовано в `~/.gradle/wrapper/dists`. На іншій машині wrapper
завантажить Gradle звичайним шляхом.

## Що зроблено (етап 0)

- XAPK `com.schooltoday.schoolapp_5.1.5.xapk` скопійовано в `.work/` і розпаковано.
- Підтверджено стек: **.NET MAUI**, 43 МБ нативних бібліотек, Syncfusion, Sentry, MSAL.
- Написано `tools/axml.py` — декодер бінарного Android XML (працює, manifest читається).
- Написано `tools/lz4block.py` + `tools/xalz_extract.py` — витягнуто **296 .NET-збірок**
  (57 МБ) із `libassembly-store.so`, з коректними іменами з метаданих PE.
- Написано `tools/dotnet_strings.py`, `tools/api_scan.py`.
- Декомпільовано `SchoolApp.dll` (392 файли) і `SchoolApp.Shared.dll` (569 файлів) через `ilspycmd`.
- Зібрано `docs/inventory.md`: стек, причини лагів, 164 екрани за областями,
  рекомендований MVP, модель даних, авторизація, дизайн-факти.
- Зібрано `docs/legacy-api.md`: 172 виклики API у 35 контролерах, хости, cookie-авторизація.

## Важливі рішення

- **Обсяг:** повний застосунок — 164 екрани, це місяці. MVP: вхід, розклад,
  щоденник (оцінки), домашні завдання, профіль. Решта — друга черга.
- **Дизайн:** повний редизайн на Material 3 Expressive, не копія старого вигляду.
- **Дані:** авторизація й синхронізація потрібні; архітектура — репозиторій за
  інтерфейсом, локальне сховище як основне джерело, мережа як окремий шар.
- **Залежності:** без Syncfusion і Sentry; лише стабільні AndroidX/Compose.
- **Мова UI:** українська (основна), англійська — другорядна.

## Відомі обмеження

- `ilspycmd` 9.0 дає частковий C# (async-машини станів), тому API відновлено
  регулярками по викликах `_ExchangeService.*`, а не повним аналізом типів.
- Українські рядки (≈900) лежать у satellite-ресурсі всередині `SchoolApp.dll`;
  витягнути їх можна через таблицю `ManifestResource` — окрема задача.
- XAML старого застосунку скомпільований у BAML і не декомпільований; для
  інвентарю він не потрібен.

## Наступний крок

Етап 1 (завершити каркас): додати навігацію (`navigation-compose` з типами
маршрутів), структуру пакетів `core/ui|data|network` та `feature/*`, екран-заглушку
входу, і лише після цього переходити до дизайн-системи (етап 2).
