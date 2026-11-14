# Інструменти розбору APK

Усі скрипти — на чистому Python 3 (єдина зовнішня залежність — `lz4` для
перевірки, але основний декодер власний).

## Порядок роботи

```sh
# 1. XAPK → APK
unzip -o .work/com.schooltoday.schoolapp_5.1.5.xapk -d .work/xapk
mkdir -p .work/base-apk .work/arm64
unzip -o .work/xapk/com.schooltoday.schoolapp.apk -d .work/base-apk
unzip -o .work/xapk/config.arm64_v8a.apk -d .work/arm64

# 2. Бінарний manifest → читабельний XML
python3 tools/axml.py .work/base-apk/AndroidManifest.xml > .work/manifest.xml

# 3. .NET-збірки з libassembly-store.so (296 файлів, 57 МБ)
python3 tools/xalz_extract.py \
  .work/arm64/lib/arm64-v8a/libassembly-store.so .work/assemblies

# 4. Рядки зі збірки (літерали програми або імена типів)
python3 tools/dotnet_strings.py .work/assemblies/202_SchoolApp.dll
python3 tools/dotnet_strings.py .work/assemblies/202_SchoolApp.dll --types

# 5. Декомпіляція C# (потрібен .NET SDK)
export DOTNET_ROOT="$HOME/.dotnet"
export DOTNET_ROLL_FORWARD=Major
~/.dotnet/tools/ilspycmd .work/assemblies/202_SchoolApp.dll \
  -o .work/decompiled/SchoolApp -p

# 6. Карта API з декомпільованого коду
python3 tools/api_scan.py > docs/legacy-api.md
```

## Що всередині

| Файл | Призначення |
| --- | --- |
| `axml.py` | декодер бінарного Android XML (string pool, простори імен, атрибути) |
| `lz4block.py` | LZ4-декодер блоку з підрахунком спожитих байтів (самоперевірка в `__main__`) |
| `xalz_extract.py` | пошук і розпакування XALZ-блобів, імена з таблиці `Module` метаданих PE |
| `dotnet_strings.py` | читання потоків `#US` (літерали) і `#Strings` (імена) |
| `api_scan.py` | регулярки по `SchoolApp.RestService/*.cs` → таблиця ендпоінтів |
| `setup-build-tools.sh` | JDK 21 (Temurin) + Android SDK без Android Studio і без sudo |

## Особливості, на які я наступав

- Довжина LZ4-блоку в XALZ не зберігається, тому `lz4.block.decompress`
  з цілим «хвостом» файлу падає: потрібен власний декодер, який рахує
  спожиті байти.
- Усередині стиснених даних трапляється текст `XALZ`, тому сканувати треба
  послідовно й перевіряти кожен блоб декомпресією, а не брати «наступний
  `XALZ`» як межу.
- Ім'я збірки не лежить на початку потоку `#Strings` — його треба брати з
  таблиці `Module` через маску `valid` і всі лічильники рядків таблиць.
- Temurin JDK для macOS розпаковується в `Contents/Home` — скрипт це вирівнює.
