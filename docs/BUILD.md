# Build, test and release

## Build with Android Studio / Gradle

Requirements: JDK 17, Android SDK Platform 34, Android Build Tools 34.0.0 or a compatible version, Android Gradle Plugin 8.7.3 and Gradle 8.9. The source project does not vendor the Gradle wrapper or dependencies. Use the Gradle version installed locally or select it when Android Studio opens the project.

```sh
gradle :app:assembleDebug
gradle :app:assembleRelease
```

Debug is signed by the standard local SDK debug key; outputs are in `app/build/outputs/apk/`. Release is unsigned by default. Release signing credentials must not be added to Gradle files or the repository. You can use Android Studio's signed APK wizard or the Android SDK tools.

## Direct build (Linux / Bash)

The Community Edition APK is built directly from the same Java and asset sources with Android SDK tools and the Eclipse Compiler for Java. Obtain these tools separately. No third-party tool binary is distributed here.

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
export ECJ_JAR=/path/to/ecj.jar
bash scripts/build-direct.sh
```

For custom installations set `ANDROID_BUILD_TOOLS` and `ANDROID_JAR` explicitly. The direct script produces `build-direct/Nexo-0.8.0-beta.1-unsigned.apk`. Version metadata in the script and Gradle must agree. Use an empty build output for a release (delete only local generated output after checking its path). The direct build was verified in the project workspace; the separate Gradle workflow was not executed there.

## Local tests

Node.js (18+ recommended):

```sh
node tests/panel.test.js
node tests/workshop.test.js
node tests/usage.test.js
node tests/instruments.test.js
node tests/preferences.test.js
```

Standalone JVM tests use a JDK, ECJ, Android API 34 android.jar, and a standalone `org.json` jar (not Android's host stubs). Obtain the JSON-java library separately from Maven Central.

```sh
export ECJ_JAR=/path/to/ecj.jar
export ANDROID_JAR=/path/to/android-sdk/platforms/android-34/android.jar
export JSON_TEST_JAR=/path/to/json.jar
bash scripts/test-jvm.sh
```

Browser demo: open `app/src/main/assets/index.html`. For the mock bridge integration test, copy assets to a temporary directory, copy `tests/native-mock.js` and `tests/workshop-browser-mock.js` to it, insert the first script before panel.js and the second after instruments.js in the copied HTML. Open it with a Chromium browser; successful execution adds `data-workshop-test="PASS"` to the body. For the additional language, ETA, stock and large-view integration test, use `tests/instruments-browser-mock.js` instead of `tests/workshop-browser-mock.js`. It sets `data-v05-test="PASS"` on successful completion. For CE 0.6, use tests/preferences-browser-mock.js as the final script (and #dashboard in the test URL); success sets data-v06-test="PASS". It exercises appearance, update opt-in/opt-out, simulated release notifications, explicit navigation and language. For automatic deduction, use tests/usage-browser-mock.js as the final script (and #dashboard); success sets data-v08-test="PASS". The JVM suite tests release tag/asset selection and request throttling. These tests use simulated credentials and releases, never communicate with a printer or GitHub, and do not replace on-device tests.

## Sign a personal fork

Generate your own signing key for your fork and retain it securely; never use the official community key. Android updates require the same package and compatible signing certificate. Choose a distinct application ID for a separately distributed fork to avoid signature conflicts.

Example for a maintainer creating a **new** key (not for replacing an existing release key):

```sh
keytool -genkeypair -keystore /secure/location/fork-release.p12 \
  -storetype PKCS12 -alias fork-release -keyalg RSA -keysize 3072 -validity 10950
```

Use the published release's existing private key for follow-up releases. The APK can be distributed; the private key and password cannot.

```sh
# Android Build Tools on PATH; apksigner prompts for passwords.
apksigner sign --ks /secure/location/release.p12 \
  --ks-key-alias ad5x-community --out community.apk \
  build-direct/Nexo-0.8.0-beta.1-unsigned.apk
apksigner verify --verbose --print-certs community.apk
sha256sum community.apk
```

Android signing documentation: https://developer.android.com/studio/publish/app-signing

## Release checklist

- Run tests and browser mock. Check API behavior and Android UI on real hardware before marking a release stable.
- Confirm app ID, versionCode and versionName. Increment versionCode for an update. Check that the release certificate matches earlier official releases.
- Verify that source, documentation and examples contain no serials, PINs, personal network settings, signing keys, credentials or build output.
- Include the exact corresponding source (including build scripts and license) with the signed APK and checksum. Publish a Git tag and release notes. Do not upload private signing material or personal project archives.
- Include known limitations, tested firmware/devices, privacy and safety notes. Never advertise untested firmware as supported.
