#include <amxmodx>

public plugin_natives()
{
    register_native("trueng_probe_add", "NativeAdd", 0);
    register_native("trueng_probe_copy", "NativeCopy", 0);
}

public plugin_init()
{
    register_plugin("Trueng Native Provider", "1.0", "Trueng");
}

public NativeAdd(caller, count)
{
    return get_param(1) + get_param(2);
}

public NativeCopy(caller, count)
{
    new value[128];
    get_string(1, value, charsmax(value));
    return set_string(2, value, get_param(3));
}
