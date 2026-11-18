#!/usr/bin/env bash
# Mencetak izin APK dan gagal bila ada yang di luar scripts/allowed-permissions.txt.
# Pemakaian: check-permissions.sh <apk>   atau   check-permissions.sh --from-file <keluaran aapt2 dump permissions>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
if [ "${1:-}" = "--from-file" ]; then dump="$(cat "$2")"; else
  aapt2="${AAPT2:-$(ls "${ANDROID_HOME:-/opt/android-sdk}"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -1)}"
  [ -x "$aapt2" ] || { echo "aapt2 tidak ditemukan (set AAPT2 atau ANDROID_HOME)"; exit 2; }
  dump="$("$aapt2" dump permissions "${1:?apk}")"
fi
found="$(printf '%s\n' "$dump" | sed -nE "s/^uses-permission(-sdk-23)?: name='([^']+)'.*/\2/p" | sort -u)"
echo "Izin pada APK:"; printf '  %s\n' $found
bad=0
for p in $found; do
  # androidx.core menambah izin internal <paket>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; itu bukan izin sistem.
  case "$p" in *.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) continue;; esac
  grep -qxF "$p" <(grep -vE '^\s*(#|$)' "$here/allowed-permissions.txt") || { echo "TERLARANG: $p"; bad=1; }
done
[ "$bad" = 0 ] && echo "OK: semua izin ada di daftar." || exit 1
