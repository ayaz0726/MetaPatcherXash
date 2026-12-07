#!/usr/bin/env python3
"""Android Xash3D FWGS / Metamod-R physics-interface compatibility fix.

Crash evidence: crash-20261207-151645.zip, Dec 7 2026:
- Xash3D starts Metamod-R 1.3.0.149 and YaPB 4.8
- hundred(s) "No spawn function for" during map load
- CHalfLifeMultiplay::ReadMultiplayCvars null dereference (+0x54).

Metamod-R is selected as svgame.hInstance, but some Android builds do NOT
export Xash3D's Server_GetPhysicsInterface. The real game DLL loaded behind
Metamod is YaPB, which DOES export that API and forwards entity creation to
ReGameDLL. Resolve the physics interface from that already-loaded real
game library as a fallback, preserving Metamod's ordinary DLL hooks.

This fixes a specific identified missing API chain; not a guarantee that
AMXX or all plugins work on the device.
"""
from pathlib import Path
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("native/xash3d")
source = root / "engine/server/sv_phys.c"
s = source.read_text(encoding="utf-8")
marker = "Viexa: fallback physics API via real game DLL"
if marker in s:
    raise SystemExit("Physics fallback already patched")
headers = '#include "ref_common.h"\n'
if s.count(headers) != 1:
    raise SystemExit("Expected sv_phys.c includes changed")
s = s.replace(headers, headers + '''
#if XASH_ANDROID
#include <stdlib.h>
#include <dlfcn.h>
#endif
''', 1)

old = '\tpPhysIface = (PHYSICAPI)COM_GetProcAddress( svgame.hInstance, "Server_GetPhysicsInterface" );\n\tif( pPhysIface )'
if s.count(old) != 1:
    raise SystemExit("Expected SV_InitPhysicsAPI hook changed")
new = '''\tpPhysIface = (PHYSICAPI)COM_GetProcAddress( svgame.hInstance, "Server_GetPhysicsInterface" );
#if XASH_ANDROID
\t// Viexa: fallback physics API via real game DLL.
\t// On Android Metamod-R may not export this Xash3D-only API even
\t// though its backing game DLL (YaPB) implements it. Without this
\t// export SV_CreateEntity stays NULL, all map entities fail to spawn
\t// and CHalfLifeMultiplay::ServerActivate dereferences NULL.
\tif( !pPhysIface )
\t{
\t\tstatic void *viexaPhysLib = NULL;
\t\tconst char *gameDll = getenv( "MM_GAMEDLL" );
\t\tconst char *libDir = getenv( "XASH3D_GAMELIBDIR" );
\t\tchar yapbPath[MAX_SYSPATH];
\t\tconst char *candidates[2];
\t\tint n = 0;

\t\tif( !COM_StringEmptyOrNULL( gameDll ))
\t\t\tcandidates[n++] = gameDll;
\t\tif( !COM_StringEmptyOrNULL( libDir ))
\t\t{
\t\t\tQ_snprintf( yapbPath, sizeof( yapbPath ), "%s/libyapb_android_%s.so",
\t\t\t\tlibDir, Q_buildarch( ));
\t\t\tif( !n || Q_strcmp( candidates[0], yapbPath ))
\t\t\t\tcandidates[n++] = yapbPath;
\t\t}

\t\tfor( int i = 0; i < n && !pPhysIface; i++ )
\t\t{
\t\t\tvoid *handle = dlopen( candidates[i], RTLD_NOW | RTLD_NOLOAD );
\t\t\tif( !handle )
\t\t\t\tcontinue;  // never eagerly initialize a second game DLL
\t\t\tPHYSICAPI candidate = (PHYSICAPI)dlsym( handle, "Server_GetPhysicsInterface" );
\t\t\tif( candidate )
\t\t\t{
\t\t\t\tviexaPhysLib = handle; // keep the lookup handle alive
\t\t\t\tpPhysIface = candidate;
\t\t\t\tCon_Printf( "Viexa: Xash3D physics API recovered from %s\\\\n", candidates[i] );
\t\t\t}
\t\t\telse
\t\t\t\tdlclose( handle );
\t\t}

\t\tif( !pPhysIface )
\t\t\tCon_Printf( S_WARN "Viexa: Metamod-R did not provide Server_GetPhysicsInterface; missing YaPB fallback\\\\n" );
\t\t(void)viexaPhysLib;
\t}
#endif
\tif( pPhysIface )'''
s = s.replace(old,new,1)
source.write_text(s,encoding="utf-8")
print("Patched Xash3D Physics API fallback:",source)
