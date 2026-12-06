// Execute the production AMXX module natives on an LP64 host. The adapter
// supplies Pawn memory/string operations and records real registered natives;
// module algorithms, storage, networking and SQLite worker code are unchanged.
#include "amxxmodule.h"
#include <cassert>
#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <initializer_list>
#include <map>
#include <string>
#include <vector>
#include <sys/socket.h>
#include <unistd.h>

static AMX vm{};
static cell memory[16384];
static std::map<std::string, AMX_NATIVE> natives;
static std::string directory;
static int errors = 0, checks = 0;
static void check_at(bool value, const char *expression, int line) {
    if (!value) { fprintf(stderr, "Check failed at line %d: %s\n", line, expression); std::abort(); }
    ++checks;
}
#define check(value) check_at((value), #value, __LINE__)
static cell *address(AMX *, cell offset) {
    check(offset >= 0 && static_cast<size_t>(offset) < sizeof(memory) && offset % 4 == 0);
    return reinterpret_cast<cell *>(reinterpret_cast<char *>(memory) + offset);
}
static char *get_string(AMX *amx, cell offset, int buffer, int *length) {
    static char strings[4][8192];
    check(buffer >= 0 && buffer < 4);
    cell *source = address(amx, offset); size_t i = 0;
    while (source[i] && i < sizeof(strings[0]) - 1) { strings[buffer][i] = source[i]; ++i; }
    strings[buffer][i] = 0; if (length) *length = static_cast<int>(i);
    return strings[buffer];
}
static int set_string(AMX *amx, cell offset, const char *source, int limit) {
    cell *destination = address(amx, offset); int n = 0;
    while (source[n] && n < limit) { destination[n] = static_cast<unsigned char>(source[n]); ++n; }
    destination[n] = 0; return n;
}
static int set_utf8_string(AMX *amx, cell offset, const char *source, size_t length, size_t limit) {
    // These fixtures fit completely, so no UTF-8 truncation is requested.
    check(length == strlen(source) && length <= limit);
    return set_string(amx, offset, source, static_cast<int>(limit));
}
static cell string_at(cell offset, const char *text) { set_string(&vm, offset, text, 4095); return offset; }
static int add_natives(const AMX_NATIVE_INFO *table) {
    while (table->name) { AMX_NATIVE function = table->func; natives[table->name] = function; ++table; }
    return 1;
}
static cell call(const char *name, std::initializer_list<cell> arguments) {
    check(natives.count(name) != 0);
    std::vector<cell> params; params.push_back(arguments.size() * sizeof(cell));
    params.insert(params.end(), arguments);
    return natives.at(name)(&vm, params.data());
}
static void log_error(AMX *, int, const char *, ...) { ++errors; }
static void log_message(const char *, ...) {}
static const char *local_info(const char *name, const char *fallback) {
    return strcmp(name, "amxx_datadir") == 0 ? directory.c_str() : fallback;
}
static char *build_path_r(char *output, size_t size, const char *format, ...) {
    va_list ap; va_start(ap, format); vsnprintf(output, size, format, ap); va_end(ap); return output;
}
static char *build_path(const char *format, ...) {
    static char output[4096]; va_list ap; va_start(ap, format);
    vsnprintf(output, sizeof(output), format, ap); va_end(ap); return output;
}
static void register_function(void *, const char *) {}
static cell real_to_cell(REAL value) { cell bits; memcpy(&bits, &value, sizeof(bits)); return bits; }
static REAL cell_to_real(cell bits) { REAL value; memcpy(&value, &bits, sizeof(value)); return value; }
static char *format_string(AMX *amx, cell *params, int first, int *length) {
    // Fixtures contain no format substitutions; the actual module receives
    // the same resulting SQL string it would get from the core formatter.
    return get_string(amx, params[first], 3, length);
}

