#!/usr/bin/env python3
"""Verify the stock AMXX 1.8.2 compiler emitted a real cell32 plugin.

This is only a host compiler compatibility probe. It does not claim that the
original 1.8.2 Metamod core can load on Android or that the APK uses 1.8.2.
"""
import struct
import sys
from pathlib import Path
import zlib

path = Path(sys.argv[1])
data = path.read_bytes()
if len(data) < 24:
    raise SystemExit("1.8.2 compiler emitted a truncated plugin")
magic, version, count = struct.unpack_from("<IHB", data)
if magic != 0x414D5858 or not 1 <= count <= 8:
    raise SystemExit("1.8.2 compiler did not emit a valid AMXX header")
image = None
for index in range(count):
    cells, compressed, size, memory, offset = struct.unpack_from("<BIIII", data, 7 + index * 17)
    if cells != 4:
        continue
    if not 0 < compressed <= len(data) - offset or size < 56 or memory < 56:
        raise SystemExit("Invalid AMXX size metadata")
    image = zlib.decompress(data[offset:offset + compressed])
    if len(image) != size:
        raise SystemExit("Incorrect AMXX decompressed image size")
    break
if image is None:
    raise SystemExit("No Pawn cell32 image in AMXX container")
print(f"AMXX 1.8.2 host compiler OK: {path.name}, {len(data)} bytes, "
      f"container version {version}, uncompressed image {len(image)} bytes.")
print("NOTE: Android ARM64 native core compatibility is NOT tested.")
