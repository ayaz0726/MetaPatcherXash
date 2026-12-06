# Dual Android APK integration plan

## Current state (2026-12-07)
The repository creates two **prototype launcher shells**, not playable engine builds.
Do not present either APK as a fully integrated Xash3D / CS16Client game.

- FWGS flavor: com.trueng.xashfwgs, APK app-fwgs-debug.apk
- CS16Client flavor: com.trueng.cs16client, APK app-cs16client-debug.apk
- Both currently use the same prototype Activity and are separate installable packages.

## Working cs16metaX installation reference
Reference provided by the user: addons.zip from the working CS16Client setup.
The user reports Metamod-R version 1.3.0.149 and Zombie Plague 4.3 running.

Observed archive layout:
- addons/metamod/dlls/libmetamod_android_arm64.so
- addons/metamod/plugins.ini
- addons/amxmodx/dlls/libmm_amxmodx_arm64.so
- addons/amxmodx/modules/libamxx_*_arm64.so
- addons/yapb/
- addons/ebot/

Metamod plugins.ini uses a linux-prefix loader token and non-arm64 names, so the runtime's architecture-aware library resolver must be verified rather than blindly renaming files.

## Pending native integration (NOT complete)
1. Obtain/verify the correct FWGS launcher and CS16Client Android source versions, build variants separately, and preserve their licenses.
2. Identify exact game DLL / Metamod loader binding (liblist.gam, launcher flags, engine loaders).
3. Verify the reference Metamod Android .so architecture, dependencies and dynamic symbols against each launcher engine and game DLL.
4. Package legally redistributable ARM64 native libraries with a documented asset copy/installation path. Never assume placing assets inside an APK loads the libraries.
5. Test meta version, meta list, amxx version, amxx modules, amxx plugins and any runtime error logs on-device.
6. Test Zombie Plague 4.3 with the identical plugin and config set on both apps; compare diagnostics.
7. Add the actual native source build jobs, ensure the two APK artifacts are runnable, and only then remove 'prototype' naming.

Caution: 12 Metamod entries versus 9 does not prove ReAPI or bot plugins are necessary for standard Zombie Plague.
