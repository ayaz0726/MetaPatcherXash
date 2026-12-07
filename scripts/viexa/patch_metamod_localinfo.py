#!/usr/bin/env python3
"""Give Android Metamod-R an explicit, accessible plugins.ini before server startup.

Observed on Redmi Pad 2, screenshot 2026-12-07 18:11:
  meta refresh -> Unable to open .../com.viexa.cs16client.test.../lib/arm64/plugins.ini
  meta list    -> 0 plugins, 0 running
while user's actual cstrike/addons/metamod/plugins.ini DOES exist.

The bundled Metamod-R .so has compiled default "plugins.ini" (not
"addons/metamod/plugins.ini"). Its native .so location is the APK's
read-only lib/arm64 folder; it therefore looks in the wrong place.

Metamod-R supports localinfo mm_pluginsfile <absolute-game-path>.
Xash3D's server passes localinfo via svs.localinfo to engine funcs.
Set it BEFORE SV_LoadProgs() loads Metamod, with a path grounded in
Xash's actual game root. Do not replace any existing user ini.
"""
from pathlib import Path
import sys

root=Path(sys.argv[1]) if len(sys.argv)>1 else Path("native/xash3d")
target=root/"engine/server/sv_init.c"
s=target.read_text(encoding="utf-8")
marker="Viexa: set Metamod-R mm_pluginsfile="
if marker in s:
    raise SystemExit("Metamod-R localinfo fix already applied")
anchor="\tCOM_GetCommonLibraryPath( LIBRARY_SERVER, dllpath, sizeof( dllpath ));\n"
if s.count(anchor)!=1:
    raise SystemExit("Could not locate unique SV_InitGame server-library entry")
patch=r'''
#if XASH_ANDROID
	// Viexa: set Metamod-R mm_pluginsfile=... before its initialization.
	// Android Metamod-R in this build otherwise searches for plugins.ini
	// alongside libmetamod_android_arm64.so inside the read-only APK lib
	// folder, ignoring the user's existing cstrike/addons/metamod/plugins.ini.
	if( !COM_StringEmptyOrNULL( getenv( "XASH3D_AMXX_TRIED" ) ) )
	{
		char viexaRoot[MAX_SYSPATH];
		char viexaPluginIni[MAX_SYSPATH];

		if( g_fsapi.GetRootDirectory &&
			g_fsapi.GetRootDirectory( viexaRoot, sizeof( viexaRoot ) ) )
		{
			Q_snprintf( viexaPluginIni, sizeof( viexaPluginIni ),
				"%s/%s/addons/metamod/plugins.ini", viexaRoot, GI->gamefolder );
			if( access( viexaPluginIni, R_OK ) == 0 )
			{
				Info_SetValueForStarKey( svs.localinfo, "mm_pluginsfile",
					viexaPluginIni, MAX_LOCALINFO_STRING );
				Con_Printf( "Viexa: set Metamod-R mm_pluginsfile=%s\n",
					viexaPluginIni );
			}
			else
			{
				Con_Printf( S_ERROR "Viexa: Metamod-R plugins.ini missing or unreadable at %s\n",
					viexaPluginIni );
			}
		}
		else
		{
			Con_Printf( S_ERROR "Viexa: failed to read Xash game root for Metamod-R plugins.ini\n" );
		}
	}
#endif
'''
# insert only between COM_GetCommonLibraryPath and SV_LoadProgs, no other edits
s=s.replace(anchor,anchor+patch,1)
target.write_text(s,encoding="utf-8")
print("Patched Metamod-R plugins file localinfo in SV_InitGame:",target)
