# Native integration status

## Current stage: Metamod Android test APK

| Component | Status |
| --- | --- |
| Xash3D Android baseline | Previously built; the user reports Half-Life working on Redmi Pad 2 / Android 16 |
| CS16Client build integration | Client, menu, ReGameDLL, YaPB and separated extras are bundled in the engine APK |
| Same-APK game launch | The user confirmed Counter-Strike working in the previous combined APK on Redmi Pad 2 / Android 16 |
| Metamod Android integration | Implemented against pinned Metamod-FWGS; builds passed for `armeabi-v7a`, `arm64-v8a` and `x86` |
| Native binary and ABI checks | ELF architecture, exports, dependencies and ARM64 LOAD alignment checked; shared structure sizes, alignments and member offsets compared across the engine, Metamod and ReGameDLL for all three ABIs |
| Metamod APK CI | Workflow and package checks updated; inspect the latest commit's Actions run and PR validation record for its result |
| Metamod Android runtime | Pending: real GameDLL load, optional YaPB plugin status and a local New Game/map test on the tablet |
| AMX Mod X 1.10.0.5488 Android port | Not implemented |
| AMXX module and Pawn plugin execution | Not tested; requires the preceding ports |

See [CS16_INTEGRATION.md](CS16_INTEGRATION.md) for the combined build and
[METAMOD_INTEGRATION.md](METAMOD_INTEGRATION.md) for the loader contract,
completed native checks and device test. This milestone does not include AMXX.

## Remaining milestones

1. Complete CI for the Metamod test APK and verify its native library architecture and contents.
2. Install it on the tablet and open Counter-Strike using the existing game data.
3. Create a local New Game session; inspect `trueng-metamod.log` in the selected game root for the Metamod version, real GameDLL and plugin status.
4. Repeat with YaPB enabled and disabled; check actual bot behavior and recheck Half-Life.
5. Port the fixed AMXX **1.10.0.5488** core to the selected Android ABIs and verify initialization.
6. Load a minimal Pawn plugin, verify a known console/log output and check map reload behavior.
7. Port required AMXX modules individually and test their ABI dependencies.

The native checks establish build and binary-layout properties. Android loader,
plugin and game behavior remain device-test results. A successful Metamod test
does not establish AMXX or third-party Pawn plugin compatibility.
