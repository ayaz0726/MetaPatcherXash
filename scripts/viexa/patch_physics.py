#!/usr/bin/env python3
"""Android Xash3D FWGS / Metamod-R physics interface routing fix.

Grounded in real user crash-20261207-151645.zip on Redmi Pad 2:
- Metamod-R 1.3.0.149 successfully initializes on Android ARM64
- 200+ "No spawn function for" messages on map start
- CHalfLifeMultiplay::ReadMultiplayCvars SIGSEGV (this pointer NULL)
- binary inspection confirms Metamod-R *does export*
  Server_GetPhysicsInterface (so an "only if missing symbol" fix is inadequate).

The YaPB library participating in the user's call stack also exports
Server_GetPhysicsInterface. It supplies SV_CreateEntity by resolving each
classname on the backing ReGameDLL. Prefer the already loaded YaPB interface
to Metamod-R's potentially incorrect Android trampoline. Metamod-R remains the
main game DLL, and ordinary Meta/GameDLL function hooking is untouched.
If YaPB is unavailable, preserve the original Metamod interface.

Does not certify AMXX/ZP compatibility until a device runtime re-test.
"""
from pathlib import Path
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("native/xash3d")
source = root / "engine/server/sv_phys.c"
s = source.read_text(encoding="utf-8")
marker = "Viexa: selected loaded YaPB physics interface"
if marker in s:
    raise SystemExit("Physics fix already applied")

headers = '#include "ref_common.h"\n'
assert s.count(headers) == 1, "Expected sv_phys.c include section changed"
s = s.replace(headers, headers + '''
#if XASH_ANDROID
#include <stdlib.h>
#include <dlfcn.h>
#endif
''', 1)

original = '\tpPhysIface = (PHYSICAPI)COM_GetProcAddress( svgame.hInstance, "Server_GetPhysicsInterface" );\n\tif( pPhysIface )'
assert s.count(original) == 1, "SV_InitPhysicsAPI upstream hook changed"

patched = r'''	pPhysIface = (PHYSICAPI)COM_GetProcAddress( svgame.hInstance, "Server_GetPhysicsInterface" );
#if XASH_ANDROID
	// Viexa: selected loaded YaPB physics interface. Metamod-R (the main
	// game DLL) already exports this symbol, but its Android entity
	// dispatcher can still fail after a map change. The proxy game DLL
	// (YaPB) is known to export SV_CreateEntity and forward the classnames
	// to the real ReGameDLL, preserving the rest of Metamod-R's hooks.
	{
		const char *libDir = getenv( "XASH3D_GAMELIBDIR" );
		const char *realGame = getenv( "MM_GAMEDLL" );
		char yapbPath[MAX_SYSPATH];
		const char *options[2];
		int numOptions = 0;

		if( !COM_StringEmptyOrNULL( libDir ))
		{
			Q_snprintf( yapbPath, sizeof( yapbPath ), "%s/libyapb_android_%s.so",
				libDir, Q_buildarch( ));
			options[numOptions++] = yapbPath;
		}
		if( !COM_StringEmptyOrNULL( realGame ) &&
			(!numOptions || Q_strcmp( options[0], realGame )))
			options[numOptions++] = realGame;

		for( int i = 0; i < numOptions; i++ )
		{
			// Only reuse a library Metamod/YaPB has *already* loaded.
			// Eagerly dlopening a second game library would risk duplicate
			// globals and produce an even harder-to-debug crash.
			void *loaded = dlopen( options[i], RTLD_NOW | RTLD_NOLOAD );
			if( !loaded )
				continue;
			PHYSICAPI fromRealGame =
				(PHYSICAPI)dlsym( loaded, "Server_GetPhysicsInterface" );
			if( fromRealGame )
			{
				static void *heldPhysicsLib = NULL;
				heldPhysicsLib = loaded;
				pPhysIface = fromRealGame;
				Con_Printf( "Viexa: selected loaded YaPB physics interface (%s)\n", options[i] );
				(void)heldPhysicsLib;
				break;
			}
			dlclose( loaded );
		}
		if( !pPhysIface )
			Con_Printf( S_WARN "Viexa: neither Metamod nor YaPB supplied Xash3D physics interface\n" );
	}
#endif
	if( pPhysIface )'''
s = s.replace(original, patched, 1)
source.write_text(s, encoding="utf-8")
print("Patched Xash3D map entity physics routing:", source)
