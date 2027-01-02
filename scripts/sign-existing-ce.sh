#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Sign a private candidate ONLY using the original CE signing certificate.
set -euo pipefail
: "${ANDROID_BUILD_TOOLS:?Build tools path}"
if [ "$#" -ne 4 ]; then echo 'Usage: sign-existing-ce.sh INPUT_APK EXISTING_KEYSTORE EXISTING_ALIAS OUTPUT_APK' >&2; exit 64; fi
IN="$1"; KS="$2"; ALIAS="$3"; OUT="$4"
[ -f "$IN" ] && [ -f "$KS" ] && [ ! -e "$OUT" ] || { echo 'Missing input/key or output already exists.' >&2; exit 65; }
BT="$ANDROID_BUILD_TOOLS"
EXPECTED=351bfc141ccd3d4c29fe4cfe378166e42ee4c2a26245fad8fdebb06633823352
BADGING="$("$BT/aapt2" dump badging "$IN")"
[[ "$BADGING" == "package: name='es.ad5x.control.community' versionCode='16' versionName='0.8.0-beta.1'"* ]] || { echo 'Unexpected package or version' >&2; exit 66; }
TMP="$(mktemp -d "$(dirname "$OUT")/.nexo-sign.XXXXXX")"
trap 'rm -rf "$TMP"' EXIT
"$BT/apksigner" sign --ks "$KS" --ks-key-alias "$ALIAS" --out "$TMP/candidate.apk" "$IN"
RESULT="$("$BT/apksigner" verify --verbose --print-certs "$TMP/candidate.apk")"
ACTUAL="$(printf '%s\n' "$RESULT" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')"
[ "$ACTUAL" = "$EXPECTED" ] || { echo 'Certificate does not match the published CE. Do not install.' >&2; exit 67; }
printf '%s\n' "$RESULT"
mv -n "$TMP/candidate.apk" "$OUT"
sha256sum "$OUT"
