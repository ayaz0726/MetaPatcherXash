/*
 * AMXX Android game-server loader (Metamod game DLL interception).
 * Adapted from amirwolf5122/cs16-amxx-android,
 * xash3d-fwgs-master/engine/common/lib_common.c (GPL-3.0-or-later).
 * See https://github.com/amirwolf5122/cs16-amxx-android
 *
 * This is SOURCE, not a claim of runtime-tested compatibility with
 * user-provided Metamod-R / AMXX 1.9. No binary assets are shipped here.
 */
#if XASH_ANDROID
/*
=============================================================================

        AMX MOD X SUPPORT (Android)

        If addons/metamod/dlls/libmetamod_android_<arch>.so exists in the game
        directory, the engine automatically loads Metamod as the server library.
        Metamod then loads AMX Mod X and the original server library chain.

        Modern Android forbids dlopen() from shared (sdcard) storage, so every
        addon library is first copied into the application private directory,
        then loaded from there. The private layout mirrors addons/:

          <privdir>/addons/metamod/dlls/*.so
          <privdir>/addons/amxmodx/dlls/*.so
          <privdir>/addons/amxmodx/modules/*.so

        Path configuration is passed to Metamod and AMX Mod X via environment:

          MM_GAMEDLL      - absolute path of the library the engine would load
                            normally (e.g. YaPB proxy or the real game server lib)
          MM_GAMELIBDIR   - directory with AMX Mod X module libraries
          MM_ADDONS_ROOT  - private copy of addons/, used by metamod plugin loader

=============================================================================
*/
static void COM_AMXX_MkDirP( char *path )
{
        char *p;

        for( p = path + 1; *p; p++ )
        {
                if( *p == '/' )
                {
                        *p = 0;
                        mkdir( path, 0755 );
                        *p = '/';
                }
        }
        mkdir( path, 0755 );
}

static qboolean COM_AMXX_CopyFile( const char *src, const char *dst )
{
        FILE *out;
        file_t *in;
        char buf[16384];
        fs_offset_t len;

        // read through the engine filesystem so relative search paths
        // (gamedir on sdcard, rodir, etc) resolve correctly
        in = g_fsapi.Open( src, "rb", false );

        if( !in )
                return false;

        out = fopen( dst, "wb" );

        if( !out )
        {
                g_fsapi.Close( in );
                return false;
        }

        while(( len = g_fsapi.Read( in, buf, sizeof( buf ))) > 0 )
        {
                if( fwrite( buf, 1, len, out ) != ( size_t )len )
                {
                        g_fsapi.Close( in );
                        fclose( out );
                        return false;
                }
        }

        g_fsapi.Close( in );
        fclose( out );

        // dlopen requires the executable bit
        chmod( dst, 0755 );

        return true;
}

