#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Java tests on a tablet connected over USB, from Git Bash on Windows. Installs nothing and needs no extra jars.
set -euo pipefail
export MSYS_NO_PATHCONV=1
ROOT="$(cd "$(dirname "$0")/.." && pwd -W)"; SDK="${ANDROID_HOME:-$(cygpath -m "$LOCALAPPDATA")/Android/Sdk}"
JB="${JAVA_BIN:-C:/Program Files/Android/Android Studio/jbr/bin}"; BT="$(ls -d "$SDK"/build-tools/* | tail -1)"; AJ="$SDK/platforms/android-34/android.jar"
ADB="$SDK/platform-tools/adb.exe"; OUT="$ROOT/build-direct/device-test"; T=/data/local/tmp/nexo-test
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"
"$BT/aapt2.exe" compile --dir "$ROOT/app/src/main/res" -o "$OUT/r.zip"
"$BT/aapt2.exe" link -I "$AJ" --manifest "$ROOT/app/src/main/AndroidManifest.xml" -R "$OUT/r.zip" --java "$OUT/gen" -o "$OUT/r.apk"
"$JB/javac.exe" -source 8 -target 8 -nowarn -Xlint:-options -proc:none -encoding UTF-8 -bootclasspath "$AJ" -cp "$ROOT/app/libs/litert.jar;$ROOT/app/libs/litert-api.jar" -d "$OUT/classes" "$ROOT"/app/src/main/java/es/ad5x/control/community/*.java "$OUT"/gen/es/ad5x/control/community/R.java
"$JB/javac.exe" -source 8 -target 8 -nowarn -Xlint:-options -proc:none -encoding UTF-8 -cp "$OUT/classes;$ROOT/app/libs/litert.jar;$AJ" -d "$OUT/classes" $(ls "$ROOT"/tests/*.java | grep -v CameraClientTest)
cat > "$OUT/Run.java" <<'J'
// app_process hides uncaught exceptions: print them and exit.
public final class Run{public static void main(String[] a)throws Exception{
  try{Class.forName("es.ad5x.control.community."+a[0]).getMethod("main",String[].class).invoke(null,(Object)new String[0]);System.out.println("RUN-OK");System.out.flush();Runtime.getRuntime().halt(0);}
  catch(Throwable e){(e.getCause()==null?e:e.getCause()).printStackTrace(System.out);System.out.flush();Runtime.getRuntime().halt(1);}
}}
J
"$JB/javac.exe" -source 8 -target 8 -nowarn -Xlint:-options -d "$OUT/classes" "$OUT/Run.java"
"$JB/jar.exe" cf "$OUT/t.jar" -C "$OUT/classes" .
"$JB/java.exe" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$AJ" --min-api 26 --output "$OUT/dex" "$OUT/t.jar" "$ROOT"/app/libs/*.jar
"$ADB" shell mkdir -p $T; "$ADB" push "$OUT/dex/classes.dex" $T/ >/dev/null
r=0
echo "== CameraClientTest (on this PC: it draws its pictures with desktop Java)"
"$JB/javac.exe" -nowarn -Xlint:-options -proc:none -encoding UTF-8 -cp "$OUT/classes;$AJ" -d "$OUT/camera" "$ROOT/tests/CameraClientTest.java"
"$JB/java.exe" -cp "$OUT/camera;$OUT/classes;$AJ" es.ad5x.control.community.CameraClientTest || r=1
for t in $(ls "$ROOT"/tests/*Test.java | grep -v CameraClientTest); do n="$(basename "$t" .java)"; echo "== $n"
  "$ADB" shell "CLASSPATH=$T/classes.dex app_process $T Run $n" </dev/null > "$OUT/log" 2>&1 || true; head -8 "$OUT/log"; grep -q RUN-OK "$OUT/log" || { echo "FAILED $n"; r=1; }; done
"$ADB" shell rm -r $T
exit $r
