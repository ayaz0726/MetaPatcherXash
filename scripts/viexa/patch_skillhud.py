#!/usr/bin/env python3
"""Viexa Android HUD compatibility for Trueng's existing AYZ Scenario panels.

Apply to the upstream GPL CS16Client source before building. No game assets,
AMXX files or other HUD channels are changed.
"""
from pathlib import Path
import sys

p = Path(sys.argv[1]) / "cl_dll/hud/scenario.cpp"
s = p.read_text(encoding="utf-8")
marker = "// Viexa AYZ skill HUD v1"
if marker in s:
    print("Viexa AYZ skill HUD already applied")
    sys.exit(0)

def replace(old, new):
    global s
    if s.count(old) != 1:
        raise SystemExit(f"Unexpected upstream scenario.cpp: missing or ambiguous {old!r}")
    s = s.replace(old, new, 1)

replace("#include <string.h>", """#include <string.h>
#include <stdio.h>

// Viexa AYZ skill HUD v1
// Recognize only the existing skill-panel names, not normal Scenario icons.
// The desktop hud.txt uses a sentinel rectangle height (31847). Android
// instead loads these known full sprites directly, so neither a giant clip
// rectangle nor thousands of duplicate hud.txt aliases are needed.
static bool g_viexaSkillPanel = false;

static bool ViexaSkillPanelPath(const char *name, char *path, size_t capacity)
{
    int panel = -1, frame = -1, height = -1, consumed = 0;
    if (!name) return false;

    if (sscanf(name, "ayz4_%2d_%1d_h%4d%n", &panel, &frame, &height, &consumed) == 3
        && consumed == 15 && !name[consumed]
        && panel >= 0 && panel <= 10 && frame >= 0 && frame <= 5
        && (panel != 0 || frame == 0) && height >= 0 && height <= 4320)
    {
        snprintf(path, capacity, "sprites/ayz_slots/p%02d_%d.spr", panel, frame);
        return true;
    }

    consumed = 0;
    if (sscanf(name, "ayzh_%2d%n", &frame, &consumed) == 1
        && consumed == 7 && (!name[consumed] || !strcmp(name + consumed, "_u"))
        && frame >= 0 && frame < 25)
    {
        snprintf(path, capacity, "sprites/ayz_slots/h%02d.spr", frame);
        return true;
    }

    return false;
}""")
replace("m_sprite.spr = 0;", "m_sprite.spr = 0;\n\tg_viexaSkillPanel = false;")
replace("\tif (!(gHUD.m_iWeaponBits & (1<<(WEAPON_SUIT)) ))", """    // AYZ panels should remain visible when the active weapon changes.
    // Use the client's own HUD coordinate space, not the server resolution.
    if (g_viexaSkillPanel)
    {
        const int width = SPR_Width(m_sprite.spr, 0);
        const int height = SPR_Height(m_sprite.spr, 0);
        if (width <= 0 || height <= 0 || width > ScreenWidth) return 1;
        const int x = (ScreenWidth - width) / 2;
        const int y = ScreenHeight / 16;
        SPR_Set(m_sprite.spr, 255, 255, 255);
        SPR_DrawAdditive(0, x, y, NULL);
        return 1;
    }

\tif (!(gHUD.m_iWeaponBits & (1<<(WEAPON_SUIT)) ))""")
replace("\t\tm_iFlags = 0;\n\t\treturn 1;", "\t\tm_iFlags = 0;\n\t\tg_viexaSkillPanel = false;\n\t\treturn 1;")
replace("\tm_sprite.SetSpriteByName( spriteName );", """    char path[96];
    g_viexaSkillPanel = ViexaSkillPanelPath(spriteName, path, sizeof(path));
    if (g_viexaSkillPanel)
    {
        m_sprite.spr = SPR_Load(path);
        if (!m_sprite.spr)
            m_sprite.spr = SPR_Load("sprites/ayz_slots/p00_0.spr");
    }
    else
    {
        m_sprite.SetSpriteByName(spriteName);
    }""")
p.write_text(s, encoding="utf-8")
print("Viexa AYZ skill HUD applied to", p)
