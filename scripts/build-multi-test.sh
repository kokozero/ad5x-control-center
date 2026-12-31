#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Test APK with independent app ID: cannot replace the production installation.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
: "${ANDROID_BUILD_TOOLS:?Build tools path}"
: "${ANDROID_JAR:?Android API 34 jar}"
: "${TEST_KEYSTORE:?Path to a test-only keystore}"
: "${TEST_KEY_ALIAS:?Test key alias}"
: "${TEST_KEY_PASSWORD:?Test key password}"
OUT="$ROOT/build-direct"
bash "$ROOT/scripts/build-direct.sh"
python3 - "$ROOT/app/src/main/AndroidManifest.xml" "$OUT/test-manifest.xml" <<'PY'
import sys
from pathlib import Path
s=Path(sys.argv[1]).read_text().replace('package="es.ad5x.control.community"','package="es.ad5x.control.community.multitest"').replace('android:name=".MonitorService"','android:name="es.ad5x.control.community.MonitorService"').replace('android:name=".MainActivity"','android:name="es.ad5x.control.community.MainActivity"').replace('android:label="Nexo"','android:label="Nexo Multi TEST"')
Path(sys.argv[2]).write_text(s)
PY
BT="$ANDROID_BUILD_TOOLS"
"$BT/aapt2" link -I "$ANDROID_JAR" --manifest "$OUT/test-manifest.xml" --min-sdk-version 26 --target-sdk-version 34 --version-code 1 --version-name 0.7.0-dev.multi1 -A "$ROOT/app/src/main/assets" -R "$OUT/resources.zip" -o "$OUT/test-resources.apk"
cp "$OUT/test-resources.apk" "$OUT/test-unsigned.apk"
(cd "$OUT/dex" && zip -q "$OUT/test-unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/test-unsigned.apk" "$OUT/test-aligned.apk"
"$BT/apksigner" sign --ks "$TEST_KEYSTORE" --ks-key-alias "$TEST_KEY_ALIAS" --ks-pass env:TEST_KEY_PASSWORD --key-pass env:TEST_KEY_PASSWORD --out "$OUT/Nexo-Multi-TEST.apk" "$OUT/test-aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/Nexo-Multi-TEST.apk"
"$BT/aapt2" dump badging "$OUT/Nexo-Multi-TEST.apk" | head -12
