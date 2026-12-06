#!/usr/bin/env python3
"""Compile the pinned Pawn plugins and stage managed AMXX resources."""
from pathlib import Path
import json
import os
import shutil
import struct
import subprocess
import zlib

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "native/amxmodx"
HOST = Path(os.environ.get("TRUENG_AMXX_HOST_BUILD", ROOT / ".trueng-build/amxx-host"))
OUTPUT = ROOT / "native/xash3d/android/app/src/main/assets/trueng/amxx"
DIAGNOSTICS = (
    ("trueng_native_provider", ROOT / "scripts/trueng/amxx-tests/trueng_native_provider.sma"),
    ("trueng_amxx_smoke", ROOT / "scripts/trueng/amxx-tests/trueng_amxx_smoke.sma"),
)
STOCK = (
    "admin", "admincmd", "adminhelp", "adminslots", "multilingual",
    "menufront", "cmdmenu", "plmenu", "telemenu", "mapsmenu", "pluginmenu",
    "adminchat", "antiflood", "scrollmsg", "imessage", "adminvote",
    "nextmap", "mapchooser", "timeleft", "pausecfg", "statscfg",
)
CS_STOCK = ("restmenu", "statsx", "miscstats", "stats_logging")
MODULES = (
    ("fun", "Oyuncu ve varlık işlemleri; 1.10.0.5488 Android modülü."),
    ("engine", "Genel GoldSrc motor işlevleri ve olayları."),
    ("fakemeta", "Motor/GameDLL kancaları; ham işaretçiler yerine tür kontrollü tanıtıcılar."),
    ("hamsandwich", "Bu APK'nın GameDLL tür bilgileriyle 118 Counter-Strike Ham kimliği. StartSneaking/StopSneaking GameDLL'de yoktur."),
    ("cstrike", "Bu APK'nın Counter-Strike GameDLL'i için derlenmiş tür bilgileri."),
    ("csx", "Counter-Strike istatistikleri ve sıralama."),
    ("nvault", "Kalıcı anahtar/değer depoları."),
    ("sockets", "TCP/UDP istemci soketleri."),
    ("sqlite", "Yerel SQLite veritabanı; SQLx ve DBI. MySQL sunucusu desteği içermez."),
    ("json", "JSON okuma, düzenleme ve yazma; paketlenmiş parson kaynağı."),
    ("regex", "PCRE 8.45 düzenli ifadeler; UTF/UCP, JIT olmadan."),
    ("geoip", "GeoLite2-City.mmdb veya GeoLite2-Country.mmdb dosyasını data klasörüne eklemek gerekir. Veritabanı dahil değildir."),
)


def compile_plugin(source, target, *extra):
    target.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([
        str(HOST / "amxxpc"), str(source),
        "-i" + str(SOURCE / "plugins/include"), "-o" + str(target), *extra,
    ], cwd=HOST, check=True)
    data = target.read_bytes()
    if len(data) < 24 or data[:4] != b"XXMA" or data[7] != 4:
        raise RuntimeError(f"Expected ordinary 32-bit-cell AMXX plugin: {target}")
    disk_size, image_size, memory_size, offset = struct.unpack_from("<IIII", data, 8)
    image = zlib.decompress(data[offset:offset + disk_size])
    # Debug metadata follows the AMX image and need not fit its runtime
    # heap/stack allocation (for example, the stock admincmd plugin).
    if len(image) != image_size or len(image) < 56:
        raise RuntimeError(f"Invalid compressed AMXX image: {target}")
    amx_size = struct.unpack_from("<i", image, 0)[0]
    stp = struct.unpack_from("<i", image, 24)[0]
    if amx_size < 56 or amx_size > len(image) or stp < amx_size or memory_size < stp:
        raise RuntimeError(f"Invalid compressed AMXX image: {target}")


