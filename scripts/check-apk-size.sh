#!/usr/bin/env bash
# Gerbang ukuran APK rilis (M7): gagal bila > batas keras (15.000.000 byte; keputusan pemilik menaikkan H-05 demi database AC SmartIR) atau > baseline +10%.
# Pemakaian: check-apk-size.sh <apk> [berkas-baseline]      atau      check-apk-size.sh --size <byte> [berkas-baseline]
# Baseline = bilangan bulat byte di scripts/apk-size-baseline.txt. Naikkan baseline hanya dengan alasan tertulis (commit terpisah).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
HARD_MAX="${HARD_MAX_BYTES:-15000000}"
if [ "${1:-}" = "--size" ]; then size="${2:?byte}"; shift 2; else
  apk="${1:?apk atau --size}"; shift
  [ -f "$apk" ] || { echo "GAGAL: APK tidak ada: $apk"; exit 2; }
  size="$(wc -c < "$apk" | tr -d ' ')"
fi
base_file="${1:-$here/apk-size-baseline.txt}"
[ -f "$base_file" ] || { echo "GAGAL: baseline tidak ada: $base_file"; exit 2; }
baseline="$(tr -d ' \n\r' < "$base_file")"
case "$baseline$size" in *[!0-9]*|"") echo "GAGAL: baseline/ukuran bukan bilangan bulat ($baseline / $size)"; exit 2;; esac
limit=$(( baseline + baseline / 10 ))
echo "ukuran=$size baseline=$baseline batas+10%=$limit batas_keras=$HARD_MAX"
fail=0
[ "$size" -le "$HARD_MAX" ] || { echo "GAGAL: melebihi batas keras $HARD_MAX byte (H-05)"; fail=1; }
[ "$size" -le "$limit" ] || { echo "GAGAL: melebihi baseline +10% ($limit byte)"; fail=1; }
[ "$fail" = 0 ] && echo "OK: ukuran dalam batas."
exit "$fail"
