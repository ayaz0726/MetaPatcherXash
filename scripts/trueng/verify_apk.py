#!/usr/bin/env python3
"""Verify the combined game, AMXX distribution and Android module exports."""

import argparse
import io
import json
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
MODULES = {"fun", "engine", "fakemeta", "hamsandwich", "cstrike", "csx",
           "nvault", "sockets", "sqlite", "json", "regex", "geoip"}
DEFAULT_PLUGINS = (
    "admin", "admincmd", "adminhelp", "adminslots", "multilingual", "menufront",
    "cmdmenu", "plmenu", "mapsmenu", "pluginmenu", "adminchat", "antiflood",
    "scrollmsg", "imessage", "adminvote", "nextmap", "mapchooser", "timeleft",
    "pausecfg", "statscfg", "statsx",
)
OPTIONAL_PLUGINS = {"admin_sql", "telemenu", "restmenu", "miscstats", "stats_logging",
                    "trueng_native_provider", "trueng_amxx_smoke"}


def elf_exports(data: bytes) -> set[str]:
    """Read defined public symbols from ELF32/ELF64 .dynsym, not text matches."""
    if data[:4] != b"\x7fELF" or data[5] != 1 or data[4] not in (1, 2):
        raise ValueError("Unsupported ELF symbol table")
    is64 = data[4] == 2
    section_offset = struct.unpack_from("<Q" if is64 else "<I", data, 40 if is64 else 32)[0]
    section_size, count = struct.unpack_from("<HH", data, 58 if is64 else 46)
    section_format = "<IIQQQQIIQQ" if is64 else "<IIIIIIIIII"
    if section_size < struct.calcsize(section_format) or section_offset + count * section_size > len(data):
        raise ValueError("Invalid ELF section table")
    sections = [struct.unpack_from(section_format, data, section_offset + i * section_size)
                for i in range(count)]
    result = set()
    for section in sections:
        if section[1] != 11:  # SHT_DYNSYM
            continue
        if section[6] >= len(sections):
            raise ValueError("Invalid ELF string-table link")
        strings = sections[section[6]]
        table = data[strings[4]:strings[4] + strings[5]]
        entry_size = section[9]
        fmt = "<IBBHQQ" if is64 else "<IIIBBH"
        if entry_size < struct.calcsize(fmt) or section[4] + section[5] > len(data):
            raise ValueError("Invalid ELF dynamic symbol table")
        for offset in range(section[4], section[4] + section[5], entry_size):
            symbol = struct.unpack_from(fmt, data, offset)
            name, info, other, defined = (symbol[0], symbol[1], symbol[2], symbol[3]) if is64 else (symbol[0], symbol[3], symbol[4], symbol[5])
            if not defined or info >> 4 not in (1, 2) or other & 3 not in (0, 3):
                continue
            end = table.find(b"\0", name)
            if name >= len(table) or end < 0:
                raise ValueError("Invalid ELF symbol name")
            result.add(table[name:end].decode("ascii"))
    return result


def verify_plugin(data: bytes, path: str) -> None:
    if len(data) < 24 or data[:4] != b"XXMA" or data[6] != 1 or data[7] != 4:
        raise ValueError(f"Bundled plugin must use ordinary 32-bit Pawn cells: {path}")
    disk_size, image_size, memory_size, offset = struct.unpack_from("<IIII", data, 8)
    if offset < 24 or offset + disk_size != len(data) or image_size > 16 * 1024 * 1024:
        raise ValueError(f"Invalid AMXX compressed extent: {path}")
    decoder = zlib.decompressobj()
    payload = decoder.decompress(data[offset:offset + disk_size], image_size + 1)
    if len(payload) != image_size or not decoder.eof or decoder.unused_data or decoder.unconsumed_tail or len(payload) < 56:
        raise ValueError(f"Invalid AMXX bytecode image: {path}")
    image_end = struct.unpack_from("<I", payload, 0)[0]
    code, data_start, heap, stack = struct.unpack_from("<IIII", payload, 12)
    if payload[4:6] != b"\xe0\xf1" or not (56 <= code <= image_end <= len(payload)) or not (code <= data_start <= heap <= stack <= memory_size):
        raise ValueError(f"Invalid AMX runtime layout: {path}")


