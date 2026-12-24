#!/usr/bin/env bash
# Menjalankan semua gerbang audit yang membutuhkan APK rilis (M7). Prasyarat: `./gradlew :app:assembleDebug :app:assembleRelease`.
# Pemakaian: audit-release.sh [apk-rilis] [apk-debug]. Keluar non-nol bila ada gerbang yang gagal; tiap gerbang tetap dijalankan.
set -uo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
if [ -n "${1:-}" ]; then rel="$1"; elif [ -f "$here/../app/build/outputs/apk/release/app-release.apk" ]; then rel="$here/../app/build/outputs/apk/release/app-release.apk"; else rel="$here/../app/build/outputs/apk/release/app-release-unsigned.apk"; fi
dbg="${2:-$here/../app/build/outputs/apk/debug/app-debug.apk}"
for f in "$rel" "$dbg"; do [ -f "$f" ] || { echo "GAGAL: APK tidak ada: $f (jalankan assembleDebug dan assembleRelease dulu)"; exit 2; }; done
fail=0
gate() { # judul perintah...
  local title="$1"; shift
  echo "== $title"; echo "\$ $*"
  "$@"; local rc=$?
  [ $rc -eq 0 ] && echo "-> LULUS" || { echo "-> GAGAL (rc=$rc)"; fail=1; }
  echo
}
gate "Izin APK rilis cocok PRD §11"                        "$here/check-permissions.sh" "$rel"
gate "Manifest: backup dikecualikan, tidak debuggable, komponen exported"  python3 "$here/check-manifest.py" "$rel"
gate "Tanda tangan APK debug valid (kunci proyek)"  "$here/verify-signing.sh" "$dbg"
case "$rel" in *unsigned*) echo "== Tanda tangan rilis: dilewati (APK rilis tidak bertanda tangan; set BYREMOTE_KEYSTORE* untuk rilis bertanda tangan)"; echo;; *) gate "Tanda tangan APK rilis valid dan bukan kunci debug" "$here/verify-signing.sh" "$rel" --release;; esac
gate "R8 tidak membuang field protobuf; nama tidak diaburkan"  python3 "$here/check-r8-proto.py" "$dbg" "$rel"
gate "Ukuran APK rilis (batas keras 15 MB dan baseline +10%)"   "$here/check-apk-size.sh" "$rel"
gate "Lisensi dependensi runtime + NOTICE"                 python3 "$here/check-licenses.py"
exit "$fail"
