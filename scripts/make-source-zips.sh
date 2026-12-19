#!/usr/bin/env bash
# Zip sumber untuk cadangan di luar sesi: (1) seluruh proyek Byremote (sudah memuat Probe), (2) Probe mandiri.
# Hanya berkas yang dilacak git (tanpa kunci/keystore, build, dist). Keluaran: dist/*.zip
set -euo pipefail
cd "$(dirname "$0")/.."
code=$(cat app/debug-version-code.txt)
pv=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' hidprobe/build.gradle.kts | head -1)
mkdir -p dist
full="dist/byremote-tv-source-$code.zip"
# Hanya berkas TERLACAK (tanpa --others: berkas tak terlacak seperti .claude/, local.properties, keystore tidak ikut).
git ls-files -z -- . ':!dist' ':!.claude' ':!local.properties' ':!*.keystore' ':!*.jks' | xargs -0 zip -q -X "$full"
# Probe mandiri: hidprobe + driver-bthid + controller + core-protocol (dependensi transitifnya) + wrapper + berkas akar, settings khusus dua modul.
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
root="$tmp/hidprobe-$pv-source"; mkdir -p "$root"
git ls-files -z -- hidprobe driver-bthid controller core-protocol gradle gradlew gradlew.bat build.gradle.kts gradle.properties LICENSE NOTICE LICENSES | xargs -0 -I{} cp --parents {} "$root"
printf 'pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\ndependencyResolutionManagement { repositories { google(); mavenCentral() } }\nrootProject.name = "hidprobe"\ninclude(":core-protocol")\ninclude(":controller")\ninclude(":driver-bthid")\ninclude(":hidprobe")\n' > "$root/settings.gradle.kts"
(cd "$tmp" && zip -q -r -X "$OLDPWD/dist/hidprobe-$pv-source.zip" "hidprobe-$pv-source")
ls -la "$full" "dist/hidprobe-$pv-source.zip"
