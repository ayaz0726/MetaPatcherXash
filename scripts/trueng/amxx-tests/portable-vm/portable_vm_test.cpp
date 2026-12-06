#include "amx.h"
#include "optimizer.h"
#include "natives.h"
#include <amxmodx.h>
#include <CPlugin.h>

#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#include <stdexcept>
#include <string>
#include <vector>

TestCvar test_cvar{0};
TestCvar *amxmodx_perflog = &test_cvar;
TestCvar *amxmodx_debug = &test_cvar;
CPluginMngr g_plugins;
void AMXXLOG_Log(const char *, ...) { std::abort(); }

extern AMX_NATIVE_INFO core_Natives[];
extern AMX_NATIVE_INFO float_Natives[];
extern std::string test_native_error;

static int checks;
static void require(bool ok, const char *what)
{
    if (!ok)
        throw std::runtime_error(what);
    ++checks;
}

static cell AMX_NATIVE_CALL host_value(AMX *, cell *params)
{
    return params[1] * 3 + 1;
}

static cell AMX_NATIVE_CALL clone_value(AMX *, cell *params)
{
    return params[1] * 5 + 2;
}

static cell AMX_NATIVE_CALL host_string(AMX *amx, cell *params)
{
    cell *text = nullptr;
    require(amx_GetAddr(amx, params[1], &text) == AMX_ERR_NONE,
            "native receives a valid data-relative string address");
    char decoded[32];
    require(amx_GetString(decoded, text, 0, sizeof(decoded)) == AMX_ERR_NONE,
            "native reads unpacked 32-bit Pawn string");
    require(std::strcmp(decoded, "ordinary 32-bit Pawn") == 0,
            "string contents survive native boundary");
    text[0] = 'O';
    return std::strlen(decoded);
}

static cell AMX_NATIVE_CALL host_error(AMX *amx, cell *)
{
    amx_RaiseError(amx, AMX_ERR_NATIVE);
    return 0;
}

static cell AMX_NATIVE_CALL host_sleep(AMX *amx, cell *)
{
    amx_RaiseError(amx, AMX_ERR_SLEEP);
    return 35;
}

static AMX_NATIVE_INFO natives[] = {
    {"host_value", host_value},
    {"host_string", host_string},
    {"host_error", host_error},
    {"host_sleep", host_sleep},
    {nullptr, nullptr},
};

class Vm {
public:
    AMX amx{};
    std::vector<unsigned char> image;

    explicit Vm(const std::vector<unsigned char>& original, bool optimize, bool bind = true)
        : image(original)
    {
        require(image.size() >= sizeof(AMX_HEADER), "AMX header exists");
        const auto header = *reinterpret_cast<const AMX_HEADER *>(image.data());
        require(header.magic == AMX_MAGIC, "normal 32-bit AMX magic");
        require(header.stp > 0, "AMX memory size is positive");
        image.resize(static_cast<size_t>(header.stp) > image.size()
                     ? static_cast<size_t>(header.stp) : image.size());
        require(reinterpret_cast<uintptr_t>(image.data()) > UINT32_MAX,
                "AMX image really resides above 4 GiB");
        g_opt_level = optimize ? 7 : 0;
        if (optimize)
            SetupOptimizer(&amx);
        require(amx_Init(&amx, image.data()) == AMX_ERR_NONE,
                "real compiler image initializes on host64");
        require(amx.sysreq_d == 0, "portable VM does not encode native pointers");
        if (bind) {
            amx_Register(&amx, core_Natives, -1);
            amx_Register(&amx, float_Natives, -1);
            require(amx_Register(&amx, natives, -1) == AMX_ERR_NONE,
                    "all real native implementations register");
        }
    }

    ~Vm()
    {
        delete static_cast<optimizer_s *>(amx.usertags[UT_OPTIMIZER]);
        amx_Cleanup(&amx);
    }
};

static int public_index(AMX *amx, const char *name)
{
    int index = -1;
    require(amx_FindPublic(amx, name, &index) == AMX_ERR_NONE,
            "compiled public function exists");
    return index;
}

static cell run(AMX *amx, const char *name)
{
    cell result = 0;
    require(amx_Exec(amx, &result, public_index(amx, name)) == AMX_ERR_NONE,
            name);
    return result;
}

