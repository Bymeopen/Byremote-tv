#!/usr/bin/env bash
# Memeriksa tanda tangan APK dengan apksigner: skema v2/v3 valid, sidik jari sertifikat, SHA-256 berkas.
# Pemakaian: verify-signing.sh <apk> [--release]
#   --release: gagal bila APK tidak ditandatangani atau ditandatangani kunci debug Android (APK rilis tidak boleh memakai kunci publik).
# Tanpa --release: APK debug boleh memakai kunci debug, tetapi tanda tangan harus valid dan sidiknya dicetak (untuk dibandingkan dengan signing/README.md).
set -uo pipefail
apk="${1:-}"; mode="${2:-}"
[ -f "$apk" ] || { echo "GAGAL: APK tidak ada: ${apk:-<kosong>}"; exit 2; }
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$(sed -n 's/^sdk.dir=//p' "$(dirname "$0")/../local.properties" 2>/dev/null)}}"
signer="$(ls -d "$sdk"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)"
[ -x "$signer" ] || signer="$(command -v apksigner || true)"
[ -x "$signer" ] || { echo "GAGAL: apksigner tidak ditemukan (set ANDROID_HOME)"; exit 2; }
out="$("$signer" verify --verbose --print-certs "$apk" 2>&1)"; rc=$?
if [ "$rc" -ne 0 ]; then
  if [ "$mode" = "--release" ] && echo "$out" | grep -qiE "no signers|not signed|Missing META-INF"; then echo "GAGAL: APK rilis tidak ditandatangani"; exit 1; fi
  echo "GAGAL: tanda tangan tidak valid"; echo "$out" | grep -v '^Picked up' | head -5; exit 1
fi
v2="$(echo "$out" | grep -c 'v2 scheme.*true')"; v3="$(echo "$out" | grep -c 'v3 scheme.*true')"
[ "$((v2 + v3))" -ge 1 ] || { echo "GAGAL: tidak ada skema tanda tangan v2/v3 yang valid (minSdk 28 mensyaratkan v2+)"; exit 1; }
dn="$(echo "$out" | sed -n 's/^Signer #1 certificate DN: //p' | head -1)"
sha="$(echo "$out" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p' | head -1)"
echo "Tanda tangan valid (v2=$v2 v3=$v3). Sertifikat: $dn"
echo "SHA-256 sertifikat: $sha"
echo "SHA-256 berkas:     $(sha256sum "$apk" | cut -d' ' -f1)"
if [ "$mode" = "--release" ] && echo "$dn" | grep -q "CN=Android Debug"; then echo "GAGAL: APK rilis ditandatangani kunci debug Android"; exit 1; fi
echo "OK"
