#!/usr/bin/env bash
# Align and sign the unsigned release APK. Run from motion/ after assembleRelease.
# Usage: MILTON_KEYSTORE=key.p12 MILTON_KEYSTORE_PASSWORD=... MILTON_KEY_ALIAS=milton ./sign.sh out.apk
set -euo pipefail
: "${ANDROID_HOME:?}" "${MILTON_KEYSTORE:?}" "${MILTON_KEYSTORE_PASSWORD:?}" "${MILTON_KEY_ALIAS:?}"
tools="$ANDROID_HOME/build-tools/35.0.0"
"$tools/zipalign" -f -P 16 4 build/outputs/apk/release/Milton-release-unsigned.apk "$1"
"$tools/apksigner" sign --ks "$MILTON_KEYSTORE" --ks-key-alias "$MILTON_KEY_ALIAS" \
  --ks-pass env:MILTON_KEYSTORE_PASSWORD "$1"
rm -f "$1.idsig"
"$tools/apksigner" verify --print-certs "$1" | grep 'certificate SHA-256'