static cell run_arg(AMX *amx, const char *name, cell arg)
{
    require(amx_Push(amx, arg) == AMX_ERR_NONE, "push a 32-bit parameter");
    return run(amx, name);
}

static cell run_args(AMX *amx, const char *name, cell a, cell b)
{
    require(amx_Push(amx, b) == AMX_ERR_NONE, "push second parameter");
    require(amx_Push(amx, a) == AMX_ERR_NONE, "push first parameter");
    return run(amx, name);
}

static void test_vm(const std::vector<unsigned char>& original, bool optimize)
{
    Vm vm(original, optimize);
    require(run(&vm.amx, "compiler_cell_limits") == 1,
            "host compiler emits Pawn32 cellbits/cellmax/cellmin, independent of host long width");
    require(run_arg(&vm.amx, "control_flow", 11) == 752,
            "recursion, branches, loops and switch table");
    require(run_arg(&vm.amx, "native_call", 13) == 40,
            "full-width host native dispatch");
    require(run(&vm.amx, "string_reference") == 1,
            "native mutates Pawn string by reference");
    require(run_arg(&vm.amx, "float_math", 7) == 601,
            "float operations with and without opcode optimization");
    require(run(&vm.amx, "core_api") == 1,
            "real core natives execute");
    require(run_arg(&vm.amx, "arithmetic_edges", INT32_MAX) == 1,
            "cell overflow wraps consistently without C signed-overflow UB");
    require(run_args(&vm.amx, "divide", -7, 3) == -3,
            "signed division rounds down");
    require(run_args(&vm.amx, "modulus", -7, 3) == 2,
            "signed modulus follows divisor sign");
    require(run_args(&vm.amx, "divide", 7, -3) == -3,
            "signed division with a negative divisor");
    require(run_args(&vm.amx, "modulus", 7, -3) == -2,
            "negative-divisor modulus");
    require(run_args(&vm.amx, "divide", INT32_MIN, 3) == -715827883,
            "large negative floor division avoids overflow");
    require(run_args(&vm.amx, "modulus", INT32_MAX - 1, INT32_MAX) == INT32_MAX - 1,
            "large positive modulus avoids intermediate overflow");
    require(run(&vm.amx, "increment_global") == 1,
            "mutable global data");

    cell result = 0;
    require(amx_Exec(&vm.amx, &result, public_index(&vm.amx, "raise_error")) == AMX_ERR_NATIVE,
            "native errors propagate instead of appearing successful");
    auto *header = reinterpret_cast<AMX_HEADER *>(vm.amx.base);
    require(vm.amx.cip > 0 && vm.amx.cip < header->dat - header->cod,
            "saved error CIP is a code offset, never a truncated host address");
    require(run_arg(&vm.amx, "native_call", 4) == 13,
            "VM can execute again after an error");

    amx_Push(&vm.amx, -1);
    amx_Push(&vm.amx, INT32_MIN);
    require(amx_Exec(&vm.amx, &result, public_index(&vm.amx, "divide")) == AMX_ERR_DOMAIN,
            "unrepresentable signed quotient raises an explicit VM error");

    require(amx_Exec(&vm.amx, &result, public_index(&vm.amx, "sleep_then_continue")) == AMX_ERR_SLEEP,
            "native sleep suspends VM");
    require(amx_Exec(&vm.amx, &result, AMX_EXEC_CONT) == AMX_ERR_NONE && result == 42,
            "continuation restores code-relative state");

    AMX clone{};
    std::vector<unsigned char> clone_data(header->stp - header->dat);
    require(amx_Clone(&clone, &vm.amx, clone_data.data()) == AMX_ERR_NONE,
            "clone copies host-native bindings independently");
    AMX_NATIVE_INFO replacement[] = {{"host_value", clone_value}, {nullptr, nullptr}};
    require(amx_Reregister(&clone, replacement, -1) == 1,
            "reregister replaces one clone native");
    require(run_arg(&clone, "native_call", 13) == 67,
            "clone dispatches its new high-address callback");
    require(run_arg(&vm.amx, "native_call", 13) == 40,
            "shared file stubs do not overwrite original native binding");
    require(run(&clone, "increment_global") == 2,
            "clone copies current data values");
    require(run(&vm.amx, "increment_global") == 2,
            "clone data changes do not overwrite original data");
    require(amx_Cleanup(&clone) == AMX_ERR_NONE, "clone native table cleanup");
    require(run_arg(&vm.amx, "native_call", 8) == 25,
            "clone cleanup leaves original bindings live");

    cell params[] = {0};
    require(amx_Callback(&vm.amx, -1, &result, params) == AMX_ERR_INDEX,
            "negative native index rejected");
    require(amx_Callback(&vm.amx, vm.amx.native_binding_count, &result, params) == AMX_ERR_INDEX,
            "out-of-range native index rejected");
}

