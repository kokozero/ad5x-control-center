#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Produce an unsigned, aligned release APK using the Android SDK and ECJ.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
BT="${ANDROID_BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
AJ="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
: "${ECJ_JAR:?Set ECJ_JAR to an Eclipse Java Compiler jar (ECJ 3.x supporting Java 8)}"
OUT="$ROOT/build-direct"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"
"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/resources.zip"
"$BT/aapt2" link -I "$AJ" --manifest "$ROOT/app/src/main/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 34 --version-code 16 --version-name 0.8.0-beta.1 -A "$ROOT/app/src/main/assets" -R "$OUT/resources.zip" --java "$OUT/gen" -o "$OUT/resources.apk"
mapfile -d '' SOURCES < <(find "$ROOT/app/src/main/java" "$OUT/gen" -name '*.java' -print0)
java -jar "$ECJ_JAR" -source 1.8 -target 1.8 -proc:none -encoding UTF-8 -bootclasspath "$AJ" -classpath "$ROOT/app/libs/litert.jar:$ROOT/app/libs/litert-api.jar" -d "$OUT/classes" "${SOURCES[@]}"
mapfile -d '' CLASSES < <(find "$OUT/classes" -name '*.class' -print0)
"$BT/d8" --lib "$AJ" --min-api 26 --output "$OUT/dex" "${CLASSES[@]}" "$ROOT"/app/libs/*.jar
cp "$OUT/resources.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex)
rm -rf "$OUT/lib"; cp -r "$ROOT/app/src/main/jniLibs" "$OUT/lib"; (cd "$OUT" && zip -qr unsigned.apk lib)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/Nexo-0.8.0-beta.1-unsigned.apk"
printf 'Unsigned APK: %s\n' "$OUT/Nexo-0.8.0-beta.1-unsigned.apk"
