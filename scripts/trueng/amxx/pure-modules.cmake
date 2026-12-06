set(pure_root "${TRUENG_AMXX_ROOT}/modules")

trueng_add_amxx_module(nvault
    SOURCES "${pure_root}/nvault/amxxapi.cpp" "${pure_root}/nvault/Binary.cpp"
        "${pure_root}/nvault/Journal.cpp" "${pure_root}/nvault/NVault.cpp"
    INCLUDE_DIRECTORIES "${pure_root}/nvault")

trueng_add_amxx_module(sockets
    SOURCES "${pure_root}/sockets/sockets.cpp"
    INCLUDE_DIRECTORIES "${pure_root}/sockets")

trueng_add_amxx_module(json
    SOURCES "${pure_root}/json/JsonMngr.cpp" "${pure_root}/json/JsonNatives.cpp"
        "${TRUENG_AMXX_ROOT}/third_party/parson/parson.c"
    INCLUDE_DIRECTORIES "${pure_root}/json" "${TRUENG_AMXX_ROOT}/third_party/parson")

trueng_add_amxx_module(geoip
    SOURCES "${pure_root}/geoip/geoip_main.cpp" "${pure_root}/geoip/geoip_natives.cpp"
        "${pure_root}/geoip/geoip_util.cpp"
        "${TRUENG_AMXX_ROOT}/third_party/libmaxminddb/data-pool.c"
        "${TRUENG_AMXX_ROOT}/third_party/libmaxminddb/maxminddb.c"
    INCLUDE_DIRECTORIES "${pure_root}/geoip" "${TRUENG_AMXX_ROOT}/third_party/libmaxminddb")

set(sqlite_root "${pure_root}/sqlite")
set(sqlite_sources basic_sql.cpp handles.cpp module.cpp threading.cpp oldcompat_sql.cpp
    thread/BaseWorker.cpp thread/ThreadWorker.cpp thread/PosixThreads.cpp
    sqlitepp/SqliteQuery.cpp sqlitepp/SqliteResultSet.cpp
    sqlitepp/SqliteDatabase.cpp sqlitepp/SqliteDriver.cpp)
list(TRANSFORM sqlite_sources PREPEND "${sqlite_root}/")
trueng_add_amxx_module(sqlite LIBCLASS sqlx
    SOURCES ${sqlite_sources} "${TRUENG_AMXX_ROOT}/third_party/sqlite/sqlite3.c"
    INCLUDE_DIRECTORIES "${sqlite_root}" "${sqlite_root}/sqlitepp" "${sqlite_root}/thread"
        "${TRUENG_AMXX_ROOT}/third_party/sqlite"
    COMPILE_DEFINITIONS SM_DEFAULT_THREADER stricmp=strcasecmp)

include("${CMAKE_CURRENT_LIST_DIR}/pcre.cmake")