def main():
    # These are build outputs. The Android repository seeds user storage and
    # preserves user edits; regenerating assets cannot alter on-device files.
    if OUTPUT.exists():
        shutil.rmtree(OUTPUT)
    for directory in ("configs", "plugins", "data"):
        (OUTPUT / directory).mkdir(parents=True, exist_ok=True)
    # Ship exact-version include files for the on-device SMA compiler.
    shutil.copytree(SOURCE / "plugins/include", OUTPUT / "scripting/include", dirs_exist_ok=True)

    for config_dir in (SOURCE / "configs", SOURCE / "configs/cstrike"):
        for config in config_dir.iterdir():
            if config.is_file():
                shutil.copy2(config, OUTPUT / "configs" / config.name)
    for name in STOCK:
        compile_plugin(SOURCE / "plugins" / (name + ".sma"), OUTPUT / "plugins" / (name + ".amxx"))
    for name in CS_STOCK:
        compile_plugin(SOURCE / "plugins/cstrike" / (name + ".sma"), OUTPUT / "plugins" / (name + ".amxx"))
    compile_plugin(SOURCE / "plugins/admin.sma", OUTPUT / "plugins/admin_sql.amxx", "USING_SQL=1")
    compile_plugin(SOURCE / "plugins/cstrike/csstats.sma", OUTPUT / "data/csstats.amxx")
    for name, source in DIAGNOSTICS:
        compile_plugin(source, OUTPUT / "plugins" / (name + ".amxx"))

    plugin_config = (SOURCE / "configs/cstrike/plugins.ini").read_text()
    plugin_config += "\n; Optional diagnostics (enable both in this order).\n"
    plugin_config += "".join(";" + name + ".amxx\n" for name, _ in DIAGNOSTICS)
    (OUTPUT / "configs/plugins.ini").write_text(plugin_config)
    (OUTPUT / "configs/modules.ini").write_text(
        "; Source-built Android modules; other modules load on plugin demand.\n"
        "; Load SQLite first to provide SQLx; no MySQL client is bundled.\n"
        "sqlite\n"
    )
    (OUTPUT / "configs/core.ini").write_text(
        "; Paths are supplied by the Trueng launcher and persist between updates.\n"
        "amxx_logging 1\nmysql_timeout 60\noptimizer 7\ndisableflagman 0\n"
    )
    sql_config = (OUTPUT / "configs/sql.cfg").read_text().replace(
        'amx_sql_type    "mysql"', 'amx_sql_type    "sqlite"')
    (OUTPUT / "configs/sql.cfg").write_text(sql_config)
    (OUTPUT / "configs/cmdaccess.ini").write_text("; Custom command access flags; generated entries are preserved.\n")
    gamedata = SOURCE / "gamedata"
    if gamedata.is_dir():
        shutil.copytree(gamedata, OUTPUT / "data/gamedata", dirs_exist_ok=True)
    lang = SOURCE / "plugins/lang"
    if lang.is_dir():
        shutil.copytree(lang, OUTPUT / "data/lang", dirs_exist_ok=True)
    enabled = [line.split(";", 1)[0].strip().split()[0]
               for line in plugin_config.splitlines()
               if line.split(";", 1)[0].strip()]
    metadata = {
        "version": "1.0-amxx5488",
        "plugins": enabled,
        "bundledPlugins": sorted(path.name for path in (OUTPUT / "plugins").glob("*.amxx")),
        "modules": [{"name": name, "detail": detail} for name, detail in MODULES],
        "limitations": [
            "Pawn bytecode must use ordinary 32-bit cells.",
            "Desktop native modules are not Android libraries.",
            "MySQL client is not bundled; SQLite is provided separately.",
            "GeoIP needs a separately supplied GeoLite2 database.",
            "Game private data and virtual hooks use this APK's typed Counter-Strike bridge.",
            "Style1 dynamic natives support by-value cells; param_convert cross-plugin references are unsupported.",
            "Ham_StartSneaking and Ham_StopSneaking are absent from the bundled GameDLL.",
        ],
    }
    (OUTPUT / "distribution.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n")
    license_dir = OUTPUT / "licenses"
    license_dir.mkdir()
    shutil.copy2(ROOT / "native/pcre1/LICENCE", license_dir / "PCRE-8.45.txt")
    print(f"Staged AMXX 1.10.0.5488: {len(enabled)} default plugins, "
          f"{len(metadata['bundledPlugins'])} installed plugins, CSX score plugin, "
          f"and {len(MODULES)} Android module catalog entries.")


if __name__ == "__main__":
    main()
