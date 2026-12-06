# Native integration status

## Current distribution: AMXX 5488 with user plugin management

| Component | Implementation / evidence |
| --- | --- |
| Previous device baseline | The user confirmed CS 1.6, Metamod, AMXX, help and language commands on Redmi Pad 2 / Android 16 in commands1 |
| AMXX source | Official **1.10.0.5488**, commit `844eebd471635c197f5f4fffb71c2ea0628310fd`, with tracked Android patches |
| Pawn execution | Standard cell32 bytecode on all ABIs; portable C interpreter, full-width host native bindings |
| Default plugins | 21 standard CS plugins enabled; 28 plugin files installed; diagnostics disabled by default |
| Native modules | fun, engine, fakemeta, hamsandwich, cstrike, csx, nvault, sockets, sqlite, json, regex, geoip |
| GameDLL layout | Versioned helpers compiled into actual ReGameDLL; typed fields, vtable slots and entity-class validation |
| Cvar lifecycle | Source-level engine callbacks for AMXX bounds, bindings and change forwards |
| Disconnect lifecycle | Actual engine edicts for client_disconnected/client_remove |
| Borrowed private data | Handles invalidated after all GameDLL/Metamod cleanup callbacks and before storage is freed |
| Plugin management | Android file picker; .amxx/ZIP preview, install, enable/disable, removal, config editor and ZIP export |
| Persistence | Shipped-file hashes, preservation of edits, staged installs, rollback journal and recovery |
| Runtime reporting | Actual plugin status/error snapshots, explicitly shown as the last observed game state |
| APK validation | ABI, module entry points, bridge exports, cell32 payloads, defaults and dictionaries |

The authoritative build record is the workflow for the exact commit:
[Build Xash3D Android Engine](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml).
The artifact name remains `Trueng-Xash3D-AMXX-5488`. Source changes alone do not establish that a workflow has finished or that a new APK has run on the tablet.

## Compatibility boundaries

- MySQL, ReAPI, Orpheu and arbitrary desktop native modules are not bundled.
- GeoIP needs a separately supplied GeoLite2 City/Country database.
- Game-private fields and virtual functions must exist in the bundled CS GameDLL; unknown mappings fail explicitly.
- Ham supports 118 pinned stock CS virtual IDs. StartSneaking and StopSneaking are absent in this REGAMEDLL_API build; other games’ Ham IDs are not CS features.
- Style 1 scalar/float dynamic native calls use the portable dispatcher. Cross-plugin reference conversion through param_convert is unavailable; such handlers need style 0 parameter APIs.
- The installer accepts compiled .amxx files; it does not compile .sma on the tablet or install desktop binaries.

## Validation layers

Host gates exercise the actual patched Pawn interpreter, real handle registry, compiler-generated Ham trampolines and Java installer. Focused module checks exercise their storage, serialization, SQL and networking through a minimal core boundary. Android builds and APK validation separately establish the three ABI outputs and exported runtime APIs.

On-device gameplay, a third-party plugin’s own assumptions, and interactions between arbitrary plugins remain runtime matters. Use `amxx plugins`, `amxx modules`, the AMXX screen’s last-game status and the log to identify missing libraries or unsupported APIs.

See [AMXX_INTEGRATION.md](AMXX_INTEGRATION.md) for implementation details and the [README](../README.md) for installation.
