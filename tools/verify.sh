#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ ! -e debug.keystore && ! -L debug.keystore ]]; then
    # The app's debugConfig reads this path. Never overwrite an existing key.
    temp=$(mktemp -d)
    trap 'if [[ debug.keystore -ef "$temp/key" ]]; then unlink debug.keystore; fi; rm -f "$temp/key"; rmdir "$temp"' EXIT
    "${JAVA_HOME:?Set JAVA_HOME to JDK 21}/bin/keytool" -genkeypair -keystore "$temp/key" \
        -storepass android -keypass android -alias androiddebugkey -keyalg RSA \
        -keysize 2048 -validity 30 -dname "CN=Velaris disposable test"
    ln -s "$temp/key" debug.keystore
fi
bash gradlew --console=plain --continue :app:testDebugUnitTest :wear:testDebugUnitTest \
    :app:assembleDebug :wear:assembleDebug "$@"