#if defined(CHECK_SQLITE)
extern DLL_FUNCTIONS *g_pFunctionTable;
extern void OnPluginsLoaded(), OnPluginsUnloading(), OnPluginsUnloaded();
static DLL_FUNCTIONS game_functions{};
static globalvars_t globals{};
static int callbacks = 0, expected_data = 0, outstanding_forwards = 0;
static std::vector<cell> forwarded_data;
static void *register_function_ex(void *, const char *) { return nullptr; }
static size_t add_libraries(const char *, LibType, void *) { return 1; }
static size_t remove_libraries(void *) { return 1; }
static void override_natives(AMX_NATIVE_INFO *, const char *) {}
static int register_forward(AMX *, const char *name, ...) {
    check(strcmp(name, "on_query") == 0);
    va_list ap; va_start(ap, name);
    const int types[] = {FP_CELL, FP_CELL, FP_STRING, FP_CELL, FP_ARRAY, FP_CELL, FP_CELL, FP_DONE};
    for (int type : types) check(va_arg(ap, int) == type);
    va_end(ap); ++outstanding_forwards; return 71;
}
static void unregister_forward(int id) { check(id == 71 && outstanding_forwards > 0); --outstanding_forwards; }
static cell prepare_cells(cell *data, unsigned int count) {
    check(reinterpret_cast<uintptr_t>(data) > UINT32_MAX);
    forwarded_data.assign(data, data + count); return 91;
}
static int execute_forward(int id, ...) {
    check(id == 71); va_list ap; va_start(ap, id);
    check(va_arg(ap, cell) == 0); cell query = va_arg(ap, cell);
    const char *error = va_arg(ap, const char *);
    check(reinterpret_cast<uintptr_t>(error) > UINT32_MAX && error[0] == 0);
    check(va_arg(ap, cell) == 0); check(va_arg(ap, cell) == 91);
    check(va_arg(ap, cell) == expected_data); (void)va_arg(ap, cell); va_end(ap);
    check(call("SQL_NumResults", {query}) == 1);
    check(call("SQL_ReadResult", {query, 0}) == 42);
    if (expected_data) check(forwarded_data.size() == 2 && forwarded_data[0] == 17 && forwarded_data[1] == -25);
    ++callbacks; return 0;
}
static void sql_exec(cell db, const char *text) {
    cell query = call("SQL_PrepareQuery", {db, string_at(4096, text)});
    check(query > 0); check(call("SQL_Execute", {query}) == 1);
    check(call("SQL_FreeHandle", {query}) == 1);
}
#endif

