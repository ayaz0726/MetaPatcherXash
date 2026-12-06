#!/usr/bin/env bash
# Build the exact 5488 compiler on the CI host; its Pawn output uses 32-bit cells.
set -euo pipefail

TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_AMXX_ROOT="$TRUENG_ROOT/native/amxmodx"
TRUENG_CMAKE="${TRUENG_CMAKE:-cmake}"
TRUENG_HOST_BUILD="${TRUENG_AMXX_HOST_BUILD:-$TRUENG_ROOT/.trueng-build/amxx-host}"
if [[ "$(git -C "$TRUENG_AMXX_ROOT" rev-parse HEAD)" != 844eebd471635c197f5f4fffb71c2ea0628310fd ]]; then
    printf 'AMXX checkout differs from the reviewed 1.10.0.5488 source pin.\n' >&2
    exit 1
fi
"$TRUENG_CMAKE" -S "$TRUENG_ROOT/scripts/trueng/amxx" -B "$TRUENG_HOST_BUILD" -G Ninja \
    -DCMAKE_BUILD_TYPE=Release -DTRUENG_AMXX_HOST_COMPILER=ON "-DTRUENG_AMXX_ROOT=$TRUENG_AMXX_ROOT"
"$TRUENG_CMAKE" --build "$TRUENG_HOST_BUILD" --target amxxpc --parallel "${TRUENG_JOBS:-2}"
printf 'AMXX compiler ready: %s/amxxpc (run with this directory as the working directory)\n' "$TRUENG_HOST_BUILD"
