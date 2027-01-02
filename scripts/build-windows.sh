#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Same unsigned APK as build-direct.sh, from Git Bash on Windows with Android Studio's own tools.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd -W)"
SDK="${ANDROID_HOME:-$(cygpath -m "$LOCALAPPDATA")/Android/Sdk}"
JB="${JAVA_BIN:-C:/Program Files/Android/Android Studio/jbr/bin}"
BT="$(ls -d "$SDK"/build-tools/* | tail -1)"
AJ="$SDK/platforms/android-34/android.jar"
V="$(sed -n "s/.*versionName *[\"']\([^\"']*\).*/\1/p" "$ROOT/app/build.gradle")"
C="$(sed -n 's/.*versionCode *\([0-9]*\).*/\1/p' "$ROOT/app/build.gradle")"
OUT="$ROOT/build-direct"; W="$OUT/work-$V"; APK="$OUT/Nexo-$V-unsigned.apk"
rm -rf "$W"; mkdir -p "$W"/{classes,dex,gen,apk/assets,apk/lib}
"$BT/aapt2.exe" compile --dir "$ROOT/app/src/main/res" -o "$W/resources.zip"
# No -A here: on Windows aapt2 stores "locales\en.js", which Android cannot open. jar writes "/".
"$BT/aapt2.exe" link -I "$AJ" --manifest "$ROOT/app/src/main/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 34 --version-code "$C" --version-name "$V" -R "$W/resources.zip" --java "$W/gen" -o "$W/app.apk"
"$JB/javac.exe" -source 8 -target 8 -Xlint:-options -proc:none -encoding UTF-8 -bootclasspath "$AJ" -cp "$ROOT/app/libs/litert.jar;$ROOT/app/libs/litert-api.jar" -d "$W/classes" "$ROOT"/app/src/main/java/es/ad5x/control/community/*.java "$W"/gen/es/ad5x/control/community/R.java
"$JB/java.exe" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --lib "$AJ" --min-api 26 --output "$W/dex" "$W"/classes/es/ad5x/control/community/*.class "$ROOT"/app/libs/*.jar
cp -r "$ROOT/app/src/main/assets/." "$W/apk/assets/"; cp "$W/dex/classes.dex" "$W/apk/"; cp -r "$ROOT/app/src/main/jniLibs/." "$W/apk/lib/"
"$JB/jar.exe" ufM "$W/app.apk" -C "$W/apk" classes.dex -C "$W/apk" assets -C "$W/apk" lib
"$BT/zipalign.exe" -f -p 4 "$W/app.apk" "$APK"
diff <(cd "$ROOT/app/src/main" && find assets -type f | sort) <("$JB/jar.exe" tf "$APK" | tr -d '\r' | grep '^assets.*[^/]$' | sort) || { echo "ERROR: assets missing or misnamed in the APK"; rm -f "$APK"; exit 1; }
rm -rf "$W"
echo "Unsigned APK: $APK"
