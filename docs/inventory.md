# Інвентар старого застосунку School Today 5.1.5

## Джерело й метод

| Крок | Інструмент | Результат |
| --- | --- | --- |
| XAPK → APK | `unzip` | базовий APK 8,9 МБ + `config.arm64_v8a` 45 МБ + `config.xhdpi` + `config.en` |
| Бінарний `AndroidManifest.xml` | `tools/axml.py` (власний AXML-декодер) | `AndroidManifest.xml` у читабельному вигляді |
| .NET-збірки з `libassembly-store.so` | `tools/xalz_extract.py` + `tools/lz4block.py` | 296 збірок, 57 МБ, зокрема `SchoolApp.dll` (9,1 МБ) і `SchoolApp.Shared.dll` |
| C#-код | `ilspycmd` (через .NET SDK 9) | 392 файли в `SchoolApp`, 569 файлів у `Shared` |
| Рядки й API | `tools/dotnet_strings.py`, `tools/api_scan.py` | `docs/legacy-api.md` |

Усі проміжні артефакти лежать у `.work/` і не входять у репозиторій.

## Що це за застосунок

**School Today** — шкільний щоденник для батьків, учнів і вчителів.

| Параметр | Значення |
| --- | --- |
| Пакет | `com.schooltoday.schoolapp` |
| Версія | 5.1.5 (versionCode 400216) |
| minSdk / targetSdk | 24 / 36 |
| Технології | **.NET MAUI** (раніше Xamarin.Forms), C# |
| Розмір | 52 МБ XAPK; 43 МБ з них — нативні бібліотеки |
| Бекенд | `https://school-today.com` (+ резервний `school-today.azurewebsites.net`) |

Стек підтверджують: `assets/MauiMaterialAssets.ttf`, `libmonosgen-2.0.so`,
`libmonodroid.so`, `libSkiaSharp.so`, `libHarfBuzzSharp.so`, теки `commonMain/`,
`webMain/`, `nativeMain/` у APK.

Сторонні бібліотеки, які впливають на вагу й вигляд:

- **Syncfusion** (25+ модулів: Scheduler, Charts, ListView, Popup, TabView, NavigationDrawer…);
- `CommunityToolkit.Maui`, `FFImageLoading.Maui`, `UserDialogs`;
- `ZXing.Net.MAUI` (сканування QR/штрихкодів);
- `Sentry` (креші й телеметрія);
- `Microsoft.Identity.Client` (MSAL, OAuth-вікна для зовнішніх входів).

## Чому застосунок гальмує — конкретні причини

1. **Власний рантайм.** Кожен запуск піднімає mono + Skia + HarfBuzz ≈ 43 МБ
   нативних бібліотек. Це холодний старт, якого нативний Android не має.
2. **Skia-рендеринг замість нативного.** Уся верстка малюється вручну, тому
   списки й анімації коштують дорожче, ніж `RecyclerView`/Compose.
3. **Важкі контроли Syncfusion.** Scheduler і ListView — найважчі компоненти
   бібліотеки, а саме вони на головних екранах.
4. **Кеш на Akavache + SQLite.** Кожен виклик сервісу проходить через
   `CacheManager.GetServiceOrCacheValue`, часто з рядковими ключами й
   серіалізацією — це помітна робота в UI-потоці.
5. **164 екрани в одній збірці.** Головний екран стартує разом із реєстрацією
   десятків залежностей, тому старт важкий.

Висновок: лаги — не баг, а властивість стеку. Тому переписування на
Kotlin + Compose дає не «трохи швидше», а інший клас швидкодії.

## Масштаб застосунку

| Показник | Значення |
| --- | --- |
| Екранів (`*Page`) | **164** |
| Файлів C# у застосунку | 392 |
| Файлів моделей/утиліт | 569 |
| REST-контролерів | 35 |
| Викликів API | 172 |
| Рядків локалізації (en) | ~900 |

Це важливо для планування: «відтворити все» — це не один етап, а кілька
місяців роботи. Нижче — розподіл екранів за областями, з якого видно, що
розумний MVP покриває 4–6 екранів.

## Екрани за областями

| Область | Екранів | Ключові екрани |
| --- | --- | --- |
| Users (вхід і профіль) | 9 | `UserSignInPage`, `UserSignUpPage`, `UserForgotPasswordPage`, `UserProfilePage`, `UserChangePasswordPage`, `UserChangeEmailPage`, `UserNotificationPage`, `ConnectUsersPage` |
| Diaries (оцінки) | 10 | `PupilDiaryListPage`, `PupilMarkListPage`, `DisciplineDiaryListPage`, `PupilMissedLessonsPopupPage`, `MarkNumberPopupPage`, `MarkSelectionPopupPage` |
| Lessons (розклад і уроки) | 7 | `TimetablePage`, `TimetableItemPage`, `TimetableItemEditPage`, `LessonHomeworkAnswerPage` |
| PupilDaybook (ДЗ) | 4 | `PupilDaybookPage`, `PupilLessonTaskPage`, `PupilTestListPage`, `TeacherTestListPage` |
| AppMain | 1 | `MainPage` (оболонка з вкладками) |
| Chat | 7 | `ChatListPage`, `ChatPage`, `ChatMembersPopupPage` тощо |
| Messages | 3 | `MessageListPage`, `MessageMainListPage` |
| News | 4 | `NewsListPage`, `NewsPage`, `NewsSendPage`, `PublicNewsListPage` |
| Calendar | 2 | `CalendarPage` |
| PupilReport | 7 | `PupilReportPage`, звіти, сертифікати |
| Pupils / Teachers | 9 | профілі, класна стіна |
| PupilPresence | 3 | відвідуваність |
| PupilPoint | 4 | бали |
| PupilPayment, PupilPayment2 | 4 | оплати й баланс |
| Meals / Menu | 5 | харчування |
| Library, ElectronicLibrary | 6 | бібліотека |
| Shop, Loyalty | 3 | магазин, бонуси |
| UserTasks | 7 | задачі й дедлайни |
| Workshops | 7 | гуртки |
| Polls | 4 | опитування |
| ParentForms | 2 | заяви батьків |
| DocumentSign | 1 | підпис через «Дію» |
| Course | 4 | курси |
| AIChat | 1 | AI-асистент |
| AnonymousMessages | 3 | анонімні повідомлення |
| SchoolServices | 2 | платні послуги |
| AppWidget(ы) | — | віджети робочого столу |
| Connection / AppUpdate / DataStorage | 3 | службові |

