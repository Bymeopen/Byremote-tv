#!/usr/bin/env bash
# AGENT_PROMPT §9.4: pola terlarang pada kode produksi (src/main). Gagal bila ada temuan. Pemakaian: [akar-repo]
set -uo pipefail
root="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
mapfile -d '' files < <(find "$root" -type f -name '*.kt' -path '*/src/main/*' -not -path '*/build/*' -print0)
[ "${#files[@]}" -gt 0 ] || { echo "GAGAL: tidak ada berkas produksi ditemukan di $root"; exit 2; }
bad=0
check() { # deskripsi regex
  local hits; hits="$(grep -nE "$2" "${files[@]}" 2>/dev/null | grep -v '^\S*:[0-9]*:\s*\(//\|\*\|/\*\)' || true)"
  if [ -n "$hits" ]; then echo "TERLARANG ($1):"; echo "$hits" | sed "s#$root/##"; bad=1; fi
}
check '!! (operator)'            '[]A-Za-z0-9_)]!!([^=]|$)'
check 'GlobalScope'              'GlobalScope'
check 'Thread.sleep'             'Thread\.sleep'
check 'catch kosong'             'catch \([^)]*\)\s*\{\s*\}'
check 'printStackTrace'          'printStackTrace'
check 'Log.* / println'          '(\bLog\.[dviwe]\(|\bprintln\()'
check 'runBlocking di produksi'  '\brunBlocking\b'
check 'TrustManager permisif'    'object\s*:\s*X509(Extended)?TrustManager|TrustAllCerts|ALLOW_ALL_HOSTNAME|checkServerTrusted\([^)]*\)[^{=]*(\{\s*\}|=\s*Unit)'
check 'TODO/FIXME tanpa ID'      '(TODO|FIXME)([^(]|$)'
[ "$bad" = 0 ] && echo "OK: tidak ada pola terlarang di ${#files[@]} berkas produksi." || exit 1
