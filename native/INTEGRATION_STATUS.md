# Native integration status

## Current stage: AMXX 1.10.0.5488 help and language menu APK

| Component | Status |
| --- | --- |
| Xash3D / CS16Client baseline | The user confirmed Counter-Strike opening in the combined APK on Redmi Pad 2 / Android 16; Half-Life had also worked |
| Metamod milestone | Bundled loader and private configuration implemented; the user confirmed the Metamod version on the tablet |
| AMXX source | Official **1.10.0.5488**, pinned to `844eebd471635c197f5f4fffb71c2ea0628310fd`, plus the tracked Android port |
| AMXX Android core build | Built and linked for `armeabi-v7a`, `arm64-v8a` and `x86`; ELF, exports, dependencies and ARM64 LOAD alignment checked |
| Standard Pawn bytecode | Ordinary 32-bit cells retained; the exact-source 5488 compiler produces two core probes, Admin Help and Multi-Lingual System |
| Help / language commands | `amx_help`, `amx_searchcmd` and `amx_langmenu` bundled; help reads normal cvars without private hooks |
| CS menu adapter | Android AMXX calls a versioned helper compiled in the actual GameDLL; desktop player offsets are not used for these menu paths |
| Portable interpreter | Actual patched VM exercised on a 64-bit host with standard compiler output, including execution and cleanup checks |
| Core pointer handles | Typed 32-bit IDs, full-width host pointer transport and lifecycle cleanup implemented; focused host sanitizer tests passed |
| Dynamic natives | Style 0 uses the portable dispatch path; style 1 is explicitly unsupported |
| APK CI | Check the matching commit in the [live workflow results](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml); artifact name is `Trueng-Xash3D-AMXX-5488` |
| Android AMXX runtime | The user reports fix1 working; detailed smoke output, new help/menu behavior and restart tests remain to be captured on device |
| User plugin import / external AMXX modules | Separate future work; the current package manages two core probes and two command plugins in private app storage |
| Private HLDS memory detours | Disabled for every Android ABI, including x86; dependent features report that they are unavailable |

See [AMXX_INTEGRATION.md](AMXX_INTEGRATION.md) for the exact build, runtime
contract, supported scope and tests. [CS16_INTEGRATION.md](CS16_INTEGRATION.md)
and [METAMOD_INTEGRATION.md](METAMOD_INTEGRATION.md) describe the earlier layers.

## Remaining milestones

1. Select a successful CI run for the exact test commit and install its APK.
2. Start a local Counter-Strike map and inspect `trueng-amxx.log` in the selected game root.
3. Confirm AMXX 1.10.0.5488 in `amxx version`, AMXX in `meta list`, and all four bundled plugins in `amxx plugins`.
4. After joining, test `amx_help`, `amx_searchcmd lang` and `amx_langmenu`. Obtain `TRUENG_AMXX_SMOKE PASS` from the actual on-device checks; repeat with `trueng_amxx_test`, then across a map restart and an application restart.
5. Recheck YaPB enabled/disabled and Half-Life after adding AMXX.
6. Add a deliberate user plugin import/configuration flow and test additional core-only plugins.
7. Port required native AMXX modules and engine-specific hooks individually, with their own ABI and runtime checks.

A host interpreter or handle test does not run the GoldSrc/Android plugin
lifecycle. A successful core probe establishes the operations it exercises;
it does not establish compatibility for every existing Pawn plugin or module.
