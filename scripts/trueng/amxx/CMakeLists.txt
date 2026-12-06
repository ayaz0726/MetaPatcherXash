cmake_minimum_required(VERSION 3.22)
project(trueng_amxx LANGUAGES C CXX)

# This overlay builds the pinned official AMXX sources without their x86-only
# assembly/JIT recipes. Pawn bytecode cells remain 32-bit on every Android ABI.
get_filename_component(TRUENG_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../.." ABSOLUTE)
set(TRUENG_AMXX_ROOT "${TRUENG_ROOT}/native/amxmodx" CACHE PATH "Pinned AMXX source")
set(TRUENG_METAMOD_ROOT "${TRUENG_ROOT}/native/metamod/metamod" CACHE PATH "Patched Metamod SDK")
option(TRUENG_AMXX_HOST_COMPILER "Build the native-host 32-bit-cell Pawn compiler" OFF)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

file(MAKE_DIRECTORY "${CMAKE_CURRENT_BINARY_DIR}/generated")
file(CONFIGURE OUTPUT "${CMAKE_CURRENT_BINARY_DIR}/generated/amxmodx_version_auto.h" CONTENT "#pragma once\n#define AMXX_BUILD_TAG \"\"\n#define AMXX_BUILD_CSET \"844eebd\"\n#define AMXX_BUILD_MAJOR \"1\"\n#define AMXX_BUILD_MINOR \"10\"\n#define AMXX_BUILD_RELEASE \"0\"\n#define AMXX_BUILD_LOCAL_REV \"5488\"\n#define AMXX_BUILD_UNIQUEID AMXX_BUILD_LOCAL_REV \":\" AMXX_BUILD_CSET\n#define AMXX_VERSION_STRING \"1.10.0.5488\"\n#define AMXX_VERSION_FILE 1,10,0,5488\n" @ONLY)

if(TRUENG_AMXX_HOST_COMPILER)
    if(ANDROID)
        message(FATAL_ERROR "The Pawn compiler target must use the host toolchain")
    endif()
    set(PC_ROOT "${TRUENG_AMXX_ROOT}/compiler/libpc300")
    set(PC_SOURCES sc1.c sc2.c sc3.c sc4.c sc5.c sc6.c sc7.c scvars.c scmemfil.c
        scstate.c sclist.c sci18n.c pawncc.c libpawnc.c prefix.c memfile.c sp_symhash.c)
    list(TRANSFORM PC_SOURCES PREPEND "${PC_ROOT}/")
    add_library(amxxpc32 SHARED ${PC_SOURCES})
    set_target_properties(amxxpc32 PROPERTIES PREFIX "" OUTPUT_NAME "amxxpc32"
        C_STANDARD 11 C_STANDARD_REQUIRED ON C_EXTENSIONS ON)
    target_include_directories(amxxpc32 PRIVATE "${PC_ROOT}")
    target_compile_definitions(amxxpc32 PRIVATE LINUX _LINUX POSIX PAWN_CELL_SIZE=32
        ENABLE_BINRELOC NO_MAIN PAWNC_DLL HAVE_STDINT_H _GNU_SOURCE)
    target_link_libraries(amxxpc32 PRIVATE m)

    set(DRIVER_ROOT "${TRUENG_AMXX_ROOT}/compiler/amxxpc")
    add_executable(amxxpc "${DRIVER_ROOT}/amxxpc.cpp" "${DRIVER_ROOT}/Binary.cpp"
        "${DRIVER_ROOT}/amx.cpp")
    target_compile_definitions(amxxpc PRIVATE LINUX _LINUX POSIX PAWN_CELL_SIZE=32
        AMX_ALIGN AMX_ANSIONLY HAVE_STDINT_H AMXX_GENERATED_BUILD)
    target_include_directories(amxxpc PRIVATE "${DRIVER_ROOT}" "${TRUENG_AMXX_ROOT}/public"
        "${TRUENG_AMXX_ROOT}/third_party" "${CMAKE_CURRENT_BINARY_DIR}/generated")
    target_link_libraries(amxxpc PRIVATE z dl m)
    add_dependencies(amxxpc amxxpc32)
    return()
endif()

if(NOT ANDROID)
    message(FATAL_ERROR "Use the Android NDK toolchain for the AMXX plugin")
endif()

# Android JNI variant of the exact AMXX 5488 Pawn compiler, not an ELF executable.
set(TRUENG_PC_ROOT "${TRUENG_AMXX_ROOT}/compiler/libpc300")
set(TRUENG_PC_SOURCES sc1.c sc2.c sc3.c sc4.c sc5.c sc6.c sc7.c scvars.c scmemfil.c
    scstate.c sclist.c sci18n.c libpawnc.c prefix.c memfile.c sp_symhash.c)
list(TRANSFORM TRUENG_PC_SOURCES PREPEND "${TRUENG_PC_ROOT}/")
set(TRUENG_DRIVER_ROOT "${TRUENG_AMXX_ROOT}/compiler/amxxpc")
set(TRUENG_DRIVER_SOURCE "${TRUENG_DRIVER_ROOT}/amxxpc.cpp")
set_source_files_properties("${TRUENG_DRIVER_SOURCE}" PROPERTIES
    COMPILE_DEFINITIONS "EMSCRIPTEN;TRUENG_ANDROID_COMPILER;main=trueng_amxxpc_main")
add_library(trueng_pawn_compiler SHARED
    ${TRUENG_PC_SOURCES}
    "${TRUENG_DRIVER_SOURCE}"
    "${TRUENG_DRIVER_ROOT}/Binary.cpp"
    "${TRUENG_DRIVER_ROOT}/amx.cpp"
    "${CMAKE_CURRENT_LIST_DIR}/android_compiler_jni.cpp")
target_include_directories(trueng_pawn_compiler PRIVATE
    "${TRUENG_PC_ROOT}" "${TRUENG_DRIVER_ROOT}"
    "${TRUENG_AMXX_ROOT}/public" "${TRUENG_AMXX_ROOT}/third_party"
    "${CMAKE_CURRENT_BINARY_DIR}/generated")
target_compile_definitions(trueng_pawn_compiler PRIVATE LINUX _LINUX POSIX
    PAWN_CELL_SIZE=32 ENABLE_BINRELOC NO_MAIN PAWNC_DLL HAVE_STDINT_H _GNU_SOURCE
    AMX_ALIGN AMX_ANSIONLY AMXX_GENERATED_BUILD
    __BYTE_ORDER=__BYTE_ORDER__)
target_link_libraries(trueng_pawn_compiler PRIVATE z dl m)
set_target_properties(trueng_pawn_compiler PROPERTIES OUTPUT_NAME "trueng_pawn_compiler")
if(ANDROID_ABI STREQUAL "armeabi-v7a")
    set(TRUENG_ARCH armv7l)
elseif(ANDROID_ABI STREQUAL "arm64-v8a")
    set(TRUENG_ARCH arm64)
elseif(ANDROID_ABI STREQUAL "x86")
    set(TRUENG_ARCH i386)
else()
    message(FATAL_ERROR "Unsupported Android ABI: ${ANDROID_ABI}")
endif()

set(AMXX_CORE_SOURCES
    meta_api.cpp CVault.cpp vault.cpp float.cpp file.cpp modules.cpp CMisc.cpp
    CTask.cpp string.cpp amxmodx.cpp CEvent.cpp CCmd.cpp CLogEvent.cpp srvcmd.cpp
    strptime.cpp amxcore.cpp amxtime.cpp power.cpp amxxlog.cpp fakemeta.cpp
    amxxfile.cpp CLang.cpp emsg.cpp CForward.cpp CPlugin.cpp CModule.cpp CMenu.cpp
    util.cpp amx.cpp amxdbg.cpp natives.cpp newmenus.cpp debugger.cpp optimizer.cpp
    format.cpp messages.cpp libraries.cpp vector.cpp sorting.cpp nongpl_matches.cpp
    CFlagManager.cpp datastructs.cpp trie_natives.cpp CDataPack.cpp datapacks.cpp
    stackstructs.cpp CTextParsers.cpp textparse.cpp CvarManager.cpp cvars.cpp
    CLibrarySys.cpp CGameConfigs.cpp gameconfigs.cpp CoreConfig.cpp sm_crc32.cpp PawnHandles.cpp
    GameMenuBridge.cpp FieldBridge.cpp TruengEngineBridge.cpp AmxxRuntimeStatus.cpp)
list(TRANSFORM AMXX_CORE_SOURCES PREPEND "${TRUENG_AMXX_ROOT}/amxmodx/")
list(APPEND AMXX_CORE_SOURCES
    "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
    "${TRUENG_AMXX_ROOT}/public/memtools/CDetour/detours.cpp"
    "${TRUENG_AMXX_ROOT}/public/resdk/mod_rehlds_api.cpp"
    "${TRUENG_AMXX_ROOT}/support/versionlib/versionlib.cpp")
set_source_files_properties("${TRUENG_AMXX_ROOT}/support/versionlib/versionlib.cpp"
    PROPERTIES COMPILE_OPTIONS "-UAMXX_USE_VERSIONLIB")
set(HASH_SOURCES hashing.cpp hashers/crc32.cpp hashers/keccak.cpp hashers/md5.cpp
    hashers/sha1.cpp hashers/sha3.cpp hashers/sha256.cpp)
list(TRANSFORM HASH_SOURCES PREPEND "${TRUENG_AMXX_ROOT}/third_party/hashing/")
set(UTF8_SOURCES utf8rewind.c unicodedatabase.c internal/casemapping.c internal/codepoint.c
    internal/composition.c internal/database.c internal/decomposition.c internal/seeking.c internal/streaming.c)
list(TRANSFORM UTF8_SOURCES PREPEND "${TRUENG_AMXX_ROOT}/third_party/utf8rewind/")

add_library(amxmodx SHARED ${AMXX_CORE_SOURCES} ${HASH_SOURCES} ${UTF8_SOURCES})
set_target_properties(amxmodx PROPERTIES OUTPUT_NAME "amxmodx_android_${TRUENG_ARCH}")
target_include_directories(amxmodx PRIVATE
    "${CMAKE_CURRENT_BINARY_DIR}/generated"
    "${TRUENG_AMXX_ROOT}/support/versionlib"
    "${TRUENG_AMXX_ROOT}/amxmodx" "${TRUENG_AMXX_ROOT}/public"
    "${TRUENG_AMXX_ROOT}/public/sdk" "${TRUENG_AMXX_ROOT}/public/amtl"
    "${TRUENG_AMXX_ROOT}/public/amtl/amtl" "${TRUENG_AMXX_ROOT}/public/memtools"
    "${TRUENG_AMXX_ROOT}/third_party" "${TRUENG_AMXX_ROOT}/third_party/hashing"
    "${TRUENG_AMXX_ROOT}/third_party/zlib" "${TRUENG_AMXX_ROOT}/third_party/utf8rewind"
    "${TRUENG_ROOT}/native/xash3d/public"
    "${TRUENG_METAMOD_ROOT}/src" "${TRUENG_METAMOD_ROOT}/include/common"
    "${TRUENG_METAMOD_ROOT}/include/dlls" "${TRUENG_METAMOD_ROOT}/include/engine"
    "${TRUENG_METAMOD_ROOT}/include/game_shared" "${TRUENG_METAMOD_ROOT}/include/public"
    "${TRUENG_METAMOD_ROOT}/include/pm_shared" "${TRUENG_METAMOD_ROOT}/../public")
target_compile_definitions(amxmodx PRIVATE _LINUX LINUX POSIX HAVE_STDINT_H
    AMX_NOPROPLIST AMXMODX_BUILD PAWN_CELL_SIZE=32 AMX_PORTABLE_C=1 AMXX_GENERATED_BUILD AMXX_USE_VERSIONLIB
    UTF8REWINDS_EXPORTS TRUENG_METAMOD_SDK=1)
target_compile_options(amxmodx PRIVATE -fno-strict-aliasing -fvisibility=hidden
    -include "${CMAKE_CURRENT_LIST_DIR}/sdk_compat.h"
    $<$<COMPILE_LANGUAGE:CXX>:-fvisibility-inlines-hidden>
    $<$<COMPILE_LANGUAGE:CXX>:-fno-exceptions>
    $<$<COMPILE_LANGUAGE:CXX>:-fno-rtti>
    -Wno-register -Wno-deprecated-register -Wno-invalid-offsetof -Wno-write-strings)
target_link_options(amxmodx PRIVATE -Wl,--no-undefined)
target_link_libraries(amxmodx PRIVATE z dl m)

include("${CMAKE_CURRENT_LIST_DIR}/modules.cmake")
