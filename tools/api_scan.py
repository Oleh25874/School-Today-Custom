#!/usr/bin/env python3
"""Складає карту API старого застосунку з декомпільованого коду SchoolApp.

Читає .work/decompiled/SchoolApp/SchoolApp.RestService/*.cs і витягує виклики
виду `_ExchangeService.Get<T>(base + "/Action", new { ... })`.

Використання:
  python3 tools/api_scan.py > docs/legacy-api.md
"""
import glob
import os
import re
import sys
from collections import defaultdict

ROOT = ".work/decompiled/SchoolApp"
VERBS = {"Get": "GET", "Post": "POST", "PostAsParams": "POST (query/params)",
         "Put": "PUT", "Delete": "DELETE"}

CALL = re.compile(
    r'_ExchangeService\.(\w+)<([^>]+)>\(\s*(GetBaseResource\(\)\s*\+\s*)?'
    r'"(/[^"]*)"\s*'
    r'(?:,\s*(new\s*\{[^}]*\}|[A-Za-z_][\w.]*))?'
)
BASE = re.compile(r'GetBaseResource\(\)\s*\{\s*return\s*"([^"]+)"')


def scan() -> dict[str, list[tuple]]:
    groups: dict[str, list[tuple]] = defaultdict(list)
    for path in sorted(glob.glob(os.path.join(ROOT, "SchoolApp.RestService", "*.cs"))):
        text = open(path, encoding="utf-8", errors="replace").read()
        m = BASE.search(text)
        base = m.group(1) if m else ""
        for call in CALL.finditer(text):
            method, rtype, _joined, action, params = call.groups()
            params = " ".join((params or "").split())
            params = re.sub(r"\(\s*object\s*\)", "", params)
            endpoint = base + action
            groups[endpoint.split("/")[1] if "/" in endpoint else endpoint].append(
                (VERBS.get(method, method), endpoint, rtype.strip(), params)
            )
    return groups


def main() -> int:
    groups = scan()
    total = sum(len(v) for v in groups.values())
    print("# Відновлений API School Today\n")
    print("Джерело: декомпільований `SchoolApp.dll` (ilspycmd) → "
          "`SchoolApp.RestService/*.cs`.\n")
    print("## Загальні відомості\n")
    print("| Параметр | Значення |")
    print("| --- | --- |")
    print('| Основний хост | `https://school-today.com` |')
    print('| Резервний хост | `https://school-today.azurewebsites.net` |')
    print('| Авторизація | forms-auth на cookie (`TokenCookie`), '
          'вхід через `https://school-today.com/api/Auth/{scheme}` |')
    print("| Формат | JSON, параметри GET — query string, POST — тіло або query |")
    print(f"| Виявлено викликів | {total} у {len(groups)} контролерах |\n")
    print("Cookie-авторизація означає, що новому клієнту достатньо тримати "
          "cookie після логіна й надсилати її з кожним запитом — окремих "
          "Bearer-токенів немає.\n")

    for controller in sorted(groups):
        rows = sorted(set(groups[controller]))
        print(f"## {controller} ({len(rows)})\n")
        print("| Метод | Шлях | Відповідь | Параметри |")
        print("| --- | --- | --- | --- |")
        for verb, endpoint, rtype, params in rows:
            params = params.replace("|", "\\|")[:120]
            print(f"| {verb} | `{endpoint}` | `{rtype}` | {params or '—'} |")
        print()
    return 0


if __name__ == "__main__":
    sys.exit(main())
