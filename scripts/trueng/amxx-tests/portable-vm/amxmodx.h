#pragma once

// The VM is compiled from the real AMXX source. Its optional performance-log
// wrapper is the only engine dependency; these declarations disable that wrapper
// in the standalone host executable. No interpreter or native API is replaced.
struct TestCvar {
    float value;
};
extern TestCvar *amxmodx_perflog;
extern TestCvar *amxmodx_debug;
void AMXXLOG_Log(const char *, ...);
