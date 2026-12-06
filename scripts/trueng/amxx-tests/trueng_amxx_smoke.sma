#include <amxmodx>
#include <amxmisc>

native trueng_probe_add(left, right);
native trueng_probe_copy(const source[], destination[], maxlen);

new g_ProbeCvar;
new g_PluginId;

public plugin_init()
{
    g_PluginId = register_plugin("Trueng AMXX Smoke", "1.0", "Trueng");
    register_srvcmd("trueng_amxx_test", "RunChecks");
    g_ProbeCvar = register_cvar("trueng_amxx_probe", "0");
    server_print("[Trueng] AMXX smoke plugin initialized; map checks pending.");
    set_task(1.0, "RunChecks");
}

stock Fibonacci(value)
{
    if (value < 2)
        return value;
    return Fibonacci(value - 1) + Fibonacci(value - 2);
}

stock Failure(const step[])
{
    server_print("TRUENG_AMXX_SMOKE FAIL step=%s", step);
    return PLUGIN_HANDLED;
}

public trueng_forward_probe(const text[], &value)
{
    if (!equal(text, "wide-pointer-string"))
        return -1;
    value = 73;
    return 19;
}

public RunChecks()
{
    if (Fibonacci(10) != 55)
        return Failure("interpreter_calls");
    if (trueng_probe_add(20, 22) != 42)
        return Failure("dynamic_native");

    new text[128];
    if (trueng_probe_copy("pointer-safe", text, charsmax(text)) != 12 || !equal(text, "pointer-safe"))
        return Failure("cross_plugin_string");

    new probeForward = CreateOneForward(g_PluginId, "trueng_forward_probe", FP_STRING, FP_VAL_BYREF);
    if (probeForward < 0)
        return Failure("forward_create");
    new result, byref = 5;
    new executed = ExecuteForward(probeForward, result, "wide-pointer-string", byref);
    DestroyForward(probeForward);
    if (!executed || result != 19 || byref != 73)
        return Failure("forward_pointer_transport");

    new Float:value = float(trueng_probe_add(3, 4)) / 2.0;
    if (floatabs(value - 3.5) > 0.001)
        return Failure("float_math");

    if (!g_ProbeCvar)
        return Failure("cvar_handle");
    set_pcvar_num(g_ProbeCvar, 5488);
    if (get_pcvar_num(g_ProbeCvar) != 5488)
        return Failure("cvar_roundtrip");

    new Array:array = ArrayCreate(32);
    ArrayPushString(array, "array-string");
    formatex(text, charsmax(text), "%a", ArrayGetStringHandle(array, 0));
    ArrayDestroy(array);
    if (!equal(text, "array-string"))
        return Failure("array_string_handle");

    new Trie:trie = TrieCreate();
    TrieSetString(trie, "probe", "trie-value");
    TrieGetString(trie, "probe", text, charsmax(text));
    TrieDestroy(trie);
    if (!equal(text, "trie-value"))
        return Failure("trie_handle");

    new directory[256], path[320];
    get_datadir(directory, charsmax(directory));
    formatex(path, charsmax(path), "%s/trueng-smoke.tmp", directory);
    new file = fopen(path, "w");
    if (!file)
        return Failure("file_open_write");
    fputs(file, "file-roundtrip");
    fclose(file);
    file = fopen(path, "r");
    if (!file)
        return Failure("file_open_read");
    fgets(file, text, charsmax(text));
    fclose(file);
    delete_file(path);
    if (!equal(text, "file-roundtrip"))
        return Failure("file_roundtrip");

    new version[48];
    get_cvar_string("amxmodx_version", version, charsmax(version));
    if (!equal(version, "1.10.0.5488"))
        return Failure("core_version");
    server_print("TRUENG_AMXX_SMOKE PASS core=%s cellbits=32 dynamic=ok forward=ok cvar=ok array=ok trie=ok file=ok", version);
    server_cmd("amxx plugins");
    return PLUGIN_HANDLED;
}
