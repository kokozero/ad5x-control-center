#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
: "${ECJ_JAR:?Path to Eclipse Java Compiler jar}"
: "${ANDROID_JAR:?Path to Android API 34 android.jar}"
: "${JSON_TEST_JAR:?Path to standalone org.json jar for JVM tests}"
P="$ROOT/app/src/main/java/es/ad5x/control/community"
OUT="$ROOT/build-direct/test"
mkdir -p "$OUT"
java -jar "$ECJ_JAR" -source 1.8 -target 1.8 -proc:none -encoding UTF-8 -classpath "$JSON_TEST_JAR:$ANDROID_JAR:$ROOT/app/libs/litert.jar:$ROOT/app/libs/litert-api.jar" -d "$OUT" "$P"/{UpdateInstaller,Languages,PrinterClient,CameraClient,ControlPolicy,MonitorState,PinVault,PrinterProfiles,JobTracker,ReleaseVersion,UpdateChecker,VpnRoute,FailureWatch,FailureDetector,WatchLink,RemoteWatch}.java "$ROOT/tests"/{CameraClientTest,LanguagesTest,MonitorStateTest,ControlAndHistoryTest,PrinterProfilesTest,ReleaseVersionTest,FailureWatchTest,WatchLinkTest}.java
java -cp "$OUT:$JSON_TEST_JAR" es.ad5x.control.community.MonitorStateTest
java -cp "$OUT:$JSON_TEST_JAR" es.ad5x.control.community.ControlAndHistoryTest
java -cp "$OUT:$JSON_TEST_JAR:$ANDROID_JAR" es.ad5x.control.community.ReleaseVersionTest
java -cp "$OUT" es.ad5x.control.community.LanguagesTest

java -cp "$OUT:$JSON_TEST_JAR:$ANDROID_JAR" es.ad5x.control.community.PrinterProfilesTest

java -cp "$OUT:$JSON_TEST_JAR:$ANDROID_JAR" es.ad5x.control.community.CameraClientTest

java -cp "$OUT:$ANDROID_JAR:$ROOT/app/libs/litert.jar:$ROOT/app/libs/litert-api.jar" es.ad5x.control.community.FailureWatchTest
java -cp "$OUT:$JSON_TEST_JAR:$ANDROID_JAR:$ROOT/app/libs/litert.jar:$ROOT/app/libs/litert-api.jar" es.ad5x.control.community.WatchLinkTest
