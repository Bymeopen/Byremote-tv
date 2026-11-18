#!/usr/bin/env bash
# Gagal bila build/katalog menyebut SDK analitik, iklan, atau crash-reporting (FR-SEC-001, NFR-PRV-01).
set -euo pipefail
root="${1:-$(cd "$(dirname "$0")/.." && pwd)}"
pattern='firebase|crashlytics|google-services|play-services-ads|play-services-analytics|admob|appsflyer|adjust\.com|com\.adjust|mixpanel|amplitude|sentry|bugsnag|flurry|segment\.analytics|facebook\.android|applovin|unity3d\.ads|ironsource|onesignal|datadog|newrelic|instabug|appcenter'
files="$(find "$root" -type f \( -name '*.gradle.kts' -o -name '*.gradle' -o -name '*.toml' -o -name 'AndroidManifest.xml' \) -not -path '*/build/*' -not -path '*/.gradle/*')"
if [ -n "$files" ] && grep -nEi "$pattern" $files; then echo "GAGAL: dependensi terlarang di atas."; exit 1; fi
echo "OK: tidak ada dependensi analitik/iklan/crash-reporting."