def verify(apk: Path, abis: list[str]) -> None:
    with zipfile.ZipFile(apk) as archive:
        entries = archive.namelist()
        if len(entries) != len(set(entries)):
            raise ValueError("APK contains duplicate ZIP paths")
        names = set(entries)
        corrupt = archive.testzip()
        if corrupt:
            raise ValueError(f"APK entry failed its CRC check: {corrupt}")

        catalog = json.loads(archive.read("assets/trueng/amxx/distribution.json"))
        if {entry["name"] for entry in catalog["modules"]} != MODULES or len(catalog["modules"]) != len(MODULES):
            raise ValueError("AMXX module catalog does not match the supported distribution")
        bundled = catalog["bundledPlugins"]
        expected_plugins = {name + ".amxx" for name in set(DEFAULT_PLUGINS) | OPTIONAL_PLUGINS}
        if set(bundled) != expected_plugins or len(bundled) != len(expected_plugins):
            raise ValueError("AMXX bundled plugin catalog is incomplete or duplicated")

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
            required += [f"lib{name}_amxx_android_{suffix}.so" for name in sorted(MODULES)]
            exports = {
                "libxash.so": {"Trueng_AMXX_SetCvarHook_v1", "Trueng_AMXX_SetDropHooks_v1", "Trueng_AMXX_SetPrivateFreeHook_v1"},
                f"libcs_android_{suffix}.so": {
                    "Trueng_AMXX_PrepareMenu_v1", "Trueng_AMXX_HamSlot_v1",
                    "Trueng_AMXX_HamEntitySlot_v1", "Trueng_AMXX_EntityLayout_v1",
                    "Trueng_AMXX_GetField_v1", "Trueng_AMXX_ResolveLegacyField_v1",
                },
                f"libamxmodx_android_{suffix}.so": {"Meta_Query", "Meta_Attach", "Meta_Detach", "GiveFnptrsToDll"},
            }
            for module in MODULES:
                exports[f"lib{module}_amxx_android_{suffix}.so"] = {"AMXX_Query", "AMXX_Attach", "AMXX_Detach"}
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
                if library in exports:
                    missing = exports[library] - elf_exports(archive.read(path))
                    if missing:
                        raise ValueError(f"Missing runtime API exports in {path}: {sorted(missing)}")
            print(f"Verified game, Metamod, AMXX, {len(MODULES)} modules and typed bridge exports: {abi}")

        for plugin in bundled:
            path = f"assets/trueng/amxx/plugins/{plugin}"
            if path not in names:
                raise ValueError(f"Missing bundled AMXX plugin: {path}")
            verify_plugin(archive.read(path), path)
        score_path = "assets/trueng/amxx/data/csstats.amxx"
        verify_plugin(archive.read(score_path), score_path)
        for config in ("core.ini", "plugins.ini", "modules.ini", "amxx.cfg"):
            path = f"assets/trueng/amxx/configs/{config}"
            if path not in names or not archive.read(path):
                raise ValueError(f"Missing managed AMXX configuration: {path}")
        plugin_lines = archive.read("assets/trueng/amxx/configs/plugins.ini").decode().splitlines()
        enabled = [line.split(";", 1)[0].strip().split()[0] for line in plugin_lines if line.split(";", 1)[0].strip()]
        if enabled != [name + ".amxx" for name in DEFAULT_PLUGINS] or enabled != catalog["plugins"]:
            raise ValueError(f"Unexpected standard AMXX plugin order: {enabled}")
        module_lines = archive.read("assets/trueng/amxx/configs/modules.ini").decode().splitlines()
        preloaded = [line.split(";", 1)[0].strip() for line in module_lines if line.split(";", 1)[0].strip()]
        expected_preloads = [
            "fun", "engine", "fakemeta", "cstrike", "csx", "nvault",
            "sockets", "regex", "json", "sqlite", "hamsandwich",
        ]
        if preloaded != expected_preloads or not set(preloaded).issubset(MODULES):
            raise ValueError(f"Unexpected Android classic module preload order: {preloaded}")
        # Verify what users actually see under cstrike/addons/amxmodx/scripting.
        # The Android installer copies these assets to the public game directory.
        scripting = "assets/trueng/amxx/scripting/"
        for include in ("amxmodx.inc", "amxmisc.inc", "fakemeta.inc",
                        "hamsandwich.inc", "cstrike.inc", "xs.inc"):
            path = scripting + "include/" + include
            if path not in names or not archive.read(path):
                raise ValueError(f"Missing SMA compiler include: {path}")
        for source in ("admin.sma", "admincmd.sma", "statsx.sma", "csstats.sma"):
            path = scripting + source
            if path not in names or not archive.read(path):
                raise ValueError(f"Missing standard scripting source: {path}")

        for dictionary in ("adminhelp", "multilingual", "common", "languages"):
            path = f"assets/trueng/amxx/data/lang/{dictionary}.txt"
            if path not in names:
                raise ValueError(f"Missing command plugin dictionary: {path}")
            data = archive.read(path)
            if b"[en]" not in data or b"[tr]" not in data:
                raise ValueError(f"Missing English or Turkish dictionary entries: {path}")
        print(f"Verified {len(bundled)} ordinary cell32 plugins, {len(enabled)} defaults, CSX scoring and dictionaries")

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
    except (OSError, ValueError, KeyError, struct.error, zipfile.BadZipFile, zlib.error) as exc:
        print(f"APK validation failed: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
