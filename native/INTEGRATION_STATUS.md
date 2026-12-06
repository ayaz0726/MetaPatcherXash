# Native integration status

## Current stage: bundled Counter-Strike

| Component | Status |
| --- | --- |
| Xash3D Android baseline | Previously built; the user reports Half-Life working on Redmi Pad 2 / Android 16 |
| CS16Client build integration | Implemented in this branch: client, menu, ReGameDLL, YaPB and separated extras |
| Same-APK game launch | Implemented for `cstrike`; APK build and on-device testing are separate validation gates |
| Metamod Android port | Not implemented |
| AMX Mod X 1.10.0.5488 Android port | Not implemented |
| AMXX module and Pawn plugin execution | Not tested; requires the preceding ports |

See [CS16_INTEGRATION.md](CS16_INTEGRATION.md) for the build pipeline and device test.

## Remaining milestones

1. Build the combined APK and verify its native library architecture and contents.
2. Launch Counter-Strike with the user's existing game data on the tablet.
3. Create a local New Game session with and without YaPB; recheck Half-Life.
4. Port and load a Metamod implementation compatible with the engine/game ABI.
5. Build AMXX 1.10.0.5488 core for the selected Android ABIs and verify its initialization.
6. Load a minimal Pawn plugin and verify a known console/log output.
7. Port required modules individually and test their ABI dependencies.

A successful APK build is not evidence that the AMXX port exists or works.
