#!/usr/bin/env bash
# Exercise the actual core handle registry with 32-bit cells on the host.
set -euo pipefail

TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_HOST_CXX="${TRUENG_HOST_CXX:-c++}"
TRUENG_TEST_BUILD_DIR=$(mktemp -d)
trap 'rm -rf -- "$TRUENG_TEST_BUILD_DIR"' EXIT

"$TRUENG_HOST_CXX" -std=c++17 -g -fsanitize=address,undefined \
    -fno-omit-frame-pointer -DPAWN_CELL_SIZE=32 -DHAVE_STDINT_H \
    -I "$TRUENG_ROOT/native/amxmodx/amxmodx" \
    "$TRUENG_ROOT/scripts/trueng/amxx-tests/pawn_handles_test.cpp" \
    "$TRUENG_ROOT/native/amxmodx/amxmodx/PawnHandles.cpp" \
    -o "$TRUENG_TEST_BUILD_DIR/pawn-handles-test"

"$TRUENG_TEST_BUILD_DIR/pawn-handles-test"
