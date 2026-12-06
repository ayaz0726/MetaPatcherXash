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

## Viexa Metamod-R / AMXX 1.9 Android test build

The native workflow now patches the actual Xash3D FWGS server-library
loader via [`scripts/viexa/patch_engine.py`](scripts/viexa/patch_engine.py)
and the GPL-licensed [`engine_metahook.inc`](scripts/viexa/engine_metahook.inc)
adapted with attribution from
[`amirwolf5122/cs16-amxx-android`](https://github.com/amirwolf5122/cs16-amxx-android).
This is necessary because placing ARM64 libraries in `addons/` does not make
Android load Metamod. The hook copies the server modules to an application-private
directory, passes `MM_GAMEDLL`, `MM_GAMELIBDIR` and `MM_ADDONS_ROOT`,
and tries Metamod before the stock server DLL. A failed Metamod load falls back
to the original server DLL instead of blocking New Game.

The user-provided reference has been inspected locally:
**Metamod-R 1.3.0.149 and AMXX 1.9.0.5303**, including the matching
Android ARM64 loader environment hooks. **Android runtime behavior is not
verified**. A green CI compilation is a source/binary check only.

The APKs now have separate application identities:
`com.viexa.xash3d.test` and `com.viexa.cs16client.test`, and their engine/client
package discovery is updated together. The intent is to avoid overwriting an
existing cs16metaX installation.

## Viexa AMXX 1.9 first-run installer (experimental)

The real **Viexa Xash3D FWGS** APK now injects a Kotlin first-run installer from
[`android/viexa-installer/ViexaAddonsInstaller.kt`](android/viexa-installer/ViexaAddonsInstaller.kt).
A **Viexa: AMXX 1.9 kurulumu** entry also appears in its toolbar.

When `assets/viexa-addons.zip` is embedded in the APK, the installer only
asks for the game root containing `valve/` and `cstrike/`. Otherwise, it
requests the original `addons.zip` from the tested metaX setup first.
It verifies the ZIP against its known SHA-256, extracts to a temporary directory
under `cstrike/`, checks required ARM64 Metamod/AMXX files, then moves it to
`cstrike/addons/` if and only if `addons/` does not already exist. It never
replaces an existing setup or game libraries. The public CI APKs do **not** include the reference binaries; they use assisted
installation. A private, properly signed bundle may embed the user's supplied
ZIP locally without publishing it. Never describe public CI APKs as containing
Metamod-R or AMXX binaries.

**Important:** This feature installs the addon directory only. It does not
configure the engine's game-DLL-to-Metamod handoff, compile Zombie Plague's
missing `.amxx` file or guarantee `meta list`/ZP success. The correct
engine/game DLL loading route and real Android integration testing remain
pending. FWGS owns the shared `xash/cstrike/` game directory; the separate
CS16Client APK is not intended to install addons a second time.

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
