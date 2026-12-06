# AMXX pure-module checks

Run `python3 scripts/trueng/verify_amxx_modules.py` after initializing the pinned
AMXX and PCRE submodules and applying the Android source patches. The runner uses
ASan and UBSan on a 64-bit Linux host, with ordinary 32-bit Pawn cells. Set
`TRUENG_CMAKE` / `TRUENG_NINJA` if those tools are outside PATH. A ptrace-based local
executor can use `--no-leak-check`; CI should keep leak detection enabled.

The tests compile the **actual production module source lists**, SDK glue,
SQLite engine, parson and PCRE. They call the module's actual native registration
and native functions. A small boundary adapter supplies Pawn memory/string
operations and records forwards; it does not replace the module algorithms.

Covered behavior includes nVault close/reopen persistence, socket text/binary I/O
and invalid lengths/closed-peer handling, JSON UTF-8 data and numeric updates,
PCRE Unicode captures and invalid expressions, SQLite synchronous queries and
two real worker-thread callbacks (including zero-sized data after job reuse),
and module shutdown. A separate comparison checks the core and copied SDK AMX
and native table layouts. This is not an Android engine or physical-device test.
GeoIP is compiled separately and requires a user-supplied database for lookups.
