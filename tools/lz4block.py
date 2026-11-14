#!/usr/bin/env python3
"""Чистий Python-декодер LZ4-блоку (без залежностей).

Потрібен для XALZ-блобів .NET Android: `lz4.block.decompress` вимагає точної
довжини входу, а довжина стисненого блоку ніде не зберігається.

Формат блоку LZ4:
  послідовність [token][literal length][literals][offset u16][match length]
"""


def decompress_block(src: bytes, uncompressed_size: int) -> tuple[bytes, int]:
    """Повертає (розпаковані дані, скільки байтів входу спожито)."""
    out = bytearray()
    i = 0
    n = len(src)
    while i < n:
        token = src[i]
        i += 1

        lit_len = token >> 4
        if lit_len == 15:
            while True:
                if i >= n:
                    raise ValueError("обірваний блок: literal length")
                b = src[i]
                i += 1
                lit_len += b
                if b != 255:
                    break
        if i + lit_len > n:
            raise ValueError("обірваний блок: literals")
        out += src[i : i + lit_len]
        i += lit_len
        if len(out) >= uncompressed_size:
            break

        if i + 2 > n:
            raise ValueError("обірваний блок: offset")
        offset = src[i] | (src[i + 1] << 8)
        i += 2
        if offset == 0 or offset > len(out):
            raise ValueError("некоректний offset")

        match_len = token & 0x0F
        if match_len == 15:
            while True:
                if i >= n:
                    raise ValueError("обірваний блок: match length")
                b = src[i]
                i += 1
                match_len += b
                if b != 255:
                    break
        match_len += 4
        start = len(out) - offset
        for k in range(match_len):
            out.append(out[start + k])
        if len(out) > uncompressed_size:
            del out[uncompressed_size:]

    if len(out) != uncompressed_size:
        raise ValueError(f"розмір не збігається: {len(out)} != {uncompressed_size}")
    return bytes(out), i


if __name__ == "__main__":
    import lz4.block

    probe = lz4.block.compress(b"hello world" * 100, store_size=False)
    got, used = decompress_block(probe, len(b"hello world" * 100))
    assert got == b"hello world" * 100, "самоперевірка не пройдена"
    print(f"самоперевірка ok, спожито {used} з {len(probe)} байтів")
