#include <amxmodx>
#include <nvault>

public plugin_init()
{
    register_plugin("Installer metadata fixture", "1.0", "Trueng");
    new vault = nvault_open("installer-fixture");
    if (vault != INVALID_HANDLE) nvault_close(vault);
}
