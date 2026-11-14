#!/usr/bin/env python3
"""Витягує текстові рядки з .NET-збірки (PE/CLI):

  #US      — усі строкові літерали програми (UTF-16)
  #Strings — імена типів, методів, полів

Використання:
  python3 tools/dotnet_strings.py <assembly.dll> [--types]
"""
import struct
import sys


def read_compressed(blob: bytes, pos: int) -> tuple[int, int]:
    b = blob[pos]
    if b & 0x80 == 0:
        return b, pos + 1
    if b & 0xC0 == 0x80:
        return ((b & 0x3F) << 8) | blob[pos + 1], pos + 2
    return (
        ((b & 0x1F) << 24)
        | (blob[pos + 1] << 16)
        | (blob[pos + 2] << 8)
        | blob[pos + 3],
        pos + 4,
    )


def streams(blob: bytes) -> dict[str, tuple[int, int]]:
    root = blob.find(b"BSJB")
    if root < 0:
        raise ValueError("не знайдено метаданих CLR (BSJB)")
    pos = root + 4 + 2 + 2 + 4
    (vlen,) = struct.unpack_from("<I", blob, pos)
    pos += 4 + ((vlen + 3) // 4) * 4 + 2
    (count,) = struct.unpack_from("<H", blob, pos)
    pos += 2
    out = {}
    for _ in range(count):
        off, size = struct.unpack_from("<II", blob, pos)
        pos += 8
        end = blob.find(b"\x00", pos)
        name = blob[pos:end].decode("ascii", "ignore")
        pos = end + 1
        pos += (4 - (pos - root) % 4) % 4
        out[name] = (root + off, size)
    return out


def user_strings(blob: bytes) -> list[str]:
    if "#US" not in streams(blob):
        return []
    start, size = streams(blob)["#US"]
    pos, end = start, start + size
    strings = []
    while pos < end:
        length, pos = read_compressed(blob, pos)
        if length == 0:
            continue
        chunk = blob[pos : pos + length]
        pos += length
        # останній байт — службовий (ознака наявності не-ASCII)
        strings.append(chunk[:-1].decode("utf-16-le", "replace"))
    return strings


def type_names(blob: bytes) -> list[str]:
    if "#Strings" not in streams(blob):
        return []
    start, size = streams(blob)["#Strings"]
    raw = blob[start : start + size]
    return [s.decode("utf-8", "replace") for s in raw.split(b"\x00") if s]


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    blob = open(sys.argv[1], "rb").read()
    only_types = "--types" in sys.argv
    items = type_names(blob) if only_types else user_strings(blob)
    for s in items:
        print(s)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