## Рекомендований обсяг нового застосунку

**MVP (те, що дає 90% щоденного використання):**

1. Вхід (email + пароль + 2FA), збереження сесії.
2. Розклад: день і тиждень, вибір дитини, якщо їх кілька.
3. Щоденник: оцінки за період, пропуски, середній бал.
4. Домашні завдання: список на день/тиждень, позначка «виконано».
5. Профіль: дитина, клас, школа, вихід.

**Друга черга:** чат, повідомлення, новини, відвідуваність, бали, звіти.

**Не переносимо:** AI-чат, анонімні повідомлення, магазин, бонуси, оплати,
підпис через «Дію», віджети, гуртки, бібліотека. Це окремі продукти, і кожен
тягне свої залежності.

## Модель даних (ключові DTO зі `SchoolApp.Shared`)

| DTO | Призначення |
| --- | --- |
| `UserGeneralInfoModel` | користувач, школи, діти, ролі, права |
| `AuthTokenModel` | результат входу (токен/сесія) |
| `TimetableItemModel` | урок: `TimetableID`, `Topic`, `Notes`, `VideoConferenceLink`, час, кабінет, вчитель, предмет |
| `DiaryData`, `PupilDiaryData` | щоденник за період |
| `DiaryDisciplineModel`, `DiaryDisciplineClassLessonModel` | предмет і уроки |
| `DiaryDisciplineLessonMarkModel`, `DiaryLessonPupilMarkModel` | оцінки за урок |
| `DiaryDisciplinePeriodMissedLessonModel` | пропуски |
| `PupilDaybookData`, `HomeworkStatus`, `HomeworksWidget` | домашні завдання та їх статуси |
| `PupilMarkData`, `PupilProgressData` | оцінки й прогрес |
| `SchoolDataModel`, `PublicInfoModel` | школа, класи, налаштування |
| `PupilPresenceModel`, `PupilPointModel` | відвідуваність, бали |

Усі моделі — прості POCO з `PascalCase`-полями (сервер віддає JSON саме так).

## Авторизація й сесія

- Класичний **forms-auth на cookie**: після входу сервер ставить
  `TokenCookie`, клієнт надсилає її з кожним запитом. Bearer-токенів немає.
- Вхід: `POST https://school-today.com/api/Auth/{scheme}` з email і паролем.
- Підтримується **2FA**: TOTP-код або код на email (`IsTwoFactorRequired`,
  `IsEmailCode`), плюс повторне надсилання коду.
- Відновлення пароля — окремий екран і лист.
- Додатково підключений MSAL (`microsoft.identity.client`), тобто є варіант
  входу через зовнішнього провайдера.
- Після входу завантажується `UserGeneralInfoModel`: список дітей, шкіл, ролей.
  Саме він визначає, які вкладки показувати.

Деталі ендпоінтів — у [`legacy-api.md`](legacy-api.md).

## Дизайн-факти старого застосунку

| Аспект | Як зроблено |
| --- | --- |
| Шрифти | `Regular.ttf`, `Bold.ttf`, `Medium.ttf` + рукописні `Handlee`, `Boogaloo`, `KaushanScript`, `PinyonScript` |
| Іконки | FontAwesome (`.otf` + SVG з jsDelivr підвантажувались у рантаймі) |
| Кольори | Bootstrap-палітра: `#0d6efd`, `#28a745`, `#dc3545`, `#ffc107`, `#17a2b8`, `#6f42c1`, `#e83e8c`, `#212529` |
| Локалізація | `ResourceStrings` на en/uk/ru; en — 900 рядків, uk — окремий satellite-ресурс |
| Тема | Світла, з матеріальними елементами; темної теми немає |
| Часова зона | `Europe/Kiev` |

Для нового застосунку це означає: палітру й семантику кольорів беремо
(зелений — добре, червоний — пропуск, синій — акцент), але візуальну мову
будуємо заново на Material 3 Expressive. FontAwesome не потрібен — є
Material Symbols.

## Що не можна переносити

- **Syncfusion** — комерційна ліцензія, ключ зашитий у коді
  (`AppConstants.SyncfusionLicenseKey`). У новому застосунку не
  використовується взагалі.
- **Sentry DSN** і ключі — не копіюємо в репозиторій.
- **Дизайн 1:1** — за рішенням користувача робимо повний редизайн.

## Висновки для нового застосунку

1. Архітектура: один модуль `:app` + `:core:*` за потреби; MVVM на
   `ViewModel` + `StateFlow`, без Hilt на старті (ручний DI простіший для 6 екранів).
2. Мережа: `OkHttp` + `kotlinx.serialization`, `CookieJar` для сесії.
3. Сховище: Room для розкладу/оцінок/ДЗ, DataStore для сесії й налаштувань.
4. Продуктивність: `LazyColumn` з ключами, іммутабельні моделі, жодної роботи
   в композиції; baseline profile на етапі полірування.
5. Локалізація: `values-uk` як основна, `values-en` — другорядна.