static void test_rejection_and_bindings(const std::vector<unsigned char>& original)
{
    Vm vm(original, false, false);
    cell result = 0;
    cell params[] = {sizeof(cell), 13};
    int native_index = -1;
    require(amx_FindNative(&vm.amx, "host_value", &native_index) == AMX_ERR_NONE,
            "unbound native still has a normal file-format index");
    require(amx_Callback(&vm.amx, native_index, &result, params) == AMX_ERR_NOTFOUND,
            "unbound callback returns NOTFOUND without dereferencing null");
    require(amx_Exec(&vm.amx, &result, public_index(&vm.amx, "native_call")) == AMX_ERR_NOTFOUND,
            "execution rejects unresolved native imports");
    require(amx_RegisterToAny(&vm.amx, nullptr) == AMX_ERR_PARAMS,
            "null fallback is not reported as successful registration");

    auto *header = reinterpret_cast<AMX_HEADER *>(vm.amx.base);
    AMX clone{};
    std::vector<unsigned char> data(header->stp - header->dat);
    require(amx_Clone(&clone, &vm.amx, data.data()) == AMX_ERR_NONE,
            "an unbound image can be cloned");
    require(amx_RegisterToAny(&clone, host_value) == AMX_ERR_NONE,
            "clone fallback stores a full-width host function");
    require(run_arg(&clone, "native_call", 13) == 40,
            "generic native binding works on a clone");
    require(amx_Register(&vm.amx, nullptr, -1) == AMX_ERR_NOTFOUND,
            "clone's shared stub markers never satisfy original imports");
    require(amx_Callback(&vm.amx, native_index, &result, params) == AMX_ERR_NOTFOUND,
            "original unbound callback stays unbound");
    amx_Cleanup(&clone);

    // SYSREQ.D is an internal pointer-encoded instruction, not normal compiler
    // output. A legacy/prepatched image must fail instead of truncating a host
    // pointer. Replace the initial HALT instruction in a fresh compiler image.
    std::vector<unsigned char> invalid(vm.image);
    auto *bad_header = reinterpret_cast<AMX_HEADER *>(invalid.data());
    // vm.image is already expanded by the real loader, if it was compact.
    bad_header->flags &= ~AMX_FLAG_COMPACT;
    bad_header->size = bad_header->hea;
    *reinterpret_cast<cell *>(invalid.data() + bad_header->cod) = 135; // OP_SYSREQ_D
    AMX rejected{};
    require(amx_Init(&rejected, invalid.data()) == AMX_ERR_INVINSTR,
            "legacy pointer-encoded bytecode is rejected at initialization");
    require(rejected.native_bindings == nullptr && rejected.native_binding_count == 0,
            "failed initialization releases its native binding allocation");
    amx_Cleanup(&rejected);
}

