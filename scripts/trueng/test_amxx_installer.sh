#!/usr/bin/env bash
set -euo pipefail
TRUENG_PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
TRUENG_TEST_BUILD="${TRUENG_PROJECT_ROOT}/.trueng-build/amxx-manager-tests"
TRUENG_HOST_COMPILER="${TRUENG_AMXX_HOST_BUILD:-${TRUENG_PROJECT_ROOT}/.trueng-build/amxx-host}"
mkdir -p "$TRUENG_TEST_BUILD/classes"
(cd "$TRUENG_HOST_COMPILER" && ./amxxpc "$TRUENG_PROJECT_ROOT/scripts/trueng/amxx-tests/plugin-manager/requirements.sma" "-i$TRUENG_PROJECT_ROOT/native/amxmodx/plugins/include" "-o$TRUENG_TEST_BUILD/requirements.amxx")
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -d "$TRUENG_TEST_BUILD/classes" \
  "$TRUENG_PROJECT_ROOT/native/xash3d/android/app/src/main/java/su/xash/engine/model/AmxxFiles.java" \
  "$TRUENG_PROJECT_ROOT/scripts/trueng/amxx-tests/plugin-manager/AmxxFilesTest.java"
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$TRUENG_TEST_BUILD/classes" AmxxFilesTest \
  "$TRUENG_PROJECT_ROOT/native/xash3d/android/app/src/main/assets/trueng/amxx/plugins/adminhelp.amxx" \
  "$TRUENG_TEST_BUILD/requirements.amxx" \
  "$TRUENG_PROJECT_ROOT/native/xash3d/android/app/src/main/assets/trueng/amxx/plugins/admincmd.amxx"
