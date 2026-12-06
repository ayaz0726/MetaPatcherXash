#!/usr/bin/env bash
set -euo pipefail
TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_TEST_BUILD="${TRUENG_HAM_TEST_BUILD:-$TRUENG_ROOT/.trueng-build/ham-thunks-test}"
mkdir -p -- "$TRUENG_TEST_BUILD"
"${CXX:-c++}" -std=c++17 -O1 -g -fno-strict-aliasing -fno-omit-frame-pointer \
    -fsanitize=address,undefined \
    -I"$TRUENG_ROOT/native/amxmodx/modules/hamsandwich" \
    -I"$TRUENG_ROOT/native/metamod/metamod/include/dlls" \
    "$TRUENG_ROOT/scripts/trueng/amxx-tests/ham_thunks_test.cpp" \
    -o "$TRUENG_TEST_BUILD/ham-thunks-test"
"$TRUENG_TEST_BUILD/ham-thunks-test"
