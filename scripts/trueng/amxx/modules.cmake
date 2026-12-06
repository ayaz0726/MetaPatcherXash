# Shared build contract for the pinned AMXX modules. Native addresses stay
# pointer-sized; the module SDK and all Pawn-facing values use 32-bit cells.
include_guard(GLOBAL)
include(CMakeParseArguments)

function(trueng_add_amxx_module name)
    cmake_parse_arguments(MOD "" "LIBRARY;LIBCLASS" "SOURCES;INCLUDE_DIRECTORIES;COMPILE_DEFINITIONS;LINK_LIBRARIES" ${ARGN})
    if(MOD_UNPARSED_ARGUMENTS OR NOT MOD_SOURCES OR NOT name MATCHES "^[a-z][a-z0-9_]*$")
        message(FATAL_ERROR "Invalid AMXX module definition: ${name}")
    endif()
    if(NOT MOD_LIBRARY)
        set(MOD_LIBRARY "${name}")
    endif()
    set(target "${name}_amxx")
    get_target_property(core_includes amxmodx INCLUDE_DIRECTORIES)
    add_library(${target} SHARED ${MOD_SOURCES}
        "${TRUENG_AMXX_ROOT}/public/sdk/amxxmodule.cpp")
    set_target_properties(${target} PROPERTIES
        OUTPUT_NAME "${name}_amxx_android_${TRUENG_ARCH}")
    target_include_directories(${target} PRIVATE ${MOD_INCLUDE_DIRECTORIES} ${core_includes})
    target_compile_definitions(${target} PRIVATE _LINUX LINUX POSIX HAVE_STDINT_H
        PAWN_CELL_SIZE=32 AMX_PORTABLE_C=1 AMXX_GENERATED_BUILD
        TRUENG_METAMOD_SDK=1 ${MOD_COMPILE_DEFINITIONS})
    target_compile_options(${target} PRIVATE -fno-strict-aliasing -fvisibility=hidden
        -include "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/sdk_compat.h"
        $<$<COMPILE_LANGUAGE:CXX>:-fvisibility-inlines-hidden>
        $<$<COMPILE_LANGUAGE:CXX>:-fno-exceptions>
        $<$<COMPILE_LANGUAGE:CXX>:-fno-rtti>
        -Wno-register -Wno-deprecated-register -Wno-invalid-offsetof -Wno-write-strings)
    target_link_options(${target} PRIVATE -Wl,--no-undefined)
    target_link_libraries(${target} PRIVATE dl m ${MOD_LINK_LIBRARIES})
    set_property(GLOBAL APPEND PROPERTY TRUENG_AMXX_MODULE_TARGETS ${target})
    set_property(GLOBAL APPEND PROPERTY TRUENG_AMXX_MODULE_MANIFEST
        "${name}|$<TARGET_FILE:${target}>|${MOD_LIBRARY}|${MOD_LIBCLASS}\n")
endfunction()

include("${CMAKE_CURRENT_LIST_DIR}/pure-modules.cmake")
if(EXISTS "${CMAKE_CURRENT_LIST_DIR}/game-modules.cmake")
    include("${CMAKE_CURRENT_LIST_DIR}/game-modules.cmake")
endif()
if(EXISTS "${CMAKE_CURRENT_LIST_DIR}/ham-module.cmake")
    include("${CMAKE_CURRENT_LIST_DIR}/ham-module.cmake")
endif()

get_property(module_targets GLOBAL PROPERTY TRUENG_AMXX_MODULE_TARGETS)
get_property(module_lines GLOBAL PROPERTY TRUENG_AMXX_MODULE_MANIFEST)
list(JOIN module_lines "" module_manifest)
file(GENERATE OUTPUT "${CMAKE_BINARY_DIR}/trueng-amxx-libraries-$<CONFIG>.txt"
    CONTENT "core|$<TARGET_FILE:amxmodx>||\n${module_manifest}")
add_custom_target(trueng_amxx_all DEPENDS amxmodx ${module_targets})
