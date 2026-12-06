#!/usr/bin/env python3
"""Execute the actual AMXX VM against pinned 5488 32-bit Pawn output.

Build the pinned compiler with its host portability fixes using
build_amxx_compiler.sh first. This is a standalone interpreter test, not an
emulation of the GoldSrc plugin lifecycle.
"""

import argparse
import os
from pathlib import Path
import struct
import subprocess
import zlib


ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "native/amxmodx"
TESTS = ROOT / "scripts/trueng/amxx-tests/portable-vm"


def run(*args: str, cwd: Path | None = None) -> None:
    subprocess.run(list(args), check=True, cwd=cwd)


def compile_plugin(compiler: Path, build: Path, name: str, debug: int) -> Path:
    plugin = build / f"{name}-d{debug}.amxx"
    run(str(compiler / "amxxpc"), str(TESTS / f"{name}.sma"),
        f"-i{SOURCE / 'plugins/include'}", f"-o{plugin}", f"-d{debug}", cwd=compiler)
    container = plugin.read_bytes()
    magic, version, entries = struct.unpack_from("<IHB", container)
    if (magic, version, entries) != (0x414D5858, 0x0300, 1):
        raise ValueError("Expected AMXX container with one entry")
    cells, disk_size, image_size, memory_size, offset = struct.unpack_from("<BIIII", container, 7)
    if cells != 4 or offset + disk_size != len(container):
        raise ValueError("Expected one ordinary 32-bit Pawn image")
    image = zlib.decompress(container[offset:offset + disk_size])
    if len(image) != image_size or memory_size <= 0:
        raise ValueError("AMXX image metadata does not match decompressed image")
    amx_path = plugin.with_suffix(".amx")
    amx_path.write_bytes(image)
    return amx_path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--compiler-dir", type=Path,
                        default=ROOT / ".trueng-build/amxx-host")
    parser.add_argument("--build-dir", type=Path,
                        default=ROOT / ".trueng-build/amxx-vm-test")
    parser.add_argument("--sanitize", action="store_true",
                        help="also use host AddressSanitizer/UndefinedBehaviorSanitizer")
    args = parser.parse_args()
    build = args.build_dir.resolve()
    build.mkdir(parents=True, exist_ok=True)
    compiler = args.compiler_dir.resolve()
    fixtures = [[compile_plugin(compiler, build, name, debug)
                 for name in ("portable_vm", "dynamic_provider", "dynamic_consumer")]
                for debug in (0, 3)]

    flags = ["-std=c++17", "-g", "-O1", "-fPIE", "-pie", "-fno-strict-aliasing",
             "-DPAWN_CELL_SIZE=32", "-DAMX_PORTABLE_C=1", "-DLINUX",
             "-DAMX_NOPROPLIST", f"-I{TESTS}", f"-I{SOURCE / 'amxmodx'}",
             f"-I{SOURCE / 'public'}", f"-I{SOURCE / 'public/amtl'}",
             "-include", str(TESTS / "native_dependencies.h")]
    if args.sanitize:
        flags += ["-fsanitize=address,undefined", "-fno-omit-frame-pointer"]
    executable = build / "portable-vm-test"
    run(os.environ.get("CXX", "c++"), *flags,
        str(TESTS / "portable_vm_test.cpp"),
        str(TESTS / "native_dependencies.cpp"),
        str(SOURCE / "amxmodx/amx.cpp"),
        str(SOURCE / "amxmodx/amxcore.cpp"),
        str(SOURCE / "amxmodx/float.cpp"),
        str(SOURCE / "amxmodx/optimizer.cpp"),
        str(SOURCE / "amxmodx/natives.cpp"),
        "-ldl", "-lm", "-o", str(executable))
    for debug, paths in zip((0, 3), fixtures):
        print(f"Executing pinned 5488 host compiler -d{debug} fixtures", flush=True)
        run(str(executable), *(str(path) for path in paths))


if __name__ == "__main__":
    main()
