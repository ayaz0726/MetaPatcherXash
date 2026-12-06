# Trueng Xash3D AMXX — Android prototype

This is the first Android Studio application shell for the project. It provides a dark UI, Android Storage Access Framework folder selection, persistent folder permission, and a basic Xash3D directory scan.

**Important: this is NOT yet an AMX Mod X patcher and does NOT contain Xash3D, Metamod, AMXX, Pawn compiler, Half-Life/Counter-Strike game data, or native libraries.** The app deliberately does not copy or overwrite engine files. It must not be described as an installable working AMXX solution until the native runtime integration is implemented and tested on device.

## Build

1. Install Android Studio with Android SDK Platform 35 and JDK 17.
2. Open this directory in Android Studio.
3. Allow Gradle to sync and download the declared Android Gradle Plugin/Kotlin/AndroidX dependencies.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).

Package: `com.trueng.xashamxx`
Minimum Android: 8.0 (API 26)
Target SDK: 35
Initial ABI plan: `arm64-v8a` (native engine integration is not included yet).

## Planned native integration (not implemented)

- Integrate the Android launcher/project from FWGS Xash3D and build the engine from source.
- Build/port a compatible Metamod loader for the exact Xash3D engine ABI.
- Port AMX Mod X core and each required module for Android ARM64; verify pointer-size and ABI assumptions rather than assuming desktop binaries work.
- Integrate Pawn compiler and plugin management after the runtime can load a test plugin.
- Add a test game/mod directory using legally obtained game assets supplied by the user; no proprietary game data is distributed here.

## Upstream references

- Xash3D FWGS engine: https://github.com/FWGS/xash3d-fwgs
- Xash3D Android build instructions: https://github.com/FWGS/xash3d-fwgs#android-windowslinuxmacos
- Xash3D Android project: https://github.com/FWGS/xash3d-android-project
- AMX Mod X source: https://github.com/alliedmodders/amxmodx
- AMX Mod X build notes: https://wiki.alliedmods.net/Building_AMX_Mod_X

Review each upstream project's license and preserve required notices before redistribution. This project is an independent prototype and is not an official FWGS or AlliedModders product.

## Build from a phone with GitHub Actions (no PC required)

This repository includes `.github/workflows/android-apk.yml`.

1. On your phone, sign in to GitHub and create a **new empty repository** (do not add a README, license, or .gitignore there).
2. Upload the contents of this project ZIP to the repository, preserving folders. In particular, `.github/workflows/android-apk.yml` must be present at the repository root. If the GitHub mobile website does not show hidden `.github` folders, use the GitHub app or a mobile browser in desktop mode; alternatively upload the ZIP through a GitHub-supported web upload flow that preserves directories.
3. Commit the uploaded files to the `main` branch.
4. Open the repository's **Actions** tab, select **Build Android APK**, choose **Run workflow**, and start it. A push to `main` also starts a build automatically.
5. Wait for the workflow to finish successfully. Open that workflow run, scroll to **Artifacts**, and download `Trueng-Xash3D-AMXX-debug-apk`.
6. Extract the downloaded artifact ZIP on Android and install `app-debug.apk`. Android may ask you to allow installation from that browser/file manager.

If the build fails, open the failed workflow run and share the error log; do not assume an APK was produced.

### What this APK is (and is not)

This workflow builds the current **Android launcher/prototype shell** only. It does not yet bundle or run Xash3D, Metamod, or AMX Mod X. The native engine and AMXX Android ports are separate engineering tasks and must be integrated and tested before this can be called a functioning AMXX patcher.
