#!/usr/bin/env python3
"""Apply the reviewed Xash3D launcher overlay without editing the submodule history."""

import argparse
from pathlib import Path
import subprocess
import sys


ROOT = Path(__file__).resolve().parents[2]
ENGINE = ROOT / "native/xash3d"
PATCH = ROOT / "scripts/trueng/xash3d-cs16.patch"


def git(*args: str) -> subprocess.CompletedProcess:
    return subprocess.run(
        ["git", "-C", str(ENGINE), *args], text=True, capture_output=True
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Check without applying")
    args = parser.parse_args()

    if not (ENGINE / "android/app/build.gradle.kts").is_file():
        sys.exit("Xash3D sources are missing. Initialize native/xash3d first.")
    if not PATCH.is_file():
        sys.exit(f"Missing integration patch: {PATCH}")
    if not (ROOT / "native/cs16-client/CMakeLists.txt").is_file():
        sys.exit("CS16Client sources are missing. Initialize native/cs16-client first.")
    if not (ROOT / "native/metamod/CMakeLists.txt").is_file():
        sys.exit("Metamod sources are missing. Initialize native/metamod first.")
    if not (ROOT / "native/amxmodx/product.version").is_file():
        sys.exit("AMXX sources are missing. Initialize native/amxmodx first.")

    check = git("apply", "--check", str(PATCH))
    if check.returncode:
        applied = git("apply", "--reverse", "--check", str(PATCH))
        if applied.returncode == 0:
            print("Trueng CS16Client/Metamod launcher overlay is already applied.")
            return 0
        print(check.stderr, file=sys.stderr)
        sys.exit(
            "The Xash3D source differs from the reviewed version. "
            "No changes were applied; review the patch against this checkout."
        )

    if args.check:
        print("Trueng CS16Client/Metamod launcher overlay applies cleanly.")
        return 0

    result = git("apply", str(PATCH))
    if result.returncode:
        print(result.stderr, file=sys.stderr)
        return result.returncode
    print("Applied Trueng CS16Client/Metamod launcher, asset mounting and build settings.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
