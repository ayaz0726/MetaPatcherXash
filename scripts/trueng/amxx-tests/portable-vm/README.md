# Portable 32-bit Pawn VM check

This test builds and executes the actual patched AMXX 1.10.0.5488 interpreter,
core natives, float natives, optimizer, and `natives.cpp` from the pinned source
checkout. It does not use the old 1.8.3 VM or a 64-bit Pawn format.

Run after `scripts/trueng/build_amxx_compiler.sh` and after the AMXX source patch
has been applied:

```sh
python3 scripts/trueng/verify_amxx_vm.py --sanitize
```

The pinned 5488 compiler with host portability fixes produces the fixtures
twice: with `-d0` and with `-d3`. Its legacy C source is built as GNU C11, and
the predefined 32-bit cell limits use `INT32_MAX`/`INT32_MIN` on LP64 hosts.
The runner validates the AMXX container's four-byte cell entry and decompresses
the ordinary compiler image. A native 64-bit executable then runs both image
sets. It requires both the VM image and native callbacks to reside above 4 GiB,
so passing cannot depend on allocating host pointers below the 32-bit boundary.

Each configuration performs 264 checks, including:

- Compiler-provided `cellbits`, `cellmax`, and `cellmin` retain their 32-bit
  values on a 64-bit host.
- Recursive Pawn calls, loop branches, switch tables, and data references.
- Native dispatch, string mutation, error propagation, and sleep/continuation.
- Actual float natives and float opcode optimization, with optimization off/on.
- Cell overflow, signed division/modulus, and 31-bit random results on LP64.
- Clone data/binding independence, re-registration, unresolved imports, and
  explicit rejection of pointer-encoded `SYSREQ.D` instructions.
- Actual `register_native`, `BuildNativeTable`, `PortableDynaNative`, and
  `amxx_DynaCallback` across separate provider/consumer AMXs: numbers, copied
  strings, by-reference cells, arrays, recursive calls, and all 16 parameters
  during a nested dynamic call.
- Explicit errors for style-1 registration, `param_convert`, and stale dynamic
  bindings after the registry is cleared.

`native_dependencies.h/.cpp`, `amxmodx.h`, and `CPlugin.h` isolate only services
that normally come from the game process. They supply plugin identity lookups,
disabled performance logging, log capture, and string/address adapters backed
by the actual AMX API. They do not replace VM execution, dynamic dispatch,
registration, or native parameter/array copying. Unused debugger, library
registration, and formatting paths abort or raise an exception if called.

This is not a GoldSrc server simulation. The actual engine lifecycle, debugger
error forwards, filesystem, cvars, timers, and game-facing forward APIs require
the bundled on-device smoke plugins. The host gate and tablet gate establish
different parts of the implementation.

AddressSanitizer and all UndefinedBehaviorSanitizer checks, including alignment,
are enabled with `--sanitize`. On a host running the executable under `ptrace`,
LeakSanitizer itself cannot run; use `ASAN_OPTIONS=detect_leaks=0` only on that
host. GitHub Actions keeps leak checking enabled.
