# Loaded by CMAKE_PROJECT_cs16-client_INCLUDE. Keep the upstream project as
# CMAKE_SOURCE_DIR: mainui_cpp resolves several source paths relative to it.
include_guard(GLOBAL)

function(trueng_finalize_cs16)
    if(NOT ANDROID)
        message(FATAL_ERROR "The Trueng CS16 overlay requires an Android toolchain")
    endif()

    foreach(trueng_target client menu regamedll yapb)
        if(NOT TARGET ${trueng_target})
            message(FATAL_ERROR "CS16Client did not define target ${trueng_target}")
        endif()
    endforeach()

    # Half-Life and CS both normally produce client_android_<arch>.so. Their
    # menu lookup names also overlap, so give both CS libraries distinct names.
    # Xash3D resolves these with -clientlib @trueng_csclient and
    # -menulib @trueng_csmenu, preserving its normal platform suffix handling.
    set_target_properties(client PROPERTIES
        OUTPUT_NAME "trueng_csclient${POSTFIX}")
    set_target_properties(menu PROPERTIES
        OUTPUT_NAME "trueng_csmenu${POSTFIX}")

    # AMXX menus need two player fields. Compile their access inside the real
    # GameDLL instead of interpreting desktop private-data offsets in AMXX.
    target_sources(regamedll PRIVATE
        "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/cs16/trueng_menu_bridge.cpp"
        "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/cs16/trueng_ham_bridge.cpp"
        "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/cs16/trueng_game_fields.cpp")
    # Read real private members for the versioned metadata API. This only
    # disables C++ access checks in this one translation unit; its class
    # declarations and their native layouts remain the GameDLL's own.
    set_source_files_properties(
        "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/cs16/trueng_game_fields.cpp"
        TARGET_DIRECTORY regamedll
        PROPERTIES COMPILE_OPTIONS "-fno-access-control")

    # Read actual CMake output paths instead of guessing subproject layouts.
    file(GENERATE
        OUTPUT "${CMAKE_BINARY_DIR}/trueng-native-libraries-$<CONFIG>.txt"
        CONTENT "$<TARGET_FILE:client>\n$<TARGET_FILE:menu>\n$<TARGET_FILE:regamedll>\n$<TARGET_FILE:yapb>\n")
endfunction()

# project() includes this file before the targets exist. Apply the overlay at
# the end of the upstream root directory, after it has added all subprojects.
cmake_language(DEFER CALL trueng_finalize_cs16)
