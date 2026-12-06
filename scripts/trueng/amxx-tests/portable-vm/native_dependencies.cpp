#include "native_dependencies.h"
#include "libraries.h"
#include "format.h"

#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <stdexcept>
#include <string>

std::string test_native_error;

// Match the error-state effect of modules.cpp::LogError. The test records text
// instead of calling the game console/error forward/debugger services.
extern "C" void LogError(AMX *amx, int error, const char *format, ...)
{
    amx->error = error;
    char text[1024]{};
    if (format) {
        va_list args;
        va_start(args, format);
        std::vsnprintf(text, sizeof(text), format, args);
        va_end(args);
    }
    test_native_error = text;
    std::fprintf(stderr, "NATIVE_ERROR_DIAGNOSTIC code=%d message=%s\n", error, text);
}

cell *get_amxaddr(AMX *amx, cell offset)
{
    cell *address = nullptr;
    if (amx_GetAddr(amx, offset, &address) != AMX_ERR_NONE)
        throw std::runtime_error("native test requested invalid Pawn address");
    return address;
}

char *get_amxstring(AMX *amx, cell offset, int id, int& length)
{
    static char buffers[4][3072];
    if (id < 0 || id >= 4)
        throw std::runtime_error("native test requested invalid string buffer");
    amx_GetString(buffers[id], get_amxaddr(amx, offset), 0, sizeof(buffers[id]));
    length = std::strlen(buffers[id]);
    return buffers[id];
}

int set_amxstring(AMX *amx, cell offset, const char *source, int max)
{
    const int length = std::min<int>(std::strlen(source), max);
    amx_SetString(get_amxaddr(amx, offset), source, 0, 0, length + 1);
    return length;
}

char *format_amxstring(AMX *amx, cell *params, int first, int& length)
{
    // Tests use a literal error message only. Never silently fake formatting.
    if (params[0] / sizeof(cell) != static_cast<size_t>(first))
        throw std::runtime_error("formatting is outside the standalone VM test");
    return get_amxstring(amx, params[first], 0, length);
}

bool AddLibrary(const char *, LibType, LibSource, void *)
{
    throw std::runtime_error("library registration is outside the VM test");
}

size_t ClearLibraries(LibSource)
{
    // No library metadata is registered by these fixtures.
    return 0;
}

template <typename D, typename S>
size_t atcprintf(D *, size_t, const S *, AMX *, cell *, int *)
{
    throw std::runtime_error("vdformat is outside the standalone VM test");
}
template size_t atcprintf<cell, cell>(cell *, size_t, const cell *, AMX *, cell *, int *);
