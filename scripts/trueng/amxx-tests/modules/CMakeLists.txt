cmake_minimum_required(VERSION 3.22)
project(trueng_module_checks LANGUAGES C CXX)
get_filename_component(TRUENG_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../.." ABSOLUTE)
set(TRUENG_AMXX_ROOT "${TRUENG_ROOT}/native/amxmodx")
set(TRUENG_META "${TRUENG_ROOT}/native/metamod/metamod")
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
option(TRUENG_SANITIZE "Run real module native paths with ASan/UBSan" ON)
if(TRUENG_SANITIZE)
    add_compile_options(-fsanitize=address,undefined -fno-omit-frame-pointer)
    add_link_options(-fsanitize=address,undefined)
endif()
include(CMakeParseArguments)
function(trueng_add_amxx_module name)
    if(name STREQUAL "geoip")
        return() # Requires an independently supplied MaxMind data file.
    endif()
    cmake_parse_arguments(MOD "" "LIBRARY;LIBCLASS" "SOURCES;INCLUDE_DIRECTORIES;COMPILE_DEFINITIONS;LINK_LIBRARIES" ${ARGN})
    add_executable(check_${name} ${MOD_SOURCES}
        "${TRUENG_AMXX_ROOT}/public/sdk/amxxmodule.cpp"
        "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/module_test.cpp")
    string(TOUPPER "${name}" variant)
    target_compile_definitions(check_${name} PRIVATE "CHECK_${variant}=1"
        _LINUX LINUX POSIX __ANDROID__ _GNU_SOURCE HAVE_STDINT_H PAWN_CELL_SIZE=32
        AMX_PORTABLE_C=1 AMXAPI= TRUENG_METAMOD_SDK=1 ${MOD_COMPILE_DEFINITIONS})
    target_include_directories(check_${name} PRIVATE ${MOD_INCLUDE_DIRECTORIES}
        "${TRUENG_AMXX_ROOT}/public" "${TRUENG_AMXX_ROOT}/public/sdk"
        "${TRUENG_AMXX_ROOT}/public/amtl" "${TRUENG_AMXX_ROOT}/public/amtl/amtl"
        "${TRUENG_AMXX_ROOT}/amxmodx" "${TRUENG_AMXX_ROOT}/third_party"
        "${TRUENG_META}/src" "${TRUENG_META}/include/common"
        "${TRUENG_META}/include/dlls" "${TRUENG_META}/include/engine"
        "${TRUENG_META}/include/game_shared" "${TRUENG_META}/include/public"
        "${TRUENG_META}/include/pm_shared" "${TRUENG_META}/../public")
    target_compile_options(check_${name} PRIVATE -fno-strict-aliasing
        -include "${TRUENG_ROOT}/scripts/trueng/amxx/sdk_compat.h"
        $<$<COMPILE_LANGUAGE:CXX>:-fno-exceptions>
        $<$<COMPILE_LANGUAGE:CXX>:-fno-rtti> -Wno-write-strings -Wno-register)
    target_link_libraries(check_${name} PRIVATE dl m pthread ${MOD_LINK_LIBRARIES})
endfunction()
# Reuse exactly the production source lists, including the pinned SQLite,
# parson, and PCRE implementations. Only the engine/core boundary is adapted.
include("${TRUENG_ROOT}/scripts/trueng/amxx/pure-modules.cmake")

foreach(layout IN ITEMS core sdk)
    add_executable(layout_${layout} module_layout.cpp)
    target_compile_definitions(layout_${layout} PRIVATE HAVE_STDINT_H PAWN_CELL_SIZE=32
        AMX_PORTABLE_C=1 AMXAPI= LINUX _LINUX POSIX)
    if(layout STREQUAL "core")
        target_compile_definitions(layout_${layout} PRIVATE CHECK_CORE_LAYOUT=1)
    endif()
    target_include_directories(layout_${layout} PRIVATE "${TRUENG_AMXX_ROOT}/modules/nvault"
        "${TRUENG_AMXX_ROOT}/public" "${TRUENG_AMXX_ROOT}/public/sdk"
        "${TRUENG_AMXX_ROOT}/amxmodx")
endforeach()
