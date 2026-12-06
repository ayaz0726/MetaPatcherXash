// SPDX-License-Identifier: GPL-2.0-or-later
// Compile inside ReGameDLL so its player layout and enum values stay authoritative.
#include "precompiled.h"

// -1: invalid player; 0: still joining; 1: ready for an AMXX menu.
extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_PrepareMenu_v1(edict_t *entity)
{
    if (!entity || entity->free || !entity->pvPrivateData)
        return -1;

    CBaseEntity *base = CBaseEntity::Instance(entity);
    if (!base || !base->pev || !base->IsPlayer())
        return -1;

    CBasePlayer *player = static_cast<CBasePlayer *>(base);
    if (player->m_iJoiningState != JOINED)
        return 0;

    player->m_iMenu = Menu_OFF;
    return 1;
}
