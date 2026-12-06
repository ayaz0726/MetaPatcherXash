#if defined(CHECK_CORE_LAYOUT)
#include "amx.h"
#else
#include "amxxmodule.h"
#endif
#include <cstddef>
#include <cstdio>

int main() {
    const size_t layout[] = {
        sizeof(cell), sizeof(AMX), alignof(AMX),
        offsetof(AMX, base), offsetof(AMX, data), offsetof(AMX, callback),
        offsetof(AMX, debug), offsetof(AMX, cip), offsetof(AMX, flags),
        offsetof(AMX, usertags), offsetof(AMX, userdata), offsetof(AMX, error),
        offsetof(AMX, paramcount), offsetof(AMX, pri), offsetof(AMX, code_size),
        offsetof(AMX, native_bindings), offsetof(AMX, native_binding_count),
        sizeof(AMX_NATIVE_INFO), alignof(AMX_NATIVE_INFO),
        offsetof(AMX_NATIVE_INFO, name), offsetof(AMX_NATIVE_INFO, func),
    };
    for (size_t value : layout) printf("%zu ", value);
    putchar('\n');
}
