# Viexa Xash3D FWGS + CS16Client (Android)

This repository now has **two distinct build paths**. The native APKs are branded **Viexa Xash3D FWGS** and **Viexa CS16Client**; the Android package IDs are left compatible with upstream until the engine/client discovery code is updated. Do not confuse the UI demo with the native game applications.

## Native game APKs (real engine + game client source)

Run [Build REAL FWGS and CS16Client APKs](.github/workflows/real-game-apks.yml) in GitHub Actions.

- `Viexa-Xash3D-FWGS-APK`: compiles the actual Android Xash3D FWGS source from `native/xash3d`.
- `Viexa-CS16Client-APK`: clones the FWGS CS16Client source with submodules and builds its Android application.
- Both are standalone Android **packages**, but CS16Client is a game client that requires the compatible Xash3D engine and user-supplied Counter-Strike game data.
- The CI jobs check for actual ARM64 engine/game native libraries. Build success does **not** verify in-game behavior.

`Build Xash3D Android Engine` is an additional upstream engine build. Its artifact contains a game engine, not an AMXX installation.

## UI-only prototype APKs

The `app/` project is a 2 MB interface prototype with folder scanning and two product flavors. It **does not** contain the native game engine. Its workflow `UI PROTOTYPES ONLY` is now manual-only so future pushes do not confuse its outputs with real games.

## Metamod / AMXX / Zombie Plague integration

Native sources for the engine and client are **not automatically** a working Metamod/AMXX installation. An external tested addon layout and a compatible engine DLL loading configuration are also required.

User-supplied reference files examined for local private integration:
- `addons/metamod/dlls/libmetamod_android_arm64.so` and `addons/metamod/plugins.ini`
- `addons/amxmodx/dlls/libmm_amxmodx_arm64.so`
- `addons/amxmodx/modules/libamxx_*_arm64.so` and ReAPI, YaPB, eBot
- The reference Metamod is reported as Metamod-R 1.3.0.149.
- The reference AMXX core contains a version string **1.9.0.5303**, while an earlier Trueng 118 MB test APK contains **1.10.0.5488**. These binaries/modules must not be mixed indiscriminately.
- The provided `addons.zip` does **not** contain a compiled `zombie_plague40.amxx`. The user has supplied source `.sma`, but it must be compiled to a matching `.amxx` before the mod can run.

For privacy and redistribution reasons, the user-supplied binary addons archive is **not committed** into this public source repo. Instead the user can install that local archive into an existing, legally supplied `xash/cstrike` game directory and preserve the existing plugins.

Proof-of-work still pending:
1. Confirm Android game DLL loading routes Metamod-R to the correct ARM64 library and then AMXX core.
2. Test `meta version`, `meta list`, `amxx version`, `amxx modules` on a device.
3. Compile the user's ZP 4.3 plugin and test `amxx plugins`. Preserve its `error_*.log` stack trace if it fails.
4. Only then describe the app as a verified Zombie Plague setup.

See [native integration notes](docs/DUAL_APK_NATIVE_INTEGRATION.md).

## Licenses and game assets

Builds are based on the respective open-source projects and must preserve their license notices. This repository does not distribute Counter-Strike or Half-Life game data; obtain and copy the files from games you own.
