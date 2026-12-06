#!/usr/bin/env bash
# Build the pinned Metamod-FWGS Android port into the existing Xash3D APK.
# Native changes live in the parent patch, not in an unpublished submodule commit.
set -euo pipefail

TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_XASH_ROOT="$TRUENG_ROOT/native/xash3d"
TRUENG_METAMOD_ROOT="$TRUENG_ROOT/native/metamod"
TRUENG_METAMOD_COMMIT="7cb9a6cc94c1b0248080691137a6adfb55a468c2"
TRUENG_METAMOD_PATCH="$TRUENG_ROOT/scripts/trueng/metamod-android.patch"
TRUENG_NDK="${TRUENG_ANDROID_NDK:-$TRUENG_XASH_ROOT/sdk/ndk/29.0.14206865}"
TRUENG_CMAKE="${TRUENG_CMAKE:-cmake}"
TRUENG_METAMOD_BUILD_ROOT="${TRUENG_METAMOD_BUILD_ROOT:-$TRUENG_ROOT/.trueng-build/metamod}"
TRUENG_JOBS="${TRUENG_JOBS:-2}"
read -r -a TRUENG_BUILD_ABIS <<< "${TRUENG_ABIS:-armeabi-v7a arm64-v8a x86}"

if [[ ! -f "$TRUENG_NDK/build/cmake/android.toolchain.cmake" ]]; then
    printf 'Android NDK was not found at %s\n' "$TRUENG_NDK" >&2
    exit 1
fi
if [[ ! -f "$TRUENG_METAMOD_ROOT/library-suffix/CMakeLists.txt" ]]; then
    printf 'Metamod sources are incomplete; run git submodule update --init --recursive -- native/metamod\n' >&2
    exit 1
fi
if [[ "$(git -C "$TRUENG_METAMOD_ROOT" rev-parse HEAD)" != "$TRUENG_METAMOD_COMMIT" ]]; then
    printf 'Metamod checkout differs from the reviewed upstream commit %s\n' "$TRUENG_METAMOD_COMMIT" >&2
    exit 1
fi

# Re-running the build is safe; unrelated local edits are never discarded.
if git -C "$TRUENG_METAMOD_ROOT" apply --check "$TRUENG_METAMOD_PATCH" 2>/dev/null; then
    git -C "$TRUENG_METAMOD_ROOT" apply "$TRUENG_METAMOD_PATCH"
elif ! git -C "$TRUENG_METAMOD_ROOT" apply --reverse --check "$TRUENG_METAMOD_PATCH" 2>/dev/null; then
    printf 'Metamod Android patch does not match the current source files.\n' >&2
    exit 1
fi

for TRUENG_ABI in "${TRUENG_BUILD_ABIS[@]}"; do
    case "$TRUENG_ABI" in
        armeabi-v7a) TRUENG_LIB_ARCH=armv7l ;;
        arm64-v8a) TRUENG_LIB_ARCH=arm64 ;;
        x86) TRUENG_LIB_ARCH=i386 ;;
        *) printf 'Unsupported Trueng ABI: %s\n' "$TRUENG_ABI" >&2; exit 1 ;;
    esac
    TRUENG_ABI_BUILD="$TRUENG_METAMOD_BUILD_ROOT/$TRUENG_ABI"
    TRUENG_JNI_DIR="$TRUENG_XASH_ROOT/android/app/src/main/jniLibs/$TRUENG_ABI"

    "$TRUENG_CMAKE" -S "$TRUENG_METAMOD_ROOT" -B "$TRUENG_ABI_BUILD" -G Ninja \
        -DCMAKE_BUILD_TYPE=Release \
        "-DCMAKE_TOOLCHAIN_FILE=$TRUENG_NDK/build/cmake/android.toolchain.cmake" \
        "-DANDROID_NDK=$TRUENG_NDK" \
        "-DANDROID_ABI=$TRUENG_ABI" \
        -DANDROID_PLATFORM=android-21 \
        -DANDROID_STL=c++_static \
        "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY=$TRUENG_ABI_BUILD/lib"

    "$TRUENG_CMAKE" --build "$TRUENG_ABI_BUILD" \
        --target metamod --parallel "$TRUENG_JOBS"

    TRUENG_LIBRARY="$TRUENG_ABI_BUILD/lib/libmetamod_android_$TRUENG_LIB_ARCH.so"
    if [[ ! -s "$TRUENG_LIBRARY" ]]; then
        printf 'Metamod did not produce its expected Android library: %s\n' "$TRUENG_LIBRARY" >&2
        exit 1
    fi
    mkdir -p -- "$TRUENG_JNI_DIR"
    install -m 755 -- "$TRUENG_LIBRARY" "$TRUENG_JNI_DIR/"
    printf 'Staged Metamod-FWGS for %s\n' "$TRUENG_ABI"
done
