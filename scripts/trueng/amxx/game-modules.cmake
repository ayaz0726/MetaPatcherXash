# Game-facing modules that use the public engine/Metamod interfaces.
set(TRUENG_FUN_ROOT "${TRUENG_AMXX_ROOT}/modules/fun")
trueng_add_amxx_module(fun
    SOURCES "${TRUENG_FUN_ROOT}/fun.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_FUN_ROOT}")

set(TRUENG_ENGINE_ROOT "${TRUENG_AMXX_ROOT}/modules/engine")
trueng_add_amxx_module(engine
    SOURCES "${TRUENG_ENGINE_ROOT}/amxxapi.cpp"
        "${TRUENG_ENGINE_ROOT}/engine.cpp" "${TRUENG_ENGINE_ROOT}/entity.cpp"
        "${TRUENG_ENGINE_ROOT}/globals.cpp" "${TRUENG_ENGINE_ROOT}/forwards.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_ENGINE_ROOT}")

set(TRUENG_CSX_ROOT "${TRUENG_AMXX_ROOT}/modules/cstrike/csx")
trueng_add_amxx_module(csx
    SOURCES "${TRUENG_CSX_ROOT}/CRank.cpp" "${TRUENG_CSX_ROOT}/CMisc.cpp"
        "${TRUENG_CSX_ROOT}/meta_api.cpp" "${TRUENG_CSX_ROOT}/rank.cpp"
        "${TRUENG_CSX_ROOT}/usermsg.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_CSX_ROOT}")

set(TRUENG_FAKEMETA_ROOT "${TRUENG_AMXX_ROOT}/modules/fakemeta")
trueng_add_amxx_module(fakemeta
    SOURCES
        "${TRUENG_FAKEMETA_ROOT}/dllfunc.cpp"
        "${TRUENG_FAKEMETA_ROOT}/engfunc.cpp"
        "${TRUENG_FAKEMETA_ROOT}/fakemeta_amxx.cpp"
        "${TRUENG_FAKEMETA_ROOT}/pdata.cpp"
        "${TRUENG_FAKEMETA_ROOT}/pdata_entities.cpp"
        "${TRUENG_FAKEMETA_ROOT}/pdata_gamerules.cpp"
        "${TRUENG_FAKEMETA_ROOT}/forward.cpp"
        "${TRUENG_FAKEMETA_ROOT}/fm_tr.cpp"
        "${TRUENG_FAKEMETA_ROOT}/pev.cpp"
        "${TRUENG_FAKEMETA_ROOT}/glb.cpp"
        "${TRUENG_FAKEMETA_ROOT}/fm_tr2.cpp"
        "${TRUENG_FAKEMETA_ROOT}/misc.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
        "${TRUENG_AMXX_ROOT}/public/resdk/mod_regamedll_api.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_FAKEMETA_ROOT}")

set(TRUENG_CSTRIKE_ROOT "${TRUENG_AMXX_ROOT}/modules/cstrike/cstrike")
trueng_add_amxx_module(cstrike
    SOURCES
        "${TRUENG_CSTRIKE_ROOT}/CstrikeMain.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikePlayer.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikeNatives.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikeHacks.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikeUtils.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikeUserMessages.cpp"
        "${TRUENG_CSTRIKE_ROOT}/CstrikeItemsInfos.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/CDetour/detours.cpp"
        "${TRUENG_AMXX_ROOT}/public/resdk/mod_rehlds_api.cpp"
        "${TRUENG_AMXX_ROOT}/public/resdk/mod_regamedll_api.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_CSTRIKE_ROOT}")