static qboolean COM_AMXX_CopyTree( const char *privroot )
{
        static const char *subdirs[] =
        {
                "metamod/dlls",
                "amxmodx/dlls",
                "amxmodx/modules",
                // E-Bot and YaPB are Metamod plugins: Android cannot dlopen
                // their .so files directly from external cstrike/addons.
                "ebot/dlls",
                "ebot/lib",
                "yapb/lib",
        };
        int i;

        for( i = 0; i < ( int )sizeof( subdirs ) / sizeof( subdirs[0] ); i++ )
        {
                char pattern[MAX_SYSPATH];
                search_t *search;

                Q_snprintf( pattern, sizeof( pattern ), "addons/%s/*.so", subdirs[i] );

                search = g_fsapi.Search( pattern, false, false );

                if( !search )
                        continue;

                for( int j = 0; j < search->numfilenames; j++ )
                {
                        char src[MAX_SYSPATH];
                        char dst[MAX_SYSPATH];
                        char dstdir[MAX_SYSPATH];
                        char name[MAX_SYSPATH];
                        const char *base = COM_FileWithoutPath( search->filenames[j] );
                        int rename_abi = !Q_strncmp( subdirs[i], "amxmodx", 7 );
                        int matched = 0, other_abi = 0;

                        if( !g_fsapi.GetFullDiskPath( src, sizeof( src ), search->filenames[j], false ))
                                continue;

                        Q_strncpy( name, base, sizeof( name ));

                        // ABI selection: amxmodx module files may carry an
                        // architecture suffix. Copy the one matching this
                        // build under the neutral name, skip foreign arches.
                        if( rename_abi )
                        {
                                const char *ba = Q_buildarch();
                                const char *suffixes[2];
                                int nsuffix = 0;

                                if( !Q_strcmp( ba, "arm64" ))
                                {
                                        // the suffix INCLUDES the .so extension for
                                        // matching, but only the architecture part is
                                        // stripped below: metamod plugins.ini and the
                                        // amxmodx module loader expect lib*_*.so names
                                        suffixes[nsuffix++] = "_arm64.so";
                                        // skip other architectures entirely
                                        if( Q_strstr( name, "_armv7" ) || Q_strstr( name, "_x86.so" ) || Q_strstr( name, "_amd64.so" ))
                                                other_abi = 1;
                                }
                                else
                                {
                                        suffixes[nsuffix++] = "_armv7a.so";
                                        suffixes[nsuffix++] = "_armv7l.so";
                                        if( Q_strstr( name, "_arm64" ) || Q_strstr( name, "_x86.so" ) || Q_strstr( name, "_amd64.so" ))
                                                other_abi = 1;
                                }

                                if( other_abi )
                                        continue;

                                for( int k = 0; k < nsuffix && !matched; k++ )
                                {
                                        size_t slen = Q_strlen( suffixes[k] );
                                        size_t nlen = Q_strlen( name );

                                        if( nlen > slen && !Q_strcmp( name + nlen - slen, suffixes[k] ))
                                        {
                                                // cut the architecture suffix, then
                                                // re-append ".so": metamod plugins.ini
                                                // and the amxmodx module loader expect
                                                // lib*_*.so names
                                                name[nlen - slen] = '\0';
                                                Q_strncat( name, ".so", sizeof( name ));
                                                matched = 1;
                                        }
                                }

                        }
                        else if(( Q_strstr( name, "_armv7" ) && !Q_strcmp( Q_buildarch(), "arm64" )) ||
                                ( Q_strstr( name, "_arm64" ) && Q_strcmp( Q_buildarch(), "arm64" )))
                        {
                                // skip foreign-architecture metamod copies
                                continue;
                        }

                        Q_snprintf( dst, sizeof( dst ), "%s/addons/%s/%s", privroot, subdirs[i], name );

                        // Trusted ARM64 libraries are pre-staged from the engine APK.
                        // Never overwrite them with a stale cstrike/addons file.
                        if( access( dst, R_OK ) == 0 )
                        {
                                Con_Reportf( "%s: using pre-staged Android library %s\n",
                                        __func__, dst );
                                continue;
                        }

                        // No pre-staged library: recover from game directory.
                        remove( dst );

                        Q_snprintf( dstdir, sizeof( dstdir ), "%s/addons/%s", privroot, subdirs[i] );
                        COM_AMXX_MkDirP( dstdir );

                        if( !COM_AMXX_CopyFile( src, dst ))
                                Con_Printf( S_WARN "%s: failed to copy %s -> %s\n", __func__, src, dst );
                        else
                                Con_Reportf( "%s: copied %s -> %s\n", __func__, src, dst );
                }

                Mem_Free( search );
        }

        return true;
}

