#!/usr/bin/env python3
"""Витягує .NET-збірки з libassembly-store.so (.NET Android).

Усередині .so лежать XALZ-блобів:
  "XALZ" | uint32 descriptor_index | uint32 uncompressed_length | LZ4-блок

Довжина стисненого блоку не зберігається, тому використовується власний
LZ4-декодер, який повідомляє, скільки байтів спожито (див. tools/lz4block.py).

Ім'я збірки читається з метаданих PE (таблиця Module → потік #Strings).

Використання:
  python3 tools/xalz_extract.py <libassembly-store.so> <каталог-виводу>
"""
import os
import struct
import sys

from lz4block import decompress_block

MAX_ASSEMBLY = 200 * 1024 * 1024


def _streams(blob: bytes):
    root = blob.find(b"BSJB")
    if root < 0:
        return None, {}
    pos = root + 4 + 2 + 2 + 4
    (vlen,) = struct.unpack_from("<I", blob, pos)
    pos += 4 + ((vlen + 3) // 4) * 4 + 2
    (count,) = struct.unpack_from("<H", blob, pos)
    pos += 2
    streams = {}
    for _ in range(count):
        off, size = struct.unpack_from("<II", blob, pos)
        pos += 8
        end = blob.find(b"\x00", pos)
        name = blob[pos:end].decode("ascii", "ignore")
        pos = end + 1
        pos += (4 - (pos - root) % 4) % 4
        streams[name] = (root + off, size)
    return root, streams


def pe_module_name(blob: bytes):
    """Ім'я модуля з таблиці Module метаданих .NET."""
    try:
        _root, streams = _streams(blob)
        if "#~" not in streams or "#Strings" not in streams:
            return None
        q = streams["#~"][0]
        _res, _maj, _min, heap_sizes, _res2 = struct.unpack_from("<IBBBB", blob, q)
        valid, _sorted = struct.unpack_from("<QQ", blob, q + 8)
        if not valid & 1:
            return None
        q += 24
        module_rows = 0
        for table in range(64):
            if valid >> table & 1:
                (rows,) = struct.unpack_from("<I", blob, q)
                q += 4
                if table == 0:
                    module_rows = rows
        if module_rows == 0:
            return None
        if heap_sizes & 1:
            (name_idx,) = struct.unpack_from("<I", blob, q + 2)
        else:
            (name_idx,) = struct.unpack_from("<H", blob, q + 2)
        start = streams["#Strings"][0] + name_idx
        return blob[start : blob.find(b"\x00", start)].decode("utf-8", "ignore") or None
    except (struct.error, KeyError):
        return None


def extract(src: str, outdir: str) -> int:
    os.makedirs(outdir, exist_ok=True)
    data = open(src, "rb").read()
    pos = 0
    ok = skipped = 0
    total = 0
    while True:
        off = data.find(b"XALZ", pos)
        if off < 0:
            break
        if off + 12 > len(data):
            break
        idx, usize = struct.unpack_from("<II", data, off + 4)
        if idx > 10000 or not 0 < usize <= MAX_ASSEMBLY:
            pos = off + 4
            continue
        try:
            raw, used = decompress_block(data[off + 12 :], usize)
        except ValueError:
            pos = off + 4
            skipped += 1
            continue
        name = pe_module_name(raw) or f"unknown_{idx:03d}.bin"
        safe = name.replace("/", "_").replace("\\", "_")
        with open(os.path.join(outdir, f"{idx:03d}_{safe}"), "wb") as fh:
            fh.write(raw)
        ok += 1
        total += len(raw)
        pos = off + 12 + used
    print(f"Розпаковано {ok} збірок ({total / 1048576:.1f} МБ)")
    if skipped:
        print(f"Пропущено хибних сигнатур XALZ: {skipped}")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        raise SystemExit(2)
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    raise SystemExit(extract(sys.argv[1], sys.argv[2]))
