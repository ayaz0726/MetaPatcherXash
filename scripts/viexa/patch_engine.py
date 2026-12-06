#!/usr/bin/env python3
"""Patch only the live Xash3D engine server-library resolution, not a UI stub.

Source of the Android loader: scripts/viexa/engine_metahook.inc (GPL).
Intended for ARM64 Metamod-R + AMXX 1.9 from the user's working metaX reference.
"""
from pathlib import Path
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("native/xash3d")
src = root / "engine/common/lib_common.c"
fragment = Path(__file__).with_name("engine_metahook.inc").read_text(encoding="utf-8")
code = src.read_text(encoding="utf-8")

if "COM_AMXX_Setup(" in code:
    raise SystemExit("Viexa AMXX loader already applied, refusing double patch.")

includes = '#include <ctype.h>'
extra = '#include <ctype.h>\n#include <stdlib.h>\n#include <unistd.h>\n#include <sys/stat.h>'
assert code.count(includes) == 1, "Expected Xash3D include section changed"
code = code.replace(includes, extra, 1)

anchor = "void COM_GetCommonLibraryPath( ECommonLibraryType eLibType, char *out, size_t size )"
assert code.count(anchor) == 1, "Expected engine hook point changed"
code = code.replace(anchor, fragment + "\n" + anchor, 1)

old = "else COM_GenerateServerLibraryPath( NULL, out, size );\n\t\tbreak;"
assert code.count(old) == 1, "Server DLL resolution changed upstream"
replacement = (
    "else COM_GenerateServerLibraryPath( NULL, out, size );\n"
    "#if XASH_ANDROID\n"
    "\t\t// Metamod-R/AMXX chain: prefer the staged private Android library.\n"
    "\t\t// If no addons are present, the real server library stays active.\n"
    "\t\t{\n"
    "\t\t\tchar viexaMetamod[MAX_SYSPATH];\n"
    "\t\t\tif( COM_AMXX_Setup( viexaMetamod, sizeof( viexaMetamod ), out ))\n"
    "\t\t\t\tQ_strncpy( out, viexaMetamod, size );\n"
    "\t\t}\n"
    "#endif\n"
    "\t\tbreak;"
)
code = code.replace(old, replacement, 1)
assert code.count("COM_AMXX_Setup(") >= 2
src.write_text(code, encoding="utf-8")
print("Patched Xash3D engine AMXX server-library hook:", src)

# Preserve the game if the Metamod/AMXX plugin chain fails to load. This
# fallback comes from the same GPL Android port as engine_metahook.inc.
server_path = root / "engine/server/sv_init.c"
server = server_path.read_text(encoding="utf-8")
old = (
    "\tif( !SV_LoadProgs( dllpath ))\n"
    "\t{\n"
    "\t\tif( !silent )\n"
    "\t\t\tSys_Warn( \"can't initialize %s: %s\\n\", dllpath, COM_GetLibraryError( ));\n"
    "\t\telse\n"
    "\t\t\tCon_Printf( S_ERROR \"can't initialize %s: %s\\n\", dllpath, COM_GetLibraryError( ));\n"
    "\t\treturn false; // failed to loading server.dll\n"
    "\t}\n"
    "\n"
    "\t// client frames will be allocated in SV_ClientConnect\n"
    "\treturn true;\n"
)
assert server.count(old) == 1, "SV_InitGame source changed upstream."
replacement = (
    "\tif( SV_LoadProgs( dllpath ))\n"
    "\t\treturn true;\n"
    "\n"
    "#if XASH_ANDROID\n"
    "\t// Metamod-R failed. Revert to the original server library.\n"
    "\tconst char *tried = getenv( \"XASH3D_AMXX_TRIED\" );\n"
    "\tif( tried && tried[0] != '\\0' )\n"
    "\t{\n"
    "\t\tstring fallback;\n"
    "\t\tsetenv( \"XASH3D_DISABLE_AMXX\", \"1\", 1 );\n"
    "\t\tCOM_GetCommonLibraryPath( LIBRARY_SERVER, fallback, sizeof( fallback ));\n"
    "\t\tCon_Printf( S_WARN \"Viexa: Metamod-R failed (%s), fallback server %s\\n\",\n"
    "\t\t\tCOM_GetLibraryError(), fallback );\n"
    "\t\tif( SV_LoadProgs( fallback ))\n"
    "\t\t\treturn true;\n"
    "\t}\n"
    "#endif\n"
    "\tif( !silent )\n"
    "\t\tSys_Warn( \"can't initialize %s: %s\\n\", dllpath, COM_GetLibraryError( ));\n"
    "\telse\n"
    "\t\tCon_Printf( S_ERROR \"can't initialize %s: %s\\n\", dllpath, COM_GetLibraryError( ));\n"
    "\treturn false;\n"
)
server_path.write_text(server.replace(old, replacement, 1), encoding="utf-8")
print("Patched Xash3D engine Metamod-R failure fallback:", server_path)
