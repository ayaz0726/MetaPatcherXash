#!/usr/bin/env bash
# Build the pinned AMXX 1.10.0.5488 Android core with its portable cell32 VM.
set -euo pipefail

TRUENG_ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
TRUENG_AMXX_ROOT="$TRUENG_ROOT/native/amxmodx"
TRUENG_XASH_ROOT="$TRUENG_ROOT/native/xash3d"
TRUENG_AMXX_COMMIT=844eebd471635c197f5f4fffb71c2ea0628310fd
TRUENG_AMTL_COMMIT=bee3fc51a95a6aab4143779316353ed64531fbf3
TRUENG_NDK="${TRUENG_ANDROID_NDK:-$TRUENG_XASH_ROOT/sdk/ndk/29.0.14206865}"
TRUENG_CMAKE="${TRUENG_CMAKE:-cmake}"
TRUENG_BUILD_ROOT="${TRUENG_AMXX_BUILD_ROOT:-$TRUENG_ROOT/.trueng-build/amxx}"
TRUENG_JOBS="${TRUENG_JOBS:-2}"
read -r -a TRUENG_BUILD_ABIS <<< "${TRUENG_ABIS:-armeabi-v7a arm64-v8a x86}"

if [[ ! -f "$TRUENG_NDK/build/cmake/android.toolchain.cmake" ]]; then
    printf 'Android NDK was not found at %s\n' "$TRUENG_NDK" >&2
    exit 1
fi
if [[ ! -f "$TRUENG_AMXX_ROOT/public/amtl/amtl/am-vector.h" ]]; then
    printf 'AMXX sources are incomplete; run git submodule update --init --recursive -- native/amxmodx\n' >&2
    exit 1
fi
if [[ "$(git -C "$TRUENG_AMXX_ROOT" rev-parse HEAD)" != "$TRUENG_AMXX_COMMIT" ]] || \
   [[ "$(git -C "$TRUENG_AMXX_ROOT/public/amtl" rev-parse HEAD)" != "$TRUENG_AMTL_COMMIT" ]]; then
    printf 'AMXX or AMTL checkout differs from the reviewed 1.10.0.5488 source pins.\n' >&2
    exit 1
fi

trueng_apply_patch() {
    local source_root="$1" patch_file="$2"
    if git -C "$source_root" apply --check "$patch_file" 2>/dev/null; then
        git -C "$source_root" apply "$patch_file"
    elif ! git -C "$source_root" apply --reverse --check "$patch_file" 2>/dev/null; then
        printf 'Android source patch does not match: %s\n' "$patch_file" >&2
        exit 1
    fi
}

# Both patches are retained by the parent repository. Local edits are never reset.
trueng_apply_patch "$TRUENG_AMXX_ROOT" "$TRUENG_ROOT/scripts/trueng/amxx-android.patch"
trueng_apply_patch "$TRUENG_AMXX_ROOT/public/amtl" "$TRUENG_ROOT/scripts/trueng/amtl-android.patch"

for TRUENG_ABI in "${TRUENG_BUILD_ABIS[@]}"; do
    case "$TRUENG_ABI" in
        armeabi-v7a) TRUENG_LIB_ARCH=armv7l ;;
        arm64-v8a) TRUENG_LIB_ARCH=arm64 ;;
        x86) TRUENG_LIB_ARCH=i386 ;;
        *) printf 'Unsupported Trueng ABI: %s\n' "$TRUENG_ABI" >&2; exit 1 ;;
    esac
    TRUENG_ABI_BUILD="$TRUENG_BUILD_ROOT/$TRUENG_ABI"
    "$TRUENG_CMAKE" -S "$TRUENG_ROOT/scripts/trueng/amxx" -B "$TRUENG_ABI_BUILD" -G Ninja \
        -DCMAKE_BUILD_TYPE=Release \
        "-DTRUENG_AMXX_ROOT=$TRUENG_AMXX_ROOT" \
        "-DTRUENG_METAMOD_ROOT=$TRUENG_ROOT/native/metamod/metamod" \
        "-DCMAKE_TOOLCHAIN_FILE=$TRUENG_NDK/build/cmake/android.toolchain.cmake" \
        "-DANDROID_NDK=$TRUENG_NDK" \
        "-DANDROID_ABI=$TRUENG_ABI" \
        -DANDROID_PLATFORM=android-21 \
        -DANDROID_STL=c++_static
    "$TRUENG_CMAKE" --build "$TRUENG_ABI_BUILD" --target amxmodx --parallel "$TRUENG_JOBS"
    TRUENG_LIBRARY="$TRUENG_ABI_BUILD/libamxmodx_android_$TRUENG_LIB_ARCH.so"
    if [[ ! -s "$TRUENG_LIBRARY" ]]; then
        printf 'AMXX did not produce its expected Android library: %s\n' "$TRUENG_LIBRARY" >&2
        exit 1
    fi
    TRUENG_JNI_DIR="$TRUENG_XASH_ROOT/android/app/src/main/jniLibs/$TRUENG_ABI"
    mkdir -p -- "$TRUENG_JNI_DIR"
    install -m 755 -- "$TRUENG_LIBRARY" "$TRUENG_JNI_DIR/"
    printf 'Staged AMXX 1.10.0.5488 cell32 interpreter for %s\n' "$TRUENG_ABI"
done
