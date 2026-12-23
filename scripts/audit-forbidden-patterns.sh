#!/usr/bin/env bash
# AGENT_PROMPT §9.4: pola terlarang pada kode produksi (src/main). Gagal bila ada temuan. Pemakaian: [akar-repo]
set -uo pipefail
root="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
mapfile -d '' files < <(find "$root" -type f -name '*.kt' -path '*/src/main/*' -not -path '*/build/*' -not -path "$root/.claude/*" -print0)
[ "${#files[@]}" -gt 0 ] || { echo "GAGAL: tidak ada berkas produksi ditemukan di $root"; exit 2; }
bad=0
check() { # deskripsi regex
  local hits; hits="$(grep -nE "$2" "${files[@]}" 2>/dev/null | grep -v '^\S*:[0-9]*:\s*\(//\|\*\|/\*\)' || true)"
  if [ -n "$hits" ]; then echo "TERLARANG ($1):"; echo "$hits" | sed "s#$root/##"; bad=1; fi
}
check '!! (operator)'            '[]A-Za-z0-9_)]!!([^=]|$)'
check 'GlobalScope'              'GlobalScope'
check 'Thread.sleep'             'Thread\.sleep'
check 'receiver NOT_EXPORTED (siaran Bluetooth tidak sampai)' 'RECEIVER_NOT_EXPORTED'
check 'catch kosong'             'catch \([^)]*\)\s*\{\s*\}'
check 'printStackTrace'          'printStackTrace'
check 'Log.* / println'          '(\bLog\.[dviwe]\(|\bprintln\()'
check 'runBlocking di produksi'  '\brunBlocking\b'
check 'TrustManager permisif'    'object\s*:\s*X509(Extended)?TrustManager|TrustAllCerts|ALLOW_ALL_HOSTNAME|checkServerTrusted\([^)]*\)[^{=]*(\{\s*\}|=\s*Unit)'
# Pola yang memicu heuristik antivirus/Play Protect atau dianggap berbahaya oleh aplikasi lain (docs/security-posture.md).
check 'eksekusi proses/shell'    '\.getRuntime\s*\(|\bRuntime\s*\.\s*getRuntime|ProcessBuilder\s*\('
check 'pemuat kode dinamis'      '\b(DexClassLoader|PathClassLoader|InMemoryDexClassLoader)\b|System\.load(Library)?\('
check 'WebView JS bridge'        'addJavascriptInterface|setJavaScriptEnabled'
check 'overlay/aksesibilitas'    'SYSTEM_ALERT_WINDOW|TYPE_APPLICATION_OVERLAY|AccessibilityService|ACTION_ACCESSIBILITY_SETTINGS'
check 'enumerasi aplikasi'       'getInstalledPackages|getInstalledApplications|QUERY_ALL_PACKAGES'
check 'pengenal perangkat'       'getSerial\s*\(|getDeviceId\s*\(|getImei\s*\(|[Aa][Nn][Dd][Rr][Oo][Ii][Dd]_[Ii][Dd]'
check 'baca clipboard'           'primaryClip|getPrimaryClip|addPrimaryClipChangedListener'
check 'pasang paket/akar'        'REQUEST_INSTALL_PACKAGES|PackageInstaller|"su"|/system/bin/su'
check 'TODO/FIXME tanpa ID'      '(TODO|FIXME)([^(]|$)'
[ "$bad" = 0 ] && echo "OK: tidak ada pola terlarang di ${#files[@]} berkas produksi." || exit 1
