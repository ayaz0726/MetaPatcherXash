#!/usr/bin/env python3
"""Regression compile of a public, pinned Android CS 1.6 Zombie Plague 4.3 source.

MetaX demonstrates the old AMXX container format and classic ZP compatibility.
This test catches failures in Trueng's own AMXX 1.10 compiler/container pipeline.
It does not assert that ZP gameplay is working on Android.
The ZP source is GPLv3-or-later; retain its embedded licensing information.
"""
from pathlib import Path
import hashlib
import os
import struct
import subprocess
import urllib.request
import zlib

ROOT = Path(__file__).resolve().parents[2]
DEST = ROOT / ".trueng-build" / "zp43-probe"
SOURCE = DEST / "zombie_plague40.sma"
OUTPUT = DEST / "zombie_plague40.amxx"
REPORT = DEST / "compiler.log"
PINNED_SOURCE = (
    "https://raw.githubusercontent.com/PowerSiderS/"
    "Termux-Zombie-4.3-CSO-For-CS1.6-Android/"
    "a4c011fafea8e918c93d824d039348c049dcba48/"
    "addons/amxmodx/scripting/zombie_plague40.sma"
)

def check_container(data: bytes) -> dict[str, int]:
    if len(data) < 24:
        raise ValueError("AMXX output truncated")
    magic, version, sections = struct.unpack_from("<IHB", data)
    if (magic, version) != (0x414D5858, 0x300) or sections == 0:
        raise ValueError("AMXX magic or container version mismatch")
    for index in range(sections):
        cell, packed, length, memory, offset = struct.unpack_from(
            "<BIIII", data, 7 + index * 17
        )
        if cell != 4:
            continue
        if (packed <= 0 or length < 56 or length > 16 * 1024 * 1024 or
            memory < 56 or memory > 256 * 1024 * 1024 or
            offset < 7 + sections * 17 or offset > len(data) - packed):
            raise ValueError(
                f"AMXX size metadata invalid: compressed={packed}, "
                f"image={length}, memory={memory}, offset={offset}, "
                f"file={len(data)}"
            )
        image = zlib.decompress(data[offset:offset + packed])
        if len(image) != length:
            raise ValueError(f"AMXX image size mismatch {len(image)} != {length}")
        file_size, hdr_magic, _ = struct.unpack_from("<IHH", image, 0)
        amx_code, amx_data, hea, stp = struct.unpack_from("<IIII", image, 12)
        if hdr_magic != 0xF1E0 or not (
            56 <= amx_code <= file_size <= len(image)
            and amx_code <= amx_data <= hea <= stp <= memory
        ):
            raise ValueError(
                f"Pawn memory boundary mismatch: size={file_size}, "
                f"code={amx_code}, data={amx_data}, heap={hea}, "
                f"stack={stp}, memory={memory}"
            )
        return {"file_bytes": len(data), "packed": packed, "image": length, "memory": memory}
    raise ValueError("No 32-bit Pawn image in AMXX")

def main() -> None:
    DEST.mkdir(parents=True, exist_ok=True)
    with urllib.request.urlopen(PINNED_SOURCE, timeout=45) as response:
        source_bytes = response.read(2 * 1024 * 1024)
    if not b"Zombie Plague" in source_bytes or len(source_bytes) < 100000:
        raise ValueError("Pinned ZP 4.3 source is not the expected source file")
    SOURCE.write_bytes(source_bytes)
    compiler = ROOT / ".trueng-build" / "amxx-host"
    args = [
        str(compiler / "amxxpc"), str(SOURCE),
        "-i" + str(ROOT / "native/amxmodx/plugins/include"),
        "-o" + str(OUTPUT),
    ]
    proc = subprocess.run(args, cwd=compiler, text=True, capture_output=True)
    REPORT.write_text(
        "ZP 4.3 legacy compilation test (not gameplay validation)\n"
        "Source: " + PINNED_SOURCE + "\n"
        "Source SHA256: " + hashlib.sha256(source_bytes).hexdigest() + "\n"
        "Compiler exit code: " + str(proc.returncode) + "\n\n"
        + proc.stdout + "\n" + proc.stderr
    )
    print(REPORT.read_text())
    if proc.returncode != 0 or not OUTPUT.is_file():
        raise SystemExit("Legacy ZP 4.3 compilation failed; read compiler.log")
    metrics = check_container(OUTPUT.read_bytes())
    print("ZP 4.3 compiled to a standard 32-bit AMXX container:", metrics)
    # Match the companion zombie-class plugin and configs to the pinned ZP source.
    # These are probe artifacts, never automatic replacements for user installs.
    base = PINNED_SOURCE.rsplit("/scripting/", 1)[0]
    source_dir = DEST / "include"
    source_dir.mkdir(exist_ok=True)
    samples = {
        "include/zombieplague.inc": (source_dir / "zombieplague.inc"),
        "zp_zclasses40.sma": (DEST / "zp_zclasses40.sma"),
        "../configs/zombieplague.ini": (DEST / "zombieplague.ini"),
        "../configs/zp_zombieclasses.ini": (DEST / "zp_zombieclasses.ini"),
        "../configs/zp_extraitems.ini": (DEST / "zp_extraitems.ini"),
    }
    for relative, destination in samples.items():
        url = (base + "/scripting/" + relative).replace("/scripting/../configs/", "/configs/")
        with urllib.request.urlopen(url, timeout=45) as response:
            content = response.read(2 * 1024 * 1024)
        if not content:
            raise ValueError("Missing pinned Zombie Plague companion: " + relative)
        destination.write_bytes(content)
    classes_output = DEST / "zp_zclasses40.amxx"
    classes_cmd = [
        str(compiler / "amxxpc"), str(DEST / "zp_zclasses40.sma"),
        "-i" + str(ROOT / "native/amxmodx/plugins/include"),
        "-i" + str(source_dir),
        "-o" + str(classes_output),
    ]
    classes_result = subprocess.run(classes_cmd, cwd=compiler, capture_output=True, text=True)
    with REPORT.open("a") as report:
        report.write("\\nZombie classes plugin:\\n" + classes_result.stdout + classes_result.stderr)
    if classes_result.returncode != 0 or not classes_output.is_file():
        raise SystemExit("Zombie classes companion plugin compilation failed; read compiler.log")
    print("ZP 4.3 companion class plugin:", check_container(classes_output.read_bytes()))
    (DEST / "README.txt").write_text(
        "Automatic AMXX 1.10 compiler test with open-source Zombie Plague 4.3.\n"
        "Passing only establishes source compilation and AMXX file integrity.\n"
        "It does not establish correct Android gameplay, native modules, or pdata access.\n"
        "Source: " + PINNED_SOURCE + "\n"
        "ZP source licensing terms are contained in zombie_plague40.sma.\n"
    )

if __name__ == "__main__":
    main()