static qboolean COM_AMXX_Setup( char *out, size_t size, const char *realdll )
{
        static qboolean prepared = false;
        static qboolean ready = false;
        static char privroot[MAX_SYSPATH];

        const char *rodir = getenv( "XASH3D_RODIR" );
        const char *amxxdir = getenv( "XASH3D_AMXX_LIBDIR" );
        const char *archnames[] = { Q_buildarch(), "arm64", "armv7a", "armv7l", "armv7hf" };
        char testpath[MAX_SYSPATH];
        int i;

        /* v7: per-game toggle from the launcher -- when the user disables
         * AMX Mod X for this game, load the original server library directly.
         * v8.1: use the OrNULL variant -- getenv returns NULL when the var is
         * unset (e.g. cs16client (amxx) launches the engine without extras),
         * and plain COM_StringEmpty dereferences it -> SIGSEGV at 0x0. */
        if( !COM_StringEmptyOrNULL( getenv( "XASH3D_DISABLE_AMXX" )))
        {
                Con_Reportf( "%s: disabled by XASH3D_DISABLE_AMXX, loading %s directly\n", __func__, realdll ? realdll : "<null>" );
                return false;
        }

        if( !prepared )
        {
                prepared = true;

                if( !COM_StringEmptyOrNULL( amxxdir ))
                {
                        Q_strncpy( privroot, amxxdir, sizeof( privroot ));
                        ready = COM_AMXX_CopyTree( privroot );
                }
                else if( !COM_StringEmptyOrNULL( rodir ))
                {
                        // rodir is <files>/gamelibs, use the parent (application private files dir)
                        Q_strncpy( privroot, rodir, sizeof( privroot ));
                        {
                                char *p = Q_strrchr( privroot, '/' );
                                if( p ) *p = 0;
                        }
                        Q_strncat( privroot, "/amxx", sizeof( privroot ));
                        ready = COM_AMXX_CopyTree( privroot );
                }
        }

        if( !ready )
        {
                // no private dir available, try to load metamod directly from the game dir
                // (works only on devices without sdcard dlopen restrictions)
                const char *arch = Q_buildarch();

                Q_snprintf( testpath, sizeof( testpath ), "addons/metamod/dlls/libmetamod_android_%s.so", arch );

                if( g_fsapi.FileExists( testpath, false ))
                {
                        g_fsapi.GetFullDiskPath( out, size, testpath, false );

                        // mark the amxx chain as active so SV_InitGame can
                        // fall back to the original gamedll if this load fails
                        setenv( "XASH3D_AMXX_TRIED", "1", 1 );

                        return true;
                }

                return false;
        }

        // pick the metamod library that matches this build
        for( i = 0; i < ( int )sizeof( archnames ) / sizeof( archnames[0] ); i++ )
        {
                if( COM_StringEmpty( archnames[i] ))
                        continue;

                Q_snprintf( testpath, sizeof( testpath ), "%s/addons/metamod/dlls/libmetamod_android_%s.so", privroot, archnames[i] );

                if( access( testpath, R_OK ) == 0 )
                {
                        char gamelib[MAX_SYSPATH];
                        const char *gamelibdir = getenv( "XASH3D_GAMELIBDIR" );
                        qboolean gamedll_set = false;

                        // pass the original server library to metamod
                        // never hand metamod itself over as the gamedll --
                        // gameinfo.txt entries left by the old manual install
                        // instructions could point realdll back at metamod,
                        // which makes metamod chain into itself and recurse
                        // until the stack overflows
                        if( !COM_StringEmptyOrNULL( realdll ) && !Q_stristr( realdll, "metamod" ))
                        {
                                if( !COM_StringEmptyOrNULL( gamelibdir ))
                                {
                                        Q_snprintf( gamelib, sizeof( gamelib ), "%s/%s", gamelibdir, COM_FileWithoutPath( realdll ));

                                        if( access( gamelib, R_OK ) == 0 )
                                        {
                                                setenv( "MM_GAMEDLL", gamelib, 1 );
                                                gamedll_set = true;
                                        }
                                }

                                if( !gamedll_set && g_fsapi.GetFullDiskPath( gamelib, sizeof( gamelib ), realdll, false ))
                                {
                                        setenv( "MM_GAMEDLL", gamelib, 1 );
                                        gamedll_set = true;
                                }
                        }

                        setenv( "MM_GAMELIBDIR", va( "%s/addons/amxmodx/modules", privroot ), 1 );
                        // MM_ADDONS_ROOT must be the private root itself:
                        // metamod's dlopen/stat fallbacks splice the
                        // "/addons/..." tail of the ini pathname onto it,
                        // so appending "/addons" here produced
                        // .../addons/addons/... and the fallback never hit
                        setenv( "MM_ADDONS_ROOT", privroot, 1 );

                        // mark the amxx chain as active so SV_InitGame can
                        // fall back to the original gamedll if this load fails
                        setenv( "XASH3D_AMXX_TRIED", "1", 1 );

                        Con_Reportf( "%s: AMX Mod X support enabled, metamod at %s, gamedll %s\n",
                                __func__, testpath, gamedll_set ? gamelib : "<autodetect>" );

                        Q_strncpy( out, testpath, size );
                        return true;
                }
        }

        return false;
}


#endif /* XASH_ANDROID */
