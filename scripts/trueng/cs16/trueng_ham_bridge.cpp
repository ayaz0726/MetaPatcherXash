// SPDX-License-Identifier: GPL-2.0-or-later
// Actual ReGameDLL virtual members are the source of Android Ham slot numbers.
#include "precompiled.h"
#include <cstddef>
#include <cstring>
#include <limits>

namespace
{
template <typename Member>
int VirtualSlot(Member member)
{
    struct Representation { std::ptrdiff_t pointer; std::ptrdiff_t adjustment; } value{};
    static_assert(sizeof(member) == sizeof(value), "Unsupported C++ member-function ABI");
    std::memcpy(&value, &member, sizeof(value));
#if defined(__arm__) || defined(__aarch64__)
    // NDK ARM C++ ABI: the virtual bit is in adjustment, not pointer.
    // Verified with NDK29 member-pointer LLVM IR for ARM32 and ARM64.
    if ((value.adjustment & 1) == 0 || (value.adjustment >> 1) != 0) return -1;
    const std::ptrdiff_t bytes = value.pointer;
#else
    // NDK x86 Itanium representation: pointer is virtual byte offset + 1.
    if ((value.pointer & 1) == 0 || value.adjustment != 0) return -1;
    const std::ptrdiff_t bytes = value.pointer - 1;
#endif
    if (bytes < 0 || bytes % sizeof(void *) != 0 || bytes / sizeof(void *) > std::numeric_limits<int>::max())
        return -1;
    return static_cast<int>(bytes / sizeof(void *));
}

template <typename Result, typename Class, typename... Args>
int CheckedSlot(Result (Class::*member)(Args...), CBaseEntity *entity)
{
    if (entity && !dynamic_cast<Class *>(entity)) return -1;
    return VirtualSlot(member);
}

}

extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_EntityLayout_v1(std::size_t *pevOffset, std::size_t *vptrOffset)
{
    if (!pevOffset || !vptrOffset) return 0;
    *pevOffset = offsetof(CBaseEntity, pev);
    // CBaseEntity is the primary dynamic base in these single-inheritance CS classes.
    *vptrOffset = 0;
    return 1;
}

