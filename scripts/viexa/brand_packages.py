#!/usr/bin/env python3
"""Give both native Viexa Android applications independent package IDs.

Only changes Android applicationId and discovery strings; the Java/Kotlin
source namespaces remain upstream, so XashActivity and native JNI symbols
stay valid. Both are debug/.test builds and can coexist with metaX.
"""
from pathlib import Path
import sys

if len(sys.argv) != 2 or sys.argv[1] not in ("engine", "cs16client"):
    raise SystemExit("Usage: brand_packages.py engine|cs16client")

def replace_exact(path, before, after):
    file = Path(path)
    s = file.read_text(encoding="utf-8")
    if before not in s:
        raise SystemExit(f"Missing expected source fragment {before!r} in {file}")
    s = s.replace(before, after)
    file.write_text(s, encoding="utf-8")
    print("Updated package reference:", file)

if sys.argv[1] == "engine":
    root = Path("native/xash3d/android/app")
    replace_exact(root/"build.gradle.kts",
                  'applicationId = "su.xash.engine"',
                  'applicationId = "com.viexa.xash3d"')
    # Continuous has its own values/strings.xml which overrides main app_name.
    replace_exact(root/"src/continuous/res/values/strings.xml",
                  'Xash3D FWGS (Test)', 'Viexa Xash3D FWGS')
    replace_exact(root/"src/continuous/res/values/strings.xml",
                  'su.xash.engine.test.documents', 'com.viexa.xash3d.test.documents')
    # Viexa test builds must not try to self-update with stock FWGS APKs.
    replace_exact(root/"build.gradle.kts",
                  'buildConfigField("boolean", "ENABLE_AUTO_UPDATE", "true")',
                  'buildConfigField("boolean", "ENABLE_AUTO_UPDATE", "false")')
    game = root/"src/main/java/su/xash/engine/model/Game.kt"
    replace_exact(game, '"su.xash.cs16client.test"', '"com.viexa.cs16client.test"')
    replace_exact(game, '"su.xash.cs16client"', '"com.viexa.cs16client"')
    # The engine previously special-cased the stock CS package. Keep YaPB
    # / game-loader behavior unchanged for the renamed Viexa CS client.
    # The stock-game-dir fallback for valve/ is unchanged by design.
else:
    root = Path("native/cs16-client/android/app")
    replace_exact(root/"build.gradle",
                  'applicationId = "su.xash.cs16client"',
                  'applicationId = "com.viexa.cs16client"')
    replace_exact(root/"src/main/AndroidManifest.xml",
                  'android:name="su.xash.engine"',
                  'android:name="com.viexa.xash3d"')
    replace_exact(root/"src/main/AndroidManifest.xml",
                  'android:name="su.xash.engine.test"',
                  'android:name="com.viexa.xash3d.test"')
    for activity in ("MainActivity.java", "CZeroActivity.java"):
        code = root/"src/main/java/su/xash/cs16client"/activity
        replace_exact(code, '"su.xash.engine.test"', '"com.viexa.xash3d.test"')
        replace_exact(code, '"su.xash.engine"', '"com.viexa.xash3d"')
