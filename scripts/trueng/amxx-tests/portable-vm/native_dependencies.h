#pragma once

// Include this only in the standalone tests. The production natives.cpp is
// compiled unchanged; these guards isolate its engine/plugin-manager services.
// Actual AMXX VM, native registration, dispatcher, argument stack, get/set-param
// and get/set-array implementations remain the code under test.
#define AMXMODX_H
#define _INCLUDE_DEBUGGER_H_

#include "amx.h"
#include <amxmodx.h>
#include <CPlugin.h>
#include <amtl/am-string.h>
#include <amtl/am-vector.h>
#include <cstddef>
#include <cstdlib>

class Debugger {
public:
    void BeginExec() { std::abort(); }
    void EndExec() { std::abort(); }
    bool ErrorExists() { std::abort(); }
};

extern "C" void LogError(AMX *, int, const char *, ...);
cell *get_amxaddr(AMX *, cell);
char *get_amxstring(AMX *, cell, int, int&);
int set_amxstring(AMX *, cell, const char *, int);
char *format_amxstring(AMX *, cell *, int, int&);
