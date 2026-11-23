#!/usr/bin/env bash
# Menjalankan semua gerbang audit yang membutuhkan APK rilis (M7). Prasyarat: `./gradlew :app:assembleDebug :app:assembleRelease`.
# Pemakaian: audit-release.sh [apk-rilis] [apk-debug]. Keluar non-nol bila ada gerbang yang gagal; tiap gerbang tetap dijalankan.
set -uo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
rel="${1:-$here/../app/build/outputs/apk/release/app-release-unsigned.apk}"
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
gate "R8 tidak membuang field protobuf; nama tidak diaburkan"  python3 "$here/check-r8-proto.py" "$dbg" "$rel"
gate "Ukuran APK rilis (batas keras 8 MB dan baseline +10%)"   "$here/check-apk-size.sh" "$rel"
gate "Lisensi dependensi runtime + NOTICE"                 python3 "$here/check-licenses.py"
exit "$fail"
