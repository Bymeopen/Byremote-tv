#!/usr/bin/env bash
# Gagal bila build/katalog menyebut SDK analitik, iklan, atau crash-reporting, atau memuat biner lokal tak terperiksa
# (FR-SEC-001, NFR-PRV-01). Pemakaian: [akar-repo]
set -uo pipefail
root="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
pattern='firebase|crashlytics|google-services|play-services-(ads|analytics|measurement|tagmanager)|admob|appsflyer|adjust\.com|com\.adjust|mixpanel|amplitude|sentry|bugsnag|flurry|segment\.analytics|facebook\.android|applovin|unity3d\.ads|ironsource|onesignal|datadog|newrelic|instabug|appcenter|posthog|matomo|countly|branch\.io|kochava|singular|leakcanary|com\.google\.android\.gms:play-services-base'
mapfile -d '' files < <(find "$root" -type f \( -name '*.gradle.kts' -o -name '*.gradle' -o -name '*.toml' -o -name '*.properties' -o -name '*.lockfile' -o -name 'AndroidManifest.xml' -o -name 'settings.gradle*' \) -not -path '*/build/*' -not -path '*/.gradle/*' -not -path "$root/.claude/*" -print0)
[ "${#files[@]}" -gt 0 ] || { echo "GAGAL: tidak ada berkas build ditemukan di $root (pemeriksaan tidak bermakna)"; exit 2; }
bad=0
if grep -nEi "$pattern" "${files[@]}"; then echo "GAGAL: dependensi terlarang di atas."; bad=1; fi
# Biner lokal melewati pemeriksaan di atas (firebase bisa masuk lewat .aar).
if grep -nE 'files\(|fileTree\(' "${files[@]}" | grep -v '^\S*gradle-wrapper' ; then echo "GAGAL: dependensi berkas lokal (files()/fileTree()) tidak diperbolehkan."; bad=1; fi
if find "$root" \( -name '*.aar' -o -name '*.jar' \) -not -path '*/build/*' -not -path '*/.gradle/*' -not -path '*/gradle/wrapper/*' -not -path "$root/.claude/*" | grep -q .; then
  echo "GAGAL: ada berkas .aar/.jar di repo:"; find "$root" \( -name '*.aar' -o -name '*.jar' \) -not -path '*/build/*' -not -path '*/.gradle/*' -not -path '*/gradle/wrapper/*' -not -path "$root/.claude/*"; bad=1
fi
[ "$bad" = 0 ] && echo "OK: tidak ada dependensi analitik/iklan/crash-reporting (${#files[@]} berkas dipindai)." || exit 1
