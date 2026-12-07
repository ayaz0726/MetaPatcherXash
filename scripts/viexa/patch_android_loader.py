#!/usr/bin/env python3
"""Fix direct absolute dlopen of Viexa private Metamod-R/AMXX libs in FWGS Android.

Why: Android's ANDROID_LoadLibrary(path) deliberately strips to basename and
tries XASH3D_GAMELIBDIR first. It then asks the VFS for the absolute private
path and finally searches LD_LIBRARY_PATH by basename. An external game library
name such as /data/user/0/.../viexa-amxx-staged/addons/metamod/dlls/
libmetamod_android_arm64.so does not reside in any of those locations.
The load fails, Xash3D SV_InitGame silently falls back to YaPB standalone:
exactly what "meta version" reported on device.

Only permit direct loading for the validated engine-private tree set by Java
ViexaLaunchGateway, not arbitrary external paths. Always log dlerror().
"""
import sys
from pathlib import Path
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path('native/xash3d')
path=root/'engine/platform/android/lib_android.c'
s=path.read_text(encoding='utf-8')
needle='''void *ANDROID_LoadLibrary( const char *path )
{
\tconst char *name = COM_FileWithoutPath( path );

\tCon_Reportf( "%s: loading \\"%s\\" (name: \\"%s\\")\\n", __func__, path, name );
'''
if s.count(needle)!=1:
    raise SystemExit('Expected ANDROID_LoadLibrary opening not found')
code=r'''void *ANDROID_LoadLibrary( const char *path )
{
	const char *name = COM_FileWithoutPath( path );

	Con_Reportf( "%s: loading \"%s\" (name: \"%s\")\n", __func__, path, name );

	// Viexa AMXX Android runtime fix.
	// Android's normal loader searches gamelibdir, then VFS and then
	// basename. An absolute library in a private staged directory is
	// none of those! This caused automatic fallback to YaPB standalone.
	// The explicit path is allowed ONLY below the trusted app-private
	// staging root supplied by ViexaLaunchGateway on the same process.
	const char *viexaRoot = getenv( "XASH3D_AMXX_LIBDIR" );
	if( path && path[0] == '/' && !COM_StringEmptyOrNULL( viexaRoot ))
	{
		const size_t rootLen = Q_strlen( viexaRoot );
		if( rootLen && !Q_strncmp( path, viexaRoot, rootLen ) &&
			path[rootLen] == '/' )
		{
			Con_Printf( "Viexa: direct private AMXX dlopen: %s\n", path );
			void *handle = dlopen( path, RTLD_NOW );
			if( handle )
			{
				Con_Printf( "Viexa: private Metamod-R/AMXX library loaded\n" );
				return handle;
			}

			const char *reason = dlerror();
			Con_Printf( S_ERROR "Viexa: private AMXX library load FAILED: %s: %s\n",
				path, reason ? reason : "unknown dlopen error" );
			COM_PushLibraryError( reason ? reason : "Viexa private library dlopen failed" );
			// Do NOT load another library of same name as a fallback!
			return NULL;
		}
	}
'''
s=s.replace(needle,code,1)
path.write_text(s,encoding='utf-8')
print("Patched exact engine-private Metamod-R/AMXX dlopen:",path)