int main(int argc, char **argv) {
    check(sizeof(void *) == 8 && sizeof(cell) == 4 && argc == 2);
    directory = argv[1]; std::filesystem::create_directories(directory);
    vm.data = reinterpret_cast<unsigned char *>(memory);
    g_fn_GetAmxAddr = address; g_fn_GetAmxString = get_string;
    g_fn_SetAmxString = set_string; g_fn_AddNatives = add_natives;
    g_fn_SetAmxStringUTF8Char = set_utf8_string;
    g_fn_LogErrorFunc = log_error; g_fn_Log = log_message;
    g_fn_GetLocalInfo = local_info; g_fn_BuildPathnameR = build_path_r;
    g_fn_BuildPathname = build_path; g_fn_RegisterFunction = register_function;
    g_fn_FormatAmxString = format_string;
    g_fn_RealToCell = real_to_cell; g_fn_CellToReal = cell_to_real;
#if defined(CHECK_SQLITE)
    g_fn_RegisterFunctionEx = register_function_ex;
    g_fn_AddLibraries = add_libraries; g_fn_RemoveLibraries = remove_libraries;
    g_fn_OverrideNatives = override_natives;
    g_fn_RegisterSPForwardByName = register_forward;
    g_fn_UnregisterSPForward = unregister_forward;
    g_fn_PrepareCellArray = prepare_cells; g_fn_ExecuteForward = execute_forward;
    gpGlobals = &globals; g_pFunctionTable = &game_functions;
#endif
    OnAmxxAttach();
#if defined(CHECK_NVAULT)
    cell vault = call("nvault_open", {string_at(1024, "roundtrip")}); check(vault >= 0);
    check(call("nvault_set", {vault, string_at(2048, "counter"), string_at(4096, "73")}) == 1);
    check(call("nvault_get", {vault, 2048}) == 73);
    call("nvault_close", {vault});
    vault = call("nvault_open", {1024}); check(vault >= 0);
    check(call("nvault_get", {vault, 2048}) == 73);
    check(call("nvault_remove", {vault, 2048}) == 1);
    check(call("nvault_get", {vault, 2048}) == 0);
    call("nvault_close", {vault});
#elif defined(CHECK_SOCKETS)
    int pair[2]; check(socketpair(AF_UNIX, SOCK_STREAM, 0, pair) == 0);
    check(call("socket_send", {pair[0], string_at(1024, "hello"), 5}) == 5);
    check(call("socket_is_readable", {pair[1], 1000}) == 1);
    check(call("socket_recv", {pair[1], 2048, 16}) == 5);
    check(strcmp(get_string(&vm, 2048, 0, nullptr), "hello") == 0);
    address(&vm, 4096)[0] = 0; address(&vm, 4096)[1] = 255; address(&vm, 4096)[2] = 17;
    check(call("socket_send2", {pair[0], 4096, 3}) == 3);
    unsigned char binary[3]; check(recv(pair[1], binary, 3, 0) == 3);
    check(binary[0] == 0 && binary[1] == 255 && binary[2] == 17);
    check(call("socket_recv", {pair[1], 2048, 0}) == -1);
    check(call("socket_send2", {pair[0], 4096, -1}) == -1);
    check(call("socket_is_readable", {-1, 1000}) == 0);
    check(call("socket_is_writable", {FD_SETSIZE, 1000}) == 0);
    check(call("socket_close", {pair[1]}) == 1);
    check(call("socket_send", {pair[0], 1024, 5}) == -1); // No SIGPIPE termination.
    check(call("socket_close", {pair[0]}) == 1);
    check(errors == 2); errors = 0;
#elif defined(CHECK_JSON)
    cell value = call("json_parse", {string_at(1024, "{\"n\":42,\"s\":\"Türkçe\"}"), 0, 0}); check(value >= 0);
    check(call("json_object_get_number", {value, string_at(2048, "n"), 0}) == 42);
    call("json_object_get_string", {value, string_at(2048, "s"), 4096, 100, 0});
    check(strcmp(get_string(&vm, 4096, 0, nullptr), "Türkçe") == 0);
    check(call("json_object_set_number", {value, string_at(2048, "n"), 73, 0}) == 1);
    check(call("json_object_get_number", {value, 2048, 0}) == 73);
    *address(&vm, 8192) = value; check(call("json_free", {8192}) == 1);
#elif defined(CHECK_REGEX)
    cell expression = call("regex_compile_ex", {string_at(1024, "^(\\p{L}+)-([0-9]+)$"), 0x00000800 | 0x20000000, 4096, 255, 8192});
    check(expression > 0);
    check(call("regex_match_c", {string_at(2048, "Türkçe-42"), expression, 8192}) == 3);
    check(call("regex_substr", {expression, 1, 4096, 100}) == 1);
    check(strcmp(get_string(&vm, 4096, 0, nullptr), "Türkçe") == 0);
    *address(&vm, 8192) = expression; check(call("regex_free", {8192}) == 1);
    check(call("regex_compile_ex", {string_at(1024, "("), 0, 4096, 255, 8192}) == -1);
#elif defined(CHECK_SQLITE)
    cell tuple = call("SQL_MakeDbTuple", {0, 0, 0, string_at(1024, "roundtrip"), 0}); check(tuple > 0);
    cell db = call("SQL_Connect", {tuple, 8192, 12288, 255}); check(db > 0);
    sql_exec(db, "CREATE TABLE IF NOT EXISTS sample(n INTEGER, s TEXT)");
    sql_exec(db, "DELETE FROM sample");
    sql_exec(db, "INSERT INTO sample VALUES(42,'Türkçe')");
    cell query = call("SQL_PrepareQuery", {db, string_at(4096, "SELECT n,s FROM sample")});
    check(call("SQL_Execute", {query}) == 1);
    check(call("SQL_NumResults", {query}) == 1);
    check(call("SQL_ReadResult", {query, 0}) == 42);
    *address(&vm, 8192) = 100;
    call("SQL_ReadResult", {query, 1, 12288, 8192});
    check(strcmp(get_string(&vm, 12288, 0, nullptr), "Türkçe") == 0);
    check(call("SQL_FreeHandle", {query}) == 1);
    for (int pass = 0; pass < 2; ++pass) {
        expected_data = pass == 0 ? 2 : 0;
        OnPluginsLoaded();
        address(&vm, 8192)[0] = 17; address(&vm, 8192)[1] = -25;
        check(call("SQL_ThreadQuery", {tuple, string_at(2048, "on_query"), string_at(4096, "SELECT n FROM sample"), 8192, expected_data}) == 1);
        OnPluginsUnloading(); check(callbacks == pass + 1);
    }
    OnPluginsUnloaded(); // Frees surviving connection/tuple handles.
#endif
#if defined(CHECK_NVAULT)
    OnPluginsUnloaded();
#elif !defined(CHECK_JSON)
    OnAmxxDetach();
#endif
#if defined(CHECK_SQLITE)
    check(outstanding_forwards == 0);
#endif
    check(errors == 0);
    printf("PASS: production module natives and lifecycle, %d checks, cell32 / host pointers64\n", checks);
    return 0;
}