static void test_dynamic_natives(const std::vector<unsigned char>& provider_image,
                                 const std::vector<unsigned char>& consumer_image)
{
    Vm provider(provider_image, false, false);
    Vm consumer(consumer_image, false, false);
    g_plugins.add(&provider.amx, 0);
    g_plugins.add(&consumer.amx, 1);
    amx_Register(&provider.amx, g_NativeNatives, -1);
    amx_Register(&provider.amx, float_Natives, -1);
    amx_Register(&consumer.amx, float_Natives, -1);
    // Match the real load_amxscript preinitialization window: the provider's
    // own dynamic import is not bound until plugin_natives registers it.
    provider.amx.flags |= AMX_FLAG_PRENIT;
    require(run(&provider.amx, "plugin_natives") == 13,
            "actual register_native creates six style-0 and seven style-1 registrations");
    provider.amx.flags &= ~AMX_FLAG_PRENIT;

    AMX_NATIVE_INFO *registered = BuildNativeTable();
    require(registered != nullptr, "actual BuildNativeTable exposes registered natives");
    require(reinterpret_cast<uintptr_t>(registered[0].func) > UINT32_MAX,
            "real portable dynamic dispatcher resides above 4 GiB");
    require(amx_Register(&provider.amx, registered, -1) == AMX_ERR_NONE,
            "provider can import its own native for nested calls");
    require(amx_Register(&consumer.amx, registered, -1) == AMX_ERR_NONE,
            "consumer imports the actual registered dynamic table");
    delete [] registered;
    require(run(&consumer.amx, "dynamic_calls") == 42,
            "actual style-0 dispatcher handles strings, refs, arrays, recursion and 16 arguments");
    require(run(&consumer.amx, "style1_values") == 42,
            "actual style-1 dispatcher handles scalar limits, float return, mixed-style recursion, 16 and zero arguments");

    cell result = 0;
    require(amx_Exec(&provider.amx, &result, public_index(&provider.amx, "reject_unknown_style")) == AMX_ERR_NATIVE,
            "actual registration rejects undefined style values");
    require(test_native_error.find("0 or 1") != std::string::npos,
            "invalid-style rejection identifies accepted values");
    const int refIndex = public_index(&consumer.amx, "style1_reference_supported");
    const int refErr = amx_Exec(&consumer.amx, &result, refIndex);
    std::fprintf(stderr, "REF_DIAGNOSTIC amx_error=%d result=%d native_error=%s\n", refErr,
                 result, test_native_error.c_str());
    require(refErr == AMX_ERR_NONE && result == 42,
            "style-1 param_convert preserves references, copy-back and string contents");
    require(run(&consumer.amx, "style1_values") == 42,
            "style-1 calls still work after a rejected reference call");
    require(amx_Exec(&provider.amx, &result, public_index(&provider.amx, "reject_convert")) == AMX_ERR_NATIVE,
            "actual param_convert explicitly fails");
    require(test_native_error.find("param_convert") != std::string::npos,
            "param_convert rejection identifies unsupported operation");

    ClearPluginLibraries();
    require(BuildNativeTable() == nullptr, "actual dynamic native registry clears");
    require(amx_Exec(&consumer.amx, &result, public_index(&consumer.amx, "missing_after_cleanup")) == AMX_ERR_NATIVE,
            "a stale dynamic binding reports an error after registry cleanup");
    require(test_native_error.find("no longer registered") != std::string::npos,
            "stale dynamic binding identifies its lifetime failure");
    g_plugins.clear();
}

static std::vector<unsigned char> read_image(const char *path)
{
    std::ifstream file(path, std::ios::binary);
    require(file.good(), "compiled plugin can be read");
    return {(std::istreambuf_iterator<char>(file)), {}};
}

int main(int argc, char **argv)
{
    static_assert(sizeof(cell) == 4, "Pawn bytecode must remain 32-bit");
    static_assert(sizeof(void *) == 8, "test must run on a real 64-bit host");
    static_assert(AMX_PORTABLE_C, "test must exercise portable C interpreter");
    try {
        require(argc == 4, "usage: portable-vm-test vm.amx provider.amx consumer.amx");
        require(reinterpret_cast<uintptr_t>(host_value) > UINT32_MAX,
                "native callback really resides above 4 GiB");
        auto original = read_image(argv[1]);
        test_vm(original, false);
        test_vm(original, true);
        test_rejection_and_bindings(original);
        test_dynamic_natives(read_image(argv[2]), read_image(argv[3]));
        std::printf("PASS: %d checks; host64, Pawn32, optimizer off/on, actual style-0/style-1 dispatcher.\n", checks);
        return 0;
    } catch (const std::exception& error) {
        std::fprintf(stderr, "FAIL: %s\n", error.what());
        return 1;
    }
}
