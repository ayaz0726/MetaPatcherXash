#pragma once

#include "amx.h"
#include <array>

enum TestPluginStatus { ps_running, ps_paused };

class CPluginMngr {
public:
    class CPlugin {
    public:
        AMX *amx = nullptr;
        int id = -1;
        bool paused = false;
        bool isDebug() const { return false; }
        AMX *getAMX() const { return amx; }
        const char *getName() const { return "standalone VM fixture"; }
        int getId() const { return id; }
        bool isExecutable(int index) const { return !paused && index >= 0; }
        void setStatus(TestPluginStatus value) { paused = value == ps_paused; }
    };
    CPlugin *findPluginFast(AMX *amx)
    {
        for (auto& plugin : plugins_)
            if (plugin.amx == amx)
                return &plugin;
        return nullptr;
    }
    void add(AMX *amx, int id) { plugins_.at(id) = {amx, id, false}; }
    void clear() { plugins_ = {}; }
private:
    std::array<CPlugin, 8> plugins_{};
};
extern CPluginMngr g_plugins;
