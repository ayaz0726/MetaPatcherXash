#!/usr/bin/env python3
"""Match the pinned AMXX CS field names to the compiled GameDLL declarations.

The input is a compact extraction of Clang's CXXRecordDecl/FieldDecl JSON AST
for the actual regamedll target. The output contains C++ member expressions,
not ARM offsets: every Android compiler calculates its own layout again.
Only the legacy Linux byte positions come from AMXX's official gamedata.
"""
import argparse
import json
import re
from pathlib import Path


def parse_gamedata(text):
    tokens = re.findall(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|[{}]', text, re.S)
    tokens = [t for t in tokens if not t.startswith(("//", "/*"))]
    pos = 0

    def section():
        nonlocal pos
        result = {}
        while pos < len(tokens):
            key = tokens[pos]
            pos += 1
            if key == "}":
                return result
            if not key.startswith('"') or pos == len(tokens):
                raise ValueError("Unexpected token in pinned gamedata")
            key = json.loads(key)
            value = tokens[pos]
            pos += 1
            result[key] = section() if value == "{" else json.loads(value)
        return result

    return section()


def collect_classes(node):
    for key, value in node.items():
        if not isinstance(value, dict):
            continue
        if key == "Classes":
            for name, body in value.items():
                yield name, body.get("Offsets", {})
        else:
            yield from collect_classes(value)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--records", type=Path, required=True)
    parser.add_argument("--amxx", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    records = json.loads(args.records.read_text())

    def find_field(class_name, member, seen=None):
        seen = set() if seen is None else seen
        if class_name in seen or class_name not in records:
            return None
        seen.add(class_name)
        record = records[class_name]
        if member in record["fields"]:
            return record["fields"][member]
        for base in record["bases"]:
            found = find_field(base, member, seen)
            if found:
                return found
        return None

    def is_entity(class_name, seen=None):
        if class_name == "CBaseEntity":
            return True
        seen = set() if seen is None else seen
        if class_name in seen or class_name not in records:
            return False
        seen.add(class_name)
        return any(is_entity(base, seen) for base in records[class_name]["bases"])

    kinds = {"float", "stringint", "stringptr", "string", "classptr", "class",
             "structure", "ehandle", "entvars", "edict", "vector", "pointer",
             "integer", "function", "boolean", "short", "character"}
    aliases = {"SimpleStateMachine": "HostageStateMachine"}
    # These are spelling changes verified against the pinned GameDLL's real
    # member declarations. Removed fields and differently typed replacements
    # deliberately have no alias (e.g. current_ammo is not currentammo).
    member_aliases = {
        ("CAutoTrigger", "triggerType"): "m_triggerType",
        ("CGameTeamMaster", "triggerType"): "m_triggerType",
        ("CTriggerRelay", "triggerType"): "m_triggerType",
        ("CHostage", "nTargetNode"): "m_nTargetNode",
        ("CHalfLifeMultiplay", "m_iMapHasVIPSafetyZone"): "m_bMapHasVIPSafetyZone",
        ("CHalfLifeMultiplay", "VIPQueue"): "m_pVIPQueue",
    }
    entries = {}
    skipped = []
    for source in sorted((args.amxx / "gamedata/common.games").glob("*/cstrike/*.txt")):
        for name, fields in collect_classes(parse_gamedata(source.read_text())):
            cpp_class = aliases.get(name, name)
            for member, data in fields.items():
                if not isinstance(data, dict) or "linux" not in data:
                    continue
                cpp_member = member_aliases.get((name, member), member)
                actual = find_field(cpp_class, cpp_member)
                # HostageStateMachine is a template-derived class. Clang's
                # compact named-record view retains the template declaration.
                if not actual and name == "SimpleStateMachine":
                    actual = find_field("SimpleStateMachine", member)
                if not actual or not re.fullmatch(r"[A-Za-z_]\w*", member):
                    skipped.append(f"{name}::{member}")
                    continue
                kind = data.get("type", "class").lower()
                if kind not in kinds:
                    skipped.append(f"{name}::{member} ({kind})")
                    continue
                # A string integer is an engine offset, not a host pointer.
                desktop = int(data["linux"])
                count = int(data.get("size", 0))
                unsigned = int(data.get("unsigned", 0))
                entries[name, member] = (cpp_class, cpp_member, kind, desktop, count, unsigned, is_entity(cpp_class))

    lines = ["// Generated from AMXX 1.10.0.5488 CS gamedata and the pinned GameDLL AST.",
             "// Each native byte offset/size is evaluated by the target C++ compiler.",
             "// Regenerate with scripts/trueng/generate_cs16_field_catalog.py."]
    for (name, member), (cpp, cpp_member, kind, offset, count, unsigned, entity) in sorted(entries.items()):
        macro = "TRUENG_ENTITY_FIELD" if entity else "TRUENG_OBJECT_FIELD"
        if cpp_member != member:
            macro += "_ALIAS"
            lines.append(f'{macro}("{name}", {cpp}, {cpp_member}, "{member}", TRUENG_FIELD_{kind.upper()}, {offset}, {count}, {unsigned})')
        else:
            lines.append(f'{macro}("{name}", {cpp}, {member}, TRUENG_FIELD_{kind.upper()}, {offset}, {count}, {unsigned})')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text("\n".join(lines) + "\n")
    print(f"Generated {len(entries)} typed fields; {len(skipped)} absent fields omitted.")
    for name in skipped:
        print("Omitted:", name)


if __name__ == "__main__":
    main()
