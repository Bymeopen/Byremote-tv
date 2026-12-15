#!/usr/bin/env bash
# Build Byremote dan Probe bersama: tes unit keduanya, APK debug keduanya, salin ke dist/.
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/check-init-order.py
./gradlew --offline -q :app:testDebugUnitTest :hidprobe:testDebugUnitTest :data:testDebugUnitTest :driver-bthid:test :driver-atv:test :driver-ir:test :driver-vendor:test :core-protocol:test :controller:test :app:assembleDebug :hidprobe:assembleDebug
code=$(cat app/debug-version-code.txt)
pv=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' hidprobe/build.gradle.kts | head -1)
cp app/build/outputs/apk/debug/app-debug.apk "dist/byremote-tv-debug-$code.apk"
cp hidprobe/build/outputs/apk/debug/hidprobe-debug.apk "dist/hidprobe-$pv-debug.apk"
ls -la "dist/byremote-tv-debug-$code.apk" "dist/hidprobe-$pv-debug.apk"
./scripts/make-source-zips.sh
