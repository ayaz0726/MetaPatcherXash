# PCRE1 is required by the pinned AMXX regex interface. Build the official
# final 8.45 source for this ABI; never link AMXX's desktop-only archives.
set(TRUENG_PCRE_ROOT "${TRUENG_ROOT}/native/pcre1" CACHE PATH "Pinned PCRE 8.45 source")
if(NOT EXISTS "${TRUENG_PCRE_ROOT}/CMakeLists.txt")
    message(FATAL_ERROR "Initialize the pinned native/pcre1 submodule")
endif()
# PCRE 8.45 requests policies removed in CMake 4. Apply the retained,
# CMake-only compatibility patch for both host checks and Android builds.
find_package(Git REQUIRED QUIET)
set(TRUENG_PCRE_CMAKE_PATCH "${CMAKE_CURRENT_LIST_DIR}/../pcre-cmake.patch")
execute_process(COMMAND "${GIT_EXECUTABLE}" -C "${TRUENG_PCRE_ROOT}"
    apply --check "${TRUENG_PCRE_CMAKE_PATCH}"
    RESULT_VARIABLE TRUENG_PCRE_PATCH_CHECK OUTPUT_QUIET ERROR_QUIET)
if(TRUENG_PCRE_PATCH_CHECK EQUAL 0)
    execute_process(COMMAND "${GIT_EXECUTABLE}" -C "${TRUENG_PCRE_ROOT}"
        apply "${TRUENG_PCRE_CMAKE_PATCH}" COMMAND_ERROR_IS_FATAL ANY)
else()
    execute_process(COMMAND "${GIT_EXECUTABLE}" -C "${TRUENG_PCRE_ROOT}"
        apply --reverse --check "${TRUENG_PCRE_CMAKE_PATCH}"
        RESULT_VARIABLE TRUENG_PCRE_PATCH_CHECK OUTPUT_QUIET ERROR_QUIET)
    if(NOT TRUENG_PCRE_PATCH_CHECK EQUAL 0)
        message(FATAL_ERROR "PCRE CMake compatibility patch does not match the source checkout")
    endif()
endif()
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(PCRE_BUILD_PCRE8 ON CACHE BOOL "" FORCE)
set(PCRE_BUILD_PCRE16 OFF CACHE BOOL "" FORCE)
set(PCRE_BUILD_PCRE32 OFF CACHE BOOL "" FORCE)
set(PCRE_BUILD_PCRECPP OFF CACHE BOOL "" FORCE)
set(PCRE_BUILD_PCREGREP OFF CACHE BOOL "" FORCE)
set(PCRE_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_UTF ON CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_UNICODE_PROPERTIES ON CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_JIT OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_PCREGREP_JIT OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_LIBZ OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_LIBBZ2 OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_LIBREADLINE OFF CACHE BOOL "" FORCE)
set(PCRE_SUPPORT_LIBEDIT OFF CACHE BOOL "" FORCE)
set(PCRE_REBUILD_CHARTABLES OFF CACHE BOOL "" FORCE)
add_subdirectory("${TRUENG_PCRE_ROOT}" "${CMAKE_CURRENT_BINARY_DIR}/pcre" EXCLUDE_FROM_ALL)
set_target_properties(pcre PROPERTIES POSITION_INDEPENDENT_CODE ON C_VISIBILITY_PRESET hidden)

trueng_add_amxx_module(regex
    SOURCES "${TRUENG_AMXX_ROOT}/modules/regex/module.cpp"
        "${TRUENG_AMXX_ROOT}/modules/regex/CRegEx.cpp"
        "${TRUENG_AMXX_ROOT}/modules/regex/utils.cpp"
    INCLUDE_DIRECTORIES "${CMAKE_CURRENT_BINARY_DIR}/pcre" "${TRUENG_AMXX_ROOT}/modules/regex"
    COMPILE_DEFINITIONS PCRE_STATIC
    LINK_LIBRARIES pcre)
