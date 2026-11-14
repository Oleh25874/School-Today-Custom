#!/usr/bin/env python3
"""Мінімальний декодер бінарного Android XML (AXML).

Покриває те, що потрібно для інвентарю: AndroidManifest.xml і прості res/xml.
Не є повною заміною aapt2/apktool, але коректно читає рядковий пул, простори
імен, елементи та атрибути з типізованими значеннями.

Використання:
  python3 tools/axml.py <файл.xml> [--res-map]
"""
import struct
import sys

RES_STRING_POOL = 0x0001
RES_XML = 0x0003
RES_XML_START_NS = 0x0100
RES_XML_END_NS = 0x0101
RES_XML_START_EL = 0x0102
RES_XML_END_EL = 0x0103
RES_XML_CDATA = 0x0104
RES_XML_RESOURCE_MAP = 0x0180

TYPE_REFERENCE = 0x01
TYPE_STRING = 0x03
TYPE_FLOAT = 0x04
TYPE_DIMENSION = 0x05
TYPE_INT_DEC = 0x10
TYPE_INT_HEX = 0x11
TYPE_INT_BOOLEAN = 0x12
TYPE_FIRST_COLOR = 0x1C

DIMENSION_UNITS = ["px", "dip", "sp", "pt", "in", "mm"]


class StringPool:
    def __init__(self, data: bytes, offset: int) -> None:
        (_t, header_size, _size, count, _styles, flags, strings_start, _ss) = (
            struct.unpack_from("<HHIIIIII", data, offset)
        )
        self.utf8 = bool(flags & 0x100)
        self.strings: list[str] = []
        base = offset + strings_start
        for i in range(count):
            (str_off,) = struct.unpack_from("<I", data, offset + header_size + i * 4)
            self.strings.append(self._read(data, base + str_off))

    def _read(self, data: bytes, pos: int) -> str:
        if self.utf8:
            n = data[pos]
            pos += 1
            if n & 0x80:
                n = ((n & 0x7F) << 8) | data[pos]
                pos += 1
            blen = data[pos]
            pos += 1
            if blen & 0x80:
                blen = ((blen & 0x7F) << 8) | data[pos]
                pos += 1
            return data[pos : pos + blen].decode("utf-8", "replace")
        (n,) = struct.unpack_from("<H", data, pos)
        pos += 2
        if n & 0x8000:
            (n2,) = struct.unpack_from("<H", data, pos)
            n = ((n & 0x7FFF) << 16) | n2
            pos += 2
        return data[pos : pos + n * 2].decode("utf-16-le", "replace")

    def get(self, idx: int) -> str:
        if 0 <= idx < len(self.strings):
            return self.strings[idx]
        return ""


def _format_value(pool: StringPool, data_type: int, value: int, raw: str) -> str:
    if data_type == TYPE_STRING:
        return pool.get(value)
    if data_type == TYPE_INT_BOOLEAN:
        return "true" if value != 0 else "false"
    if data_type == TYPE_REFERENCE:
        return f"@0x{value:08x}"
    if data_type == TYPE_INT_DEC:
        return str(value)
    if data_type == TYPE_INT_HEX:
        return f"0x{value:x}"
    if data_type == TYPE_FLOAT:
        return str(struct.unpack("<f", struct.pack("<I", value))[0])
    if data_type == TYPE_DIMENSION:
        unit = DIMENSION_UNITS[value & 0xF] if (value & 0xF) < len(DIMENSION_UNITS) else "?"
        return f"{value >> 8}{unit}"
    if data_type >= TYPE_FIRST_COLOR:
        return f"#{value:08x}"
    return raw or str(value)


def decode(data: bytes) -> str:
    (ctype, header_size, total) = struct.unpack_from("<HHI", data, 0)
    if ctype != RES_XML:
        raise ValueError(f"не AXML: тип чанка 0x{ctype:04x}")
    pool: StringPool | None = None
    ns_map: dict[str, str] = {}
    out: list[str] = []
    depth = 0
    pos = header_size
    while pos < total and pos + 8 <= len(data):
        ctype, chdr, csize = struct.unpack_from("<HHI", data, pos)
        if csize == 0:
            break
        if ctype == RES_STRING_POOL:
            pool = StringPool(data, pos)
        elif ctype == RES_XML_START_NS:
            prefix, uri = struct.unpack_from("<II", data, pos + 16)
            if pool:
                ns_map[pool.get(uri)] = pool.get(prefix)
        elif ctype == RES_XML_START_EL:
            _line, _comment, el_ns, name = struct.unpack_from("<IIII", data, pos + 8)
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", data, pos + 24)
            attrs = []
            apos = pos + 16 + attr_start
            for _ in range(attr_count):
                ans, aname, araw, _vsize, _r0, atype, adata = struct.unpack_from(
                    "<IIIHBBI", data, apos
                )
                apos += attr_size
                key = pool.get(aname) if pool else "?"
                if ans and pool:
                    prefix = ns_map.get(pool.get(ans), "")
                    if prefix:
                        key = f"{prefix}:{key}"
                value = (
                    pool.get(araw)
                    if araw != 0xFFFFFFFF and pool
                    else _format_value(pool, atype, adata, "")
                )
                attrs.append((key, value))
            indent = "  " * depth
            tag = pool.get(name) if pool else "?"
            if el_ns and pool and ns_map.get(pool.get(el_ns)):
                tag = f"{ns_map[pool.get(el_ns)]}:{tag}"
            line = f"{indent}<{tag}"
            for key, value in attrs:
                line += f'\n{indent}    {key}="{value}"'
            line += ">"
            out.append(line)
            depth += 1
        elif ctype == RES_XML_END_EL:
            depth = max(0, depth - 1)
            _line, _comment, _ns, name = struct.unpack_from("<IIII", data, pos + 8)
            out.append(f'{"  " * depth}</{pool.get(name) if pool else "?"}>')
        elif ctype == RES_XML_CDATA:
            _line, _comment, txt = struct.unpack_from("<III", data, pos + 8)
            out.append("  " * depth + (pool.get(txt) if pool else ""))
        pos += csize
    return "\n".join(out)


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    data = open(sys.argv[1], "rb").read()
    print(decode(data))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
