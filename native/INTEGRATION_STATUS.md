# Native integration status

Status: NOT IMPLEMENTED.

The Java/Kotlin shell cannot make Xash3D load AMXX by itself. This requires native integration in the engine/game loading path and ABI-compatible builds of Metamod, AMXX core, and modules.

## Required proof-of-work milestones

1. Build the upstream Xash3D Android app for `arm64-v8a` without changing its engine behavior.
2. Launch a legally supplied test game directory on a physical Android device.
3. Add a minimal Metamod loader and verify its startup log.
4. Build AMXX core for the same ABI and verify core initialization.
5. Load one minimal Pawn plugin and verify a known log line in-game.
6. Add modules individually (`fakemeta`, `engine`, `fun`, `hamsandwich`, etc.) and test their native dependencies/API compatibility.
7. Only then expose install/repair/backup operations in the patcher UI.

Do not copy desktop `.so`/`.dll` files into Android game directories. Do not overwrite user files without a verified backup and explicit confirmation.