static int HamSlot(const char *name, CBaseEntity *entity)
{
    if (!name) return -1;
    if (!strcmp(name, "spawn")) return CheckedSlot(&CBaseEntity::Spawn, entity);
    if (!strcmp(name, "precache")) return CheckedSlot(&CBaseEntity::Precache, entity);
    if (!strcmp(name, "keyvalue")) return CheckedSlot(&CBaseEntity::KeyValue, entity);
    if (!strcmp(name, "objectcaps")) return CheckedSlot(&CBaseEntity::ObjectCaps, entity);
    if (!strcmp(name, "activate")) return CheckedSlot(&CBaseEntity::Activate, entity);
    if (!strcmp(name, "setobjectcollisionbox")) return CheckedSlot(&CBaseEntity::SetObjectCollisionBox, entity);
    if (!strcmp(name, "classify")) return CheckedSlot(&CBaseEntity::Classify, entity);
    if (!strcmp(name, "deathnotice")) return CheckedSlot(&CBaseEntity::DeathNotice, entity);
    if (!strcmp(name, "traceattack")) return CheckedSlot(&CBaseEntity::TraceAttack, entity);
    if (!strcmp(name, "takedamage")) return CheckedSlot(&CBaseEntity::TakeDamage, entity);
    if (!strcmp(name, "takehealth")) return CheckedSlot(&CBaseEntity::TakeHealth, entity);
    if (!strcmp(name, "killed")) return CheckedSlot(&CBaseEntity::Killed, entity);
    if (!strcmp(name, "bloodcolor")) return CheckedSlot(&CBaseEntity::BloodColor, entity);
    if (!strcmp(name, "tracebleed")) return CheckedSlot(&CBaseEntity::TraceBleed, entity);
    if (!strcmp(name, "istriggered")) return CheckedSlot(&CBaseEntity::IsTriggered, entity);
    if (!strcmp(name, "mymonsterpointer")) return CheckedSlot(&CBaseEntity::MyMonsterPointer, entity);
    if (!strcmp(name, "mysquadmonsterpointer")) return CheckedSlot(&CBaseEntity::MySquadMonsterPointer, entity);
    if (!strcmp(name, "gettogglestate")) return CheckedSlot(&CBaseEntity::GetToggleState, entity);
    if (!strcmp(name, "addpoints")) return CheckedSlot(&CBaseEntity::AddPoints, entity);
    if (!strcmp(name, "addpointstoteam")) return CheckedSlot(&CBaseEntity::AddPointsToTeam, entity);
    if (!strcmp(name, "addplayeritem")) return CheckedSlot(&CBaseEntity::AddPlayerItem, entity);
    if (!strcmp(name, "removeplayeritem")) return CheckedSlot(&CBaseEntity::RemovePlayerItem, entity);
    if (!strcmp(name, "giveammo")) return CheckedSlot(&CBaseEntity::GiveAmmo, entity);
    if (!strcmp(name, "getdelay")) return CheckedSlot(&CBaseEntity::GetDelay, entity);
    if (!strcmp(name, "ismoving")) return CheckedSlot(&CBaseEntity::IsMoving, entity);
    if (!strcmp(name, "overridereset")) return CheckedSlot(&CBaseEntity::OverrideReset, entity);
    if (!strcmp(name, "damagedecal")) return CheckedSlot(&CBaseEntity::DamageDecal, entity);
    if (!strcmp(name, "settogglestate")) return CheckedSlot(&CBaseEntity::SetToggleState, entity);
#ifndef REGAMEDLL_API
    if (!strcmp(name, "startsneaking")) return CheckedSlot(&CBaseEntity::StartSneaking, entity);
    if (!strcmp(name, "stopsneaking")) return CheckedSlot(&CBaseEntity::StopSneaking, entity);
#endif
    if (!strcmp(name, "oncontrols")) return CheckedSlot(&CBaseEntity::OnControls, entity);
    if (!strcmp(name, "issneaking")) return CheckedSlot(&CBaseEntity::IsSneaking, entity);
    if (!strcmp(name, "isalive")) return CheckedSlot(&CBaseEntity::IsAlive, entity);
    if (!strcmp(name, "isbspmodel")) return CheckedSlot(&CBaseEntity::IsBSPModel, entity);
    if (!strcmp(name, "reflectgauss")) return CheckedSlot(&CBaseEntity::ReflectGauss, entity);
    if (!strcmp(name, "hastarget")) return CheckedSlot(&CBaseEntity::HasTarget, entity);
    if (!strcmp(name, "isinworld")) return CheckedSlot(&CBaseEntity::IsInWorld, entity);
    if (!strcmp(name, "isplayer")) return CheckedSlot(&CBaseEntity::IsPlayer, entity);
    if (!strcmp(name, "isnetclient")) return CheckedSlot(&CBaseEntity::IsNetClient, entity);
    if (!strcmp(name, "teamid")) return CheckedSlot(&CBaseEntity::TeamID, entity);
    if (!strcmp(name, "getnexttarget")) return CheckedSlot(&CBaseEntity::GetNextTarget, entity);
    if (!strcmp(name, "think")) return CheckedSlot(&CBaseEntity::Think, entity);
    if (!strcmp(name, "touch")) return CheckedSlot(&CBaseEntity::Touch, entity);
    if (!strcmp(name, "use")) return CheckedSlot(&CBaseEntity::Use, entity);
    if (!strcmp(name, "blocked")) return CheckedSlot(&CBaseEntity::Blocked, entity);
    if (!strcmp(name, "respawn")) return CheckedSlot(&CBaseEntity::Respawn, entity);
    if (!strcmp(name, "updateowner")) return CheckedSlot(&CBaseEntity::UpdateOwner, entity);
    if (!strcmp(name, "fbecomeprone")) return CheckedSlot(&CBaseEntity::FBecomeProne, entity);
    if (!strcmp(name, "center")) return CheckedSlot(&CBaseEntity::Center, entity);
    if (!strcmp(name, "eyeposition")) return CheckedSlot(&CBaseEntity::EyePosition, entity);
    if (!strcmp(name, "earposition")) return CheckedSlot(&CBaseEntity::EarPosition, entity);
    if (!strcmp(name, "bodytarget")) return CheckedSlot(&CBaseEntity::BodyTarget, entity);
    if (!strcmp(name, "illumination")) return CheckedSlot(&CBaseEntity::Illumination, entity);
    if (!strcmp(name, "fvisible")) return CheckedSlot(static_cast<BOOL (CBaseEntity::*)(CBaseEntity *)>(&CBaseEntity::FVisible), entity);
    if (!strcmp(name, "fvecvisible")) return CheckedSlot(static_cast<BOOL (CBaseEntity::*)(const Vector &)>(&CBaseEntity::FVisible), entity);
    if (!strcmp(name, "changeyaw")) return CheckedSlot(&CBaseMonster::ChangeYaw, entity);
    if (!strcmp(name, "hashumangibs")) return CheckedSlot(&CBaseMonster::HasHumanGibs, entity);
    if (!strcmp(name, "hasaliengibs")) return CheckedSlot(&CBaseMonster::HasAlienGibs, entity);
    if (!strcmp(name, "fademonster")) return CheckedSlot(&CBaseMonster::FadeMonster, entity);
    if (!strcmp(name, "gibmonster")) return CheckedSlot(&CBaseMonster::GibMonster, entity);
    if (!strcmp(name, "getdeathactivity")) return CheckedSlot(&CBaseMonster::GetDeathActivity, entity);
    if (!strcmp(name, "becomedead")) return CheckedSlot(&CBaseMonster::BecomeDead, entity);
    if (!strcmp(name, "irelationship")) return CheckedSlot(&CBaseMonster::IRelationship, entity);
    if (!strcmp(name, "painsound")) return CheckedSlot(&CBaseMonster::PainSound, entity);
    if (!strcmp(name, "reportaistate")) return CheckedSlot(&CBaseMonster::ReportAIState, entity);
    if (!strcmp(name, "monsterinitdead")) return CheckedSlot(&CBaseMonster::MonsterInitDead, entity);
    if (!strcmp(name, "look")) return CheckedSlot(&CBaseMonster::Look, entity);
    if (!strcmp(name, "bestvisibleenemy")) return CheckedSlot(&CBaseMonster::BestVisibleEnemy, entity);
    if (!strcmp(name, "finviewcone")) return CheckedSlot(static_cast<BOOL (CBaseMonster::*)(CBaseEntity *)>(&CBaseMonster::FInViewCone), entity);
    if (!strcmp(name, "fvecinviewcone")) return CheckedSlot(static_cast<BOOL (CBaseMonster::*)(const Vector *)>(&CBaseMonster::FInViewCone), entity);
    if (!strcmp(name, "player_jump")) return CheckedSlot(&CBasePlayer::Jump, entity);
    if (!strcmp(name, "player_duck")) return CheckedSlot(&CBasePlayer::Duck, entity);
    if (!strcmp(name, "player_prethink")) return CheckedSlot(&CBasePlayer::PreThink, entity);
    if (!strcmp(name, "player_postthink")) return CheckedSlot(&CBasePlayer::PostThink, entity);
    if (!strcmp(name, "player_getgunposition")) return CheckedSlot(&CBasePlayer::GetGunPosition, entity);
    if (!strcmp(name, "player_shouldfadeondeath")) return CheckedSlot(&CBasePlayer::ShouldFadeOnDeath, entity);
    if (!strcmp(name, "player_impulsecommands")) return CheckedSlot(&CBasePlayer::ImpulseCommands, entity);
    if (!strcmp(name, "player_updateclientdata")) return CheckedSlot(&CBasePlayer::UpdateClientData, entity);
    if (!strcmp(name, "item_addtoplayer")) return CheckedSlot(&CBasePlayerItem::AddToPlayer, entity);
    if (!strcmp(name, "item_addduplicate")) return CheckedSlot(&CBasePlayerItem::AddDuplicate, entity);
    if (!strcmp(name, "item_getiteminfo")) return CheckedSlot(&CBasePlayerItem::GetItemInfo, entity);
    if (!strcmp(name, "item_candeploy")) return CheckedSlot(&CBasePlayerItem::CanDeploy, entity);
    if (!strcmp(name, "item_deploy")) return CheckedSlot(&CBasePlayerItem::Deploy, entity);
    if (!strcmp(name, "item_canholster")) return CheckedSlot(&CBasePlayerItem::CanHolster, entity);
    if (!strcmp(name, "item_holster")) return CheckedSlot(&CBasePlayerItem::Holster, entity);
    if (!strcmp(name, "item_updateiteminfo")) return CheckedSlot(&CBasePlayerItem::UpdateItemInfo, entity);
    if (!strcmp(name, "item_preframe")) return CheckedSlot(&CBasePlayerItem::ItemPreFrame, entity);
    if (!strcmp(name, "item_postframe")) return CheckedSlot(&CBasePlayerItem::ItemPostFrame, entity);
    if (!strcmp(name, "item_drop")) return CheckedSlot(&CBasePlayerItem::Drop, entity);
    if (!strcmp(name, "item_kill")) return CheckedSlot(&CBasePlayerItem::Kill, entity);
    if (!strcmp(name, "item_attachtoplayer")) return CheckedSlot(&CBasePlayerItem::AttachToPlayer, entity);
    if (!strcmp(name, "item_primaryammoindex")) return CheckedSlot(&CBasePlayerItem::PrimaryAmmoIndex, entity);
    if (!strcmp(name, "item_secondaryammoindex")) return CheckedSlot(&CBasePlayerItem::SecondaryAmmoIndex, entity);
    if (!strcmp(name, "item_updateclientdata")) return CheckedSlot(&CBasePlayerItem::UpdateClientData, entity);
    if (!strcmp(name, "item_getweaponptr")) return CheckedSlot(&CBasePlayerItem::GetWeaponPtr, entity);
    if (!strcmp(name, "item_itemslot")) return CheckedSlot(&CBasePlayerItem::iItemSlot, entity);
    if (!strcmp(name, "weapon_extractammo")) return CheckedSlot(&CBasePlayerWeapon::ExtractAmmo, entity);
    if (!strcmp(name, "weapon_extractclipammo")) return CheckedSlot(&CBasePlayerWeapon::ExtractClipAmmo, entity);
    if (!strcmp(name, "weapon_addweapon")) return CheckedSlot(&CBasePlayerWeapon::AddWeapon, entity);
    if (!strcmp(name, "weapon_playemptysound")) return CheckedSlot(&CBasePlayerWeapon::PlayEmptySound, entity);
    if (!strcmp(name, "weapon_resetemptysound")) return CheckedSlot(&CBasePlayerWeapon::ResetEmptySound, entity);
    if (!strcmp(name, "weapon_isusable")) return CheckedSlot(&CBasePlayerWeapon::IsUseable, entity);
    if (!strcmp(name, "weapon_primaryattack")) return CheckedSlot(&CBasePlayerWeapon::PrimaryAttack, entity);
    if (!strcmp(name, "weapon_secondaryattack")) return CheckedSlot(&CBasePlayerWeapon::SecondaryAttack, entity);
    if (!strcmp(name, "weapon_reload")) return CheckedSlot(&CBasePlayerWeapon::Reload, entity);
    if (!strcmp(name, "weapon_weaponidle")) return CheckedSlot(&CBasePlayerWeapon::WeaponIdle, entity);
    if (!strcmp(name, "weapon_retireweapon")) return CheckedSlot(&CBasePlayerWeapon::RetireWeapon, entity);
    if (!strcmp(name, "weapon_shouldweaponidle")) return CheckedSlot(&CBasePlayerWeapon::ShouldWeaponIdle, entity);
    if (!strcmp(name, "weapon_usedecrement")) return CheckedSlot(&CBasePlayerWeapon::UseDecrement, entity);
    if (!strcmp(name, "cstrike_restart")) return CheckedSlot(&CBaseEntity::Restart, entity);
    if (!strcmp(name, "cstrike_roundrespawn")) return CheckedSlot(&CBasePlayer::RoundRespawn, entity);
    if (!strcmp(name, "cstrike_item_candrop")) return CheckedSlot(&CBasePlayerItem::CanDrop, entity);
    if (!strcmp(name, "cstrike_item_isweapon")) return CheckedSlot(&CBasePlayerItem::IsWeapon, entity);
    if (!strcmp(name, "cstrike_item_getmaxspeed")) return CheckedSlot(&CBasePlayerItem::GetMaxSpeed, entity);
    if (!strcmp(name, "cstrike_weapon_sendweaponanim")) return CheckedSlot(&CBasePlayerWeapon::SendWeaponAnim, entity);
    if (!strcmp(name, "cstrike_player_resetmaxspeed")) return CheckedSlot(&CBasePlayer::ResetMaxSpeed, entity);
    if (!strcmp(name, "cstrike_player_isbot")) return CheckedSlot(&CBasePlayer::IsBot, entity);
    if (!strcmp(name, "cstrike_player_getautoaimvector")) return CheckedSlot(&CBasePlayer::GetAutoaimVector, entity);
    if (!strcmp(name, "cstrike_player_blind")) return CheckedSlot(&CBasePlayer::Blind, entity);
    if (!strcmp(name, "cstrike_player_ontouchingweapon")) return CheckedSlot(&CBasePlayer::OnTouchingWeapon, entity);
    return -1;
}

extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_HamSlot_v1(const char *name)
{
    return HamSlot(name, nullptr);
}

extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_HamEntitySlot_v1(edict_t *entity, const char *name)
{
    if (!entity || entity->free || !entity->pvPrivateData) return -1;
    auto *base = CBaseEntity::Instance(entity);
    return base ? HamSlot(name, base) : -1;
}
