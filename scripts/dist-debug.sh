#!/usr/bin/env bash
# Membangun APK debug dan menyalinnya sebagai byremote-tv-debug-<versionName>.apk (nama tetap; versionCode naik lewat app/debug-version-code.txt).
# Pemakaian: dist-debug.sh [folder-tujuan]   (bawaan: ./dist, tidak masuk git)
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"; out="${1:-$here/dist}"; mkdir -p "$out"
(cd "$here" && ./gradlew :app:assembleDebug -q)
apk="$here/app/build/outputs/apk/debug/app-debug.apk"
sdk="$(sed -n 's/^sdk.dir=//p' "$here/local.properties")"
badge="$("$(ls -d "$sdk"/build-tools/*/aapt2 | sort -V | tail -1)" dump badging "$apk" 2>/dev/null | sed -n "s/^package: .*versionCode='\([0-9]*\)' versionName='\([^']*\)'.*/\1 \2/p")"
code="${badge%% *}"; name="${badge#* }"
dest="$out/byremote-tv-debug-$name.apk"; cp "$apk" "$dest"
( cd "$out" && sha256sum "$(basename "$dest")" > SHA256SUMS )  # checksum yang bisa diverifikasi pengguna: sha256sum -c SHA256SUMS
echo "APK: $dest (versionName=$name versionCode=$code)"; "$here/scripts/verify-signing.sh" "$dest"
