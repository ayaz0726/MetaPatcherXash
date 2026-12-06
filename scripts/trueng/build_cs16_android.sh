#!/usr/bin/env bash
# Build CS16Client's native libraries for the existing Xash3D APK.
# Run after native/xash3d/scripts/gha/deps_android.sh has installed the NDK.
set -euo pipefail

TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_XASH_ROOT="$TRUENG_ROOT/native/xash3d"
TRUENG_CS_ROOT="$TRUENG_ROOT/native/cs16-client"
TRUENG_NDK_VERSION="29.0.14206865"
TRUENG_NDK="${TRUENG_ANDROID_NDK:-$TRUENG_XASH_ROOT/sdk/ndk/$TRUENG_NDK_VERSION}"
TRUENG_CMAKE="${TRUENG_CMAKE:-cmake}"
TRUENG_BUILD_ROOT="${TRUENG_BUILD_ROOT:-$TRUENG_ROOT/.trueng-build/cs16}"
TRUENG_JOBS="${TRUENG_JOBS:-2}"
read -r -a TRUENG_BUILD_ABIS <<< "${TRUENG_ABIS:-armeabi-v7a arm64-v8a x86}"

if [[ ! -f "$TRUENG_NDK/build/cmake/android.toolchain.cmake" ]]; then
    printf 'Android NDK %s was not found at %s\n' "$TRUENG_NDK_VERSION" "$TRUENG_NDK" >&2
    exit 1
fi
for TRUENG_REQUIRED in CMakeLists.txt 3rdparty/mainui_cpp/CMakeLists.txt \
    3rdparty/ReGameDLL_CS/CMakeLists.txt 3rdparty/yapb/CMakeLists.txt; do
    if [[ ! -f "$TRUENG_CS_ROOT/$TRUENG_REQUIRED" ]]; then
        printf 'Missing CS16Client source: %s\nRun git -C native/cs16-client submodule update --init --recursive\n' \
            "$TRUENG_REQUIRED" >&2
        exit 1
    fi
done

# CMake's Android default is c++_static, also used by the engine's independent
# CMake builds. Keep the same choice and one NDK for all bundled native code.
# Sequential ABI configuration is intentional: upstream CMake regenerates its
# android/app/src/main/assets directory during each configure operation.
for TRUENG_ABI in "${TRUENG_BUILD_ABIS[@]}"; do
    case "$TRUENG_ABI" in
        armeabi-v7a|arm64-v8a|x86) ;;
        *) printf 'Unsupported Trueng ABI: %s\n' "$TRUENG_ABI" >&2; exit 1 ;;
    esac
    TRUENG_ABI_BUILD="$TRUENG_BUILD_ROOT/$TRUENG_ABI"
    TRUENG_JNI_DIR="$TRUENG_XASH_ROOT/android/app/src/main/jniLibs/$TRUENG_ABI"

    "$TRUENG_CMAKE" -S "$TRUENG_CS_ROOT" -B "$TRUENG_ABI_BUILD" -G Ninja \
        -DCMAKE_BUILD_TYPE=Release \
        "-DCMAKE_TOOLCHAIN_FILE=$TRUENG_NDK/build/cmake/android.toolchain.cmake" \
        "-DANDROID_NDK=$TRUENG_NDK" \
        "-DANDROID_ABI=$TRUENG_ABI" \
        -DANDROID_PLATFORM=android-21 \
        -DANDROID_STL=c++_static \
        -DBUILD_CLIENT=ON -DBUILD_MAINUI=ON -DBUILD_SERVER=ON \
        "-DCMAKE_PROJECT_cs16-client_INCLUDE=$TRUENG_ROOT/scripts/trueng/cs16-overlay.cmake"

    "$TRUENG_CMAKE" --build "$TRUENG_ABI_BUILD" \
        --target client menu regamedll yapb --parallel "$TRUENG_JOBS"

    mkdir -p -- "$TRUENG_JNI_DIR"
    TRUENG_LIBRARY_COUNT=0
    while IFS= read -r TRUENG_LIBRARY; do
        [[ -n "$TRUENG_LIBRARY" ]] || continue
        if [[ ! -s "$TRUENG_LIBRARY" || "$TRUENG_LIBRARY" != *.so ]]; then
            printf 'Missing or invalid native output: %s\n' "$TRUENG_LIBRARY" >&2
            exit 1
        fi
        install -m 755 -- "$TRUENG_LIBRARY" "$TRUENG_JNI_DIR/"
        TRUENG_LIBRARY_COUNT=$((TRUENG_LIBRARY_COUNT + 1))
    done < "$TRUENG_ABI_BUILD/trueng-native-libraries-Release.txt"
    if [[ "$TRUENG_LIBRARY_COUNT" -ne 4 ]]; then
        printf 'Expected four CS16Client libraries for %s, got %s\n' \
            "$TRUENG_ABI" "$TRUENG_LIBRARY_COUNT" >&2
        exit 1
    fi
    printf 'Staged CS16Client native libraries for %s\n' "$TRUENG_ABI"
done

# Store CS extras in a separate archive. The launcher copies it to private
# storage and passes XASH3D_BUNDLED_GAME_EXTRAS through XashActivity's env extra.
# Keeping them out of the engine's asset root preserves Half-Life resources.
python3 - "$TRUENG_CS_ROOT/android/app/src/main/assets" \
    "$TRUENG_XASH_ROOT/android/app/src/main/assets/trueng/cs16-extras.pk3" <<'PY'
from pathlib import Path
import sys
import zipfile

source, destination = map(Path, sys.argv[1:])
if not source.is_dir():
    raise SystemExit(f"CS16Client did not generate its assets directory: {source}")
files = sorted(path for path in source.rglob("*") if path.is_file())
if not files:
    raise SystemExit("CS16Client generated no extra resources")
destination.parent.mkdir(parents=True, exist_ok=True)
temporary = destination.with_suffix(".pk3.tmp")
with zipfile.ZipFile(temporary, "w", compression=zipfile.ZIP_DEFLATED) as archive:
    for path in files:
        if path.is_symlink():
            raise SystemExit(f"Unexpected symlink in generated CS extras: {path}")
        entry = zipfile.ZipInfo(path.relative_to(source).as_posix(), (1980, 1, 1, 0, 0, 0))
        entry.compress_type = zipfile.ZIP_DEFLATED
        entry.create_system = 3
        entry.external_attr = 0o100644 << 16
        archive.writestr(entry, path.read_bytes())
temporary.replace(destination)
print(f"Packaged {len(files)} CS16Client extra resources: {destination}")
PY
