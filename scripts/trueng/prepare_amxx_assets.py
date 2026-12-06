#!/usr/bin/env python3
"""Compile the exact-source 32-bit Pawn probes and stage managed AMXX resources."""
from pathlib import Path
import os
import shutil
import struct
import subprocess
import zlib

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "native/amxmodx"
HOST = Path(os.environ.get("TRUENG_AMXX_HOST_BUILD", ROOT / ".trueng-build/amxx-host"))
OUTPUT = ROOT / "native/xash3d/android/app/src/main/assets/trueng/amxx"


def main():
    for directory in ("configs", "plugins", "data"):
        (OUTPUT / directory).mkdir(parents=True, exist_ok=True)
    for name in ("trueng_native_provider", "trueng_amxx_smoke"):
        target = OUTPUT / "plugins" / (name + ".amxx")
        subprocess.run([
            str(HOST / "amxxpc"),
            str(ROOT / "scripts/trueng/amxx-tests" / (name + ".sma")),
            "-i" + str(SOURCE / "plugins/include"), "-o" + str(target),
        ], cwd=HOST, check=True)
        data = target.read_bytes()
        if len(data) < 24 or data[:4] != b"XXMA" or data[7] != 4:
            raise RuntimeError(f"Expected ordinary 32-bit-cell AMXX plugin: {target}")
        disk_size, image_size, memory_size, offset = struct.unpack_from("<IIII", data, 8)
        image = zlib.decompress(data[offset:offset + disk_size])
        if len(image) != image_size or memory_size < image_size:
            raise RuntimeError(f"Invalid compressed AMXX image: {target}")
    (OUTPUT / "configs/plugins.ini").write_text(
        "; Managed Trueng AMXX 1.10.0.5488 test plugins.\n"
        "trueng_native_provider.amxx\ntrueng_amxx_smoke.amxx\n"
    )
    (OUTPUT / "configs/modules.ini").write_text(
        "; This milestone tests the AMXX core. Native extension modules are not bundled.\n"
    )
    (OUTPUT / "configs/core.ini").write_text("; Paths are supplied by the Trueng launcher.\namxx_logging 1\n")
    (OUTPUT / "configs/amxx.cfg").write_text("// Trueng AMXX 1.10.0.5488 core test configuration.\n")
    (OUTPUT / "configs/cmdaccess.ini").write_text("; Managed command access for the core test.\n")
    gamedata = SOURCE / "gamedata"
    if gamedata.is_dir():
        shutil.copytree(gamedata, OUTPUT / "data/gamedata", dirs_exist_ok=True)
    lang = SOURCE / "plugins/lang"
    if lang.is_dir():
        shutil.copytree(lang, OUTPUT / "data/lang", dirs_exist_ok=True)
    print("Staged AMXX 1.10.0.5488 resources and two standard 32-bit Pawn test plugins.")


if __name__ == "__main__":
    main()
