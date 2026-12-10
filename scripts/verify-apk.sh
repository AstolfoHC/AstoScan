#!/usr/bin/env bash
# Verifies the signature of an APK and prints its certificate fingerprint.
# Usage: scripts/verify-apk.sh path/to/AstoScan.apk
set -euo pipefail

APK="${1:?usage: $0 path/to/AstoScan.apk}"
if [ ! -f "$APK" ]; then
  echo "APK not found: $APK" >&2
  exit 1
fi

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
APKSIGNER="$(find "$SDK/build-tools" -maxdepth 2 -name apksigner -type f 2>/dev/null | sort -V | tail -1)"
if [ -z "${APKSIGNER:-}" ]; then
  echo "apksigner not found under $SDK/build-tools" >&2
  exit 1
fi

echo "Verifying $APK"
"$APKSIGNER" verify --verbose --print-certs "$APK"
echo
echo "Compare the SHA-256 fingerprint above with the one published by the maintainers."
