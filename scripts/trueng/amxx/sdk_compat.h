#pragma once

// The FWGS SDK keeps these legacy plugin conveniences in separate headers.
// Their values match the original AMXX 1.10 SDK and do not alter an ABI type.
#include <stddef.h>
#include <stdint.h>
#include <endian.h>
#ifndef MAX_WEAPONS
#define MAX_WEAPONS 32
#endif
#ifndef MAX_REG_MSGS
#define MAX_REG_MSGS 256
#endif
typedef void *DLHANDLE;
typedef struct model_s model_t;

#define LOCALINFO(key) (g_engfuncs.pfnInfoKeyValue(g_engfuncs.pfnGetInfoKeyBuffer(nullptr), (key)))
#define SET_LOCALINFO(key, value) (g_engfuncs.pfnSetKeyValue(g_engfuncs.pfnGetInfoKeyBuffer(nullptr), (key), (value)))
#define ENTITY_KEYVALUE(entity, key) (g_engfuncs.pfnInfoKeyValue(g_engfuncs.pfnGetInfoKeyBuffer(entity), (key)))
#define ENTITY_SET_KEYVALUE(entity, key, value) (g_engfuncs.pfnSetClientKeyValue(g_engfuncs.pfnIndexOfEdict(entity), g_engfuncs.pfnGetInfoKeyBuffer(entity), (key), (value)))
#ifndef _vsnprintf
#define _vsnprintf vsnprintf
#endif
