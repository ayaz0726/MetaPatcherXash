#!/usr/bin/env python3
"""Check the combined game, Metamod and AMXX libraries in a Trueng test APK."""

import argparse
import io
from pathlib import Path
import struct
import sys
import zipfile
import zlib


ABIS = {
    "armeabi-v7a": ("armv7l", 1, 40),
    "arm64-v8a": ("arm64", 2, 183),
    "x86": ("i386", 1, 3),
}
PLUGINS = ("trueng_native_provider", "trueng_amxx_smoke", "adminhelp", "multilingual")


def verify(apk: Path, abis: list[str]) -> None:
    with zipfile.ZipFile(apk) as archive:
        entries = archive.namelist()
        if len(entries) != len(set(entries)):
            raise ValueError("APK contains duplicate ZIP paths")
        names = set(entries)
        corrupt = archive.testzip()
        if corrupt:
            raise ValueError(f"APK entry failed its CRC check: {corrupt}")

        extras_name = "assets/trueng/cs16-extras.pk3"
        if extras_name not in names:
            raise ValueError("Bundled Counter-Strike extras are missing")
        with zipfile.ZipFile(io.BytesIO(archive.read(extras_name))) as extras:
            resources = extras.namelist()
            if not resources or extras.testzip():
                raise ValueError("Counter-Strike extras are empty or corrupt")
            if any(p.startswith("/") or ".." in p.split("/") for p in resources):
                raise ValueError("Counter-Strike extras contain an invalid archive path")

        for abi in abis:
            suffix, elf_class, machine = ABIS[abi]
            directory = f"lib/{abi}/"
            required = [
                "libxash.so",
                "libSDL2.so",
                "libmenu.so",
                f"libclient_android_{suffix}.so",
                f"libhl_android_{suffix}.so",
                f"libtrueng_csclient_android_{suffix}.so",
                f"libtrueng_csmenu_android_{suffix}.so",
                f"libcs_android_{suffix}.so",
                f"libyapb_android_{suffix}.so",
                f"libmetamod_android_{suffix}.so",
                f"libamxmodx_android_{suffix}.so",
            ]
            for library in required:
                path = directory + library
                if path not in names:
                    raise ValueError(f"Missing required native library: {path}")
                with archive.open(path) as binary:
                    header = binary.read(20)
                if len(header) < 20 or header[:4] != b"\x7fELF":
                    raise ValueError(f"Not an ELF library: {path}")
                if header[4] != elf_class or header[5] != 1:
                    raise ValueError(f"Wrong ELF class or byte order for {path}")
                kind, actual_machine = struct.unpack_from("<HH", header, 16)
                if kind != 3 or actual_machine != machine:
                    raise ValueError(f"Wrong native library type or architecture: {path}")
            print(f"Verified Half-Life, Counter-Strike, Metamod and AMXX libraries: {abi}")

        for plugin in PLUGINS:
            path = f"assets/trueng/amxx/plugins/{plugin}.amxx"
            if path not in names:
                raise ValueError(f"Missing bundled AMXX plugin: {path}")
            data = archive.read(path)
            if len(data) < 24 or data[:4] != b"XXMA" or data[7] != 4:
                raise ValueError(f"AMXX plugin must use ordinary 32-bit Pawn cells: {path}")
            disk_size, image_size, memory_size, offset = struct.unpack_from("<IIII", data, 8)
            payload = zlib.decompress(data[offset:offset + disk_size])
            if len(payload) != image_size or memory_size < image_size:
                raise ValueError(f"Invalid AMXX bytecode image: {path}")
        for config in ("core.ini", "plugins.ini", "modules.ini", "amxx.cfg"):
            path = f"assets/trueng/amxx/configs/{config}"
            if path not in names or not archive.read(path):
                raise ValueError(f"Missing managed AMXX configuration: {path}")
        plugin_lines = archive.read("assets/trueng/amxx/configs/plugins.ini").decode().splitlines()
        enabled = [line.strip() for line in plugin_lines if line.strip() and not line.lstrip().startswith(";")]
        if enabled != [name + ".amxx" for name in PLUGINS]:
            raise ValueError(f"Unexpected managed AMXX plugin order: {enabled}")
        for dictionary in ("adminhelp", "multilingual", "common", "languages"):
            path = f"assets/trueng/amxx/data/lang/{dictionary}.txt"
            if path not in names:
                raise ValueError(f"Missing command plugin dictionary: {path}")
            data = archive.read(path)
            if b"[en]" not in data or b"[tr]" not in data:
                raise ValueError(f"Missing English or Turkish dictionary entries: {path}")
        print("Verified four ordinary 32-bit Pawn plugins, managed configuration and command dictionaries")

        # A normal CS menu under this name could override Half-Life's menu lookup.
        for abi, (suffix, _, _) in ABIS.items():
            conflicting = f"lib/{abi}/libmenu_android_{suffix}.so"
            if conflicting in names:
                raise ValueError(f"Unnamespaced CS menu may replace Half-Life's menu: {conflicting}")

        print(f"Verified bundled Counter-Strike extras: {len(resources)} resources")
        print("APK package contents verified. An on-device launch test is still required.")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--abis", nargs="+", choices=tuple(ABIS), default=list(ABIS))
    args = parser.parse_args()
    try:
        verify(args.apk, args.abis)
    except (OSError, ValueError, zipfile.BadZipFile, zlib.error) as exc:
        print(f"APK validation failed: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
