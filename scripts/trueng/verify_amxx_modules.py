#!/usr/bin/env python3
"""Exercise production pure-module natives and LP64 core/SDK layout."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
NAMES = ("nvault", "sockets", "json", "regex", "sqlite")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--no-leak-check", action="store_true", help="For a local host running under ptrace only")
    args = parser.parse_args()
    cmake = os.environ.get("TRUENG_CMAKE", "cmake")
    build = ROOT / ".trueng-build/amxx-module-tests"
    command = [cmake, "-S", str(ROOT / "scripts/trueng/amxx-tests/modules"), "-B", str(build),
               "-G", "Ninja", "-DCMAKE_BUILD_TYPE=Debug", "-DTRUENG_SANITIZE=ON"]
    if os.environ.get("TRUENG_NINJA"):
        command.append("-DCMAKE_MAKE_PROGRAM=" + os.environ["TRUENG_NINJA"])
    subprocess.run(command, check=True)
    subprocess.run([cmake, "--build", str(build), "--target", "layout_core", "layout_sdk",
                    *("check_" + name for name in NAMES), "--parallel", os.environ.get("TRUENG_JOBS", "2")], check=True)
    environment = os.environ.copy()
    environment["ASAN_OPTIONS"] = "halt_on_error=1" + (":detect_leaks=0" if args.no_leak_check else "")
    environment["UBSAN_OPTIONS"] = "halt_on_error=1"
    layouts = [subprocess.check_output([str(build / ("layout_" + name))], env=environment, text=True)
               for name in ("core", "sdk")]
    if layouts[0] != layouts[1]:
        raise RuntimeError(f"Core/SDK AMX layouts differ: {layouts!r}")
    print("PASS: core and module SDK AMX/native-table layouts match on LP64", flush=True)
    with tempfile.TemporaryDirectory(prefix="trueng-module-", dir=build) as data:
        for name in NAMES:
            print("Checking production module: " + name, flush=True)
            subprocess.run([str(build / ("check_" + name)), str(Path(data) / name)], env=environment, check=True)


if __name__ == "__main__":
    main()
