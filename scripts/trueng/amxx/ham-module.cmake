# Keep the pinned 5488 Hamsandwich implementation and compile its Android
# typed thunk path. No desktop opcode generator or writable executable pages.
set(TRUENG_HAM_ROOT "${TRUENG_AMXX_ROOT}/modules/hamsandwich")
trueng_add_amxx_module(hamsandwich
    SOURCES
        "${TRUENG_HAM_ROOT}/amxx_api.cpp"
        "${TRUENG_HAM_ROOT}/config_parser.cpp"
        "${TRUENG_HAM_ROOT}/hook_callbacks.cpp"
        "${TRUENG_HAM_ROOT}/hook_native.cpp"
        "${TRUENG_HAM_ROOT}/srvcmd.cpp"
        "${TRUENG_HAM_ROOT}/call_funcs.cpp"
        "${TRUENG_HAM_ROOT}/hook_create.cpp"
        "${TRUENG_HAM_ROOT}/DataHandler.cpp"
        "${TRUENG_HAM_ROOT}/pdata.cpp"
        "${TRUENG_HAM_ROOT}/hook_specialbot.cpp"
        "${TRUENG_AMXX_ROOT}/public/memtools/MemoryUtils.cpp"
    INCLUDE_DIRECTORIES "${TRUENG_HAM_ROOT}")
