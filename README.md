# School Today — новий клієнт шкільного щоденника (Kotlin + Jetpack Compose)

Переписування старого додатку School Today (.NET MAUI) на сучасний стек Android з Material 3 Exclusive дизайном.

## SCOPE (MVP)

Узігнуто:
- **Авторизація** — `POST /api/Security/SignIn`, 2FA (код поштою або автентифікатор)
- **Головна** — привітання, розклад на сьогодні, кількість ДЗ, останні новини
- **Календар** — тижневий розклад + події школи (зустрічі, дні народження, новини)
- **Навчання** — сітка: Щоденник, Заохочення, Завдання, Тести (пропущено), Курси (заглушка), Успішність, Табелі й свідоцтва, Електронна бібліотека (заглушка)
- **Клас** — однокласники, стіна класу з реакціями
- **Профіль** — тема (світла/темна/системна), діти, вихід, зміна даних акаунта, підключення дитини, сповіщення

Не в MVP: AI-чат, анонімні повідомлення, магазин/лояльність, оплати, підпис Дія, віджети, майстерні, бібліотека, харчування.

## СТЕК

- Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material 3
- Navigation Compose, Lifecycle ViewModel
- Мережа: `HttpURLConnection` + `org.json` (жодних сторонніх бібліотек)
- Кеш: дисковий JSON (10 хв TTL), cookie-сесія в SharedPreferences
- DI: власний `AppContainer` без Hilt
- MínSdk 26, TargetSdk 35, CompileSdk 35, AGP 8.7.3

## ЗБІРКА

```sh
export JAVA_HOME="$HOME/.jdks/temurin-21"
export ANDROID_HOME="$HOME/android-sdk"
cd school-today
./gradlew assembleDebug
./gradlew assembleRelease
```

APK: `app/build/outputs/apk/{debug,release}/app-{debug,release}.apk`

Release-збірка підписується локальним debug-ключем (`~/.android/debug.keystore`), якщо він є.

## ЕМУЛЯТОР

```sh
$ANDROID_HOME/emulator/emulator -avd st-test -no-window -no-audio \
    -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 2048 &
adb wait-for-device
```

## ПРОГРЕС

Див. `PROGRESS.md` — чекліст етапів із статусами.

## ЛІЦЕНЗІЯ

Приватний проєкт.
