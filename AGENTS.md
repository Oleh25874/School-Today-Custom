# AGENTS — School Today (Android)

## LANGUAGE RULE (strict)

LANGUAGE RULE: Write all explanations, summaries, and verification reports
strictly in Ukrainian (keep code identifiers in English). Do not output Chinese.

Це правило поширюється на всі відповіді, звіти, код-рев'ю, коментарі в PR та
будь-які тексти, які генерує агент. Код, назви змінних, API та службові
ідентифікатори залишаються англійською.

## Обов'язкове доменне правило: домашнє завдання School Today

У структурах даних School Today (`GetPupilDaybook`, `Lesson`) поле
`lesson.homework` — це завдання, яке **задали НА ЦЬОМУ уроці** `L_i`, і воно
призначене для **наступного уроку цього ж предмета** `L_{i+1}`. Воно **не** є
завданням, яке треба здати на самому `L_i`.

Тому будь-який екран щоденника, фільтр домашніх завдань, віджет або
сповіщення, що показує «здати на цей урок / на сьогодні», **зобов'язаний**
брати його з попереднього уроку того самого предмета:

```text
homeworkDue(L_i) = L_{i-1}.homework
```

- Групувати уроки за `subjectId` або нормалізованою назвою предмета.
- Шукати `L_{i-1}` хронологічно (дата + час початку) у вікні **щонайменше
  14 днів** до обраної дати, поєднуючи мережу й локальний офлайн-кеш.
- `L_i.homework` можна показувати окремим рядком «Задано на наступний урок»,
  але ніколи не як завдання на поточний урок.
- Якщо попереднього уроку немає (перший урок семестру) — «на цей урок»
  порожнє; не підставляти `L_i.homework` замість нього.

Реалізація-еталони: `SchoolApi.homework()`, `DiaryViewModel.loadDayWithHomework()`,
`DiaryScreen` (рядки `homework_due_today` / `homework_assigned_next`).

## Акаунти

Існує два незалежні стеки даних: основний акаунт і ізольований перегляд
«Розклад Насті». Не змішувати їхні сесії, cookies, кеш і репозиторії.

## Робочий процес: один таск — одна сесія

- Якщо користувач явно не попросив інакше, **після кожного виправлення або фічі**
  автоматично виконувати повний цикл публікації: оновити `HANDOFF.md`,
  зробити `git commit`, запушити в `origin/main` і створити/запушити новий
  релізний тег `v*` (`git tag vX.Y.Z && git push origin vX.Y.Z`), щоб GitHub Actions
  (`.github/workflows/ci.yml`) зібрав APK і створив Release.
- Не запускати локально `./gradlew` (на цьому Mac встановлена лише JDK 25,
  локальний Gradle не працює — збірка й тести йдуть через CI) і не писати
  у відповідях пояснень/скарг про локальний Gradle.

## Стек і команди білду (`school-today/`)

- **Стек:** Kotlin, Jetpack Compose (Material 3), `StateFlow` / Coroutines,
  `DataStore` (Preferences), власна система дизайну `LocalAppDesignSpec`
  (`CLASSIC`, `EDITORIAL`, `LIQUID_GLASS`).
- **Команди збірки та перевірки** (потрібна JDK 17 або 21, Gradle `8.11.1`):
  - Юніт-тести: `./gradlew testDebugUnitTest`
  - Lint: `./gradlew lintDebug`
  - Release APK: `./gradlew assembleRelease`

## Стиль коду та UI

- Дотримуватись `kotlin.code.style=official`, уникати дублювання логіки,
  малі одноцільові функції, ранній `return`.
- Усі UI-відступи на сітці `4 / 8 / 12 / 16 / 24.dp`, екрани та картки — через
  `AppScaffold`, `AppCard` і `LocalAppDesignSpec` (деталі в
  `.agent/skills/compose-design/SKILL.md`).
- Усі тексти інтерфейсу — через `strings.xml`, без хардкоду в Composable.
