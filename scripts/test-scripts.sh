#!/usr/bin/env bash
# Menguji skrip audit dengan fixture baik/buruk: skrip harus GAGAL pada input buruk (termasuk upaya melewati) dan LULUS pada input baik.
set -uo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
fail=0; n=0
expect() { # deskripsi rc-harapan perintah...
  local d="$1" want="$2"; shift 2; n=$((n+1))
  "$@" >/dev/null 2>&1; local rc=$?
  if { [ "$want" = 0 ] && [ $rc -ne 0 ]; } || { [ "$want" = nonzero ] && [ $rc -eq 0 ]; }; then echo "GAGAL: $d (rc=$rc, harapan $want)"; fail=1; fi
}
# ---- check-permissions
mk() { printf "$1" > "$T/$2"; }
mk "uses-permission: name='android.permission.INTERNET'\n" perm_ok.txt
mk "uses-permission: name='android.permission.INTERNET'\nuses-permission: name='android.permission.CAMERA'\n" perm_bad.txt
mk "uses-permission: name='id.byremote.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'\n" perm_own.txt
mk "uses-permission: name='evil.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'\n" perm_spoof.txt
mk "uses-permission-sdk-m: name='android.permission.READ_SMS'\n" perm_sdkm.txt
mk "permission: name='com.evil.CUSTOM'\n" perm_custom.txt
expect "izin sah lulus" 0 "$here/check-permissions.sh" --from-file "$T/perm_ok.txt"
expect "izin internal paket sendiri lulus" 0 "$here/check-permissions.sh" --from-file "$T/perm_own.txt"
expect "izin di luar daftar gagal" nonzero "$here/check-permissions.sh" --from-file "$T/perm_bad.txt"
expect "izin berakhiran DYNAMIC_RECEIVER milik paket lain gagal" nonzero "$here/check-permissions.sh" --from-file "$T/perm_spoof.txt"
expect "uses-permission-sdk-m terlarang gagal" nonzero "$here/check-permissions.sh" --from-file "$T/perm_sdkm.txt"
expect "izin kustom terdeklarasi gagal" nonzero "$here/check-permissions.sh" --from-file "$T/perm_custom.txt"
# ---- audit-deps
d="$T/deps"; mkdir -p "$d/good" "$d/fb" "$d/ph" "$d/files" "$d/aar" "$d/empty" "$d/space dir"
echo 'implementation("androidx.room:room-runtime:1")' > "$d/good/build.gradle.kts"
echo 'implementation("com.google.firebase:firebase-analytics:1")' > "$d/fb/build.gradle.kts"
echo 'implementation("com.posthog:posthog-android:1")' > "$d/ph/build.gradle.kts"
echo 'implementation(files("libs/x.aar"))' > "$d/files/build.gradle.kts"
echo 'implementation("a:b:1")' > "$d/aar/build.gradle.kts"; touch "$d/aar/tracker.aar"
echo 'implementation("com.mixpanel:mixpanel:1")' > "$d/space dir/build.gradle.kts"
expect "dependensi bersih lulus" 0 "$here/audit-deps.sh" "$d/good"
expect "firebase gagal" nonzero "$here/audit-deps.sh" "$d/fb"
expect "posthog gagal" nonzero "$here/audit-deps.sh" "$d/ph"
expect "files() gagal" nonzero "$here/audit-deps.sh" "$d/files"
expect ".aar di repo gagal" nonzero "$here/audit-deps.sh" "$d/aar"
expect "jalur berspasi tetap dipindai" nonzero "$here/audit-deps.sh" "$d/space dir"
expect "tanpa berkas build = gagal (bukan OK palsu)" nonzero "$here/audit-deps.sh" "$d/empty"
# ---- check-ir-provenance
ir="$T/ir"; mkdir -p "$ir/tv" "$ir/LICENSES"; echo data > "$ir/tv/a.ir"; echo MIT > "$ir/LICENSES/l.txt"; echo r > "$ir/README.md"
sha="$(sha256sum "$ir/tv/a.ir" | cut -d' ' -f1)"
good="{\"tv/a.ir\":{\"source\":\"https://x\",\"path\":\"p\",\"commit\":\"abcdef1\",\"license\":\"MIT\",\"sha256\":\"$sha\"}}"
echo "$good" > "$ir/PROVENANCE.json"
expect "provenance lengkap lulus" 0 python3 "$here/check-ir-provenance.py" "$ir"
echo "${good/MIT/GPL-3.0}" > "$ir/PROVENANCE.json"; expect "lisensi tak diizinkan gagal" nonzero python3 "$here/check-ir-provenance.py" "$ir"
echo "${good/abcdef1/zzz}" > "$ir/PROVENANCE.json"; expect "commit bukan hash gagal" nonzero python3 "$here/check-ir-provenance.py" "$ir"
echo "${good/$sha/0000}" > "$ir/PROVENANCE.json"; expect "sha256 tak cocok gagal" nonzero python3 "$here/check-ir-provenance.py" "$ir"
echo "$good" > "$ir/PROVENANCE.json"; echo x > "$ir/tv/b.ir"; expect "berkas tanpa entri gagal" nonzero python3 "$here/check-ir-provenance.py" "$ir"; rm "$ir/tv/b.ir"
echo x > "$ir/LICENSES/evil.ir"; expect "berkas IR terselip di LICENSES gagal" nonzero python3 "$here/check-ir-provenance.py" "$ir"; rm "$ir/LICENSES/evil.ir"
mkdir -p "$ir/tv/sub"; echo x > "$ir/tv/sub/README.md"; expect "README.md di subfolder bukan pengecualian" nonzero python3 "$here/check-ir-provenance.py" "$ir"; rm -r "$ir/tv/sub"
expect "direktori tidak ada gagal" nonzero python3 "$here/check-ir-provenance.py" "$T/tidak-ada"
# ---- audit-forbidden-patterns
p="$T/prod"; mkdir -p "$p/m/src/main/kotlin" "$p/m/src/test/kotlin"
echo 'class A { fun f(x: String?) = 1 }' > "$p/m/src/main/kotlin/ok.kt"
expect "kode bersih lulus" 0 "$here/audit-forbidden-patterns.sh" "$p"
for bad in 'val a = x!!.length' 'val s = GlobalScope.launch {}' 'fun f() { Thread.sleep(5) }' 'fun f() { try { g() } catch (e: Exception) { } }' 'fun f(e: Exception) { e.printStackTrace() }' 'fun f() { Log.d("t","m") }' 'val t = object : X509TrustManager { }' 'fun checkServerTrusted(c: Array<X>, a: String) {}' '// TODO perbaiki nanti\nval x = 1; // TODO'; do
  printf "$bad\n" > "$p/m/src/main/kotlin/bad.kt"; expect "pola terlarang terdeteksi: $bad" nonzero "$here/audit-forbidden-patterns.sh" "$p"
done
rm "$p/m/src/main/kotlin/bad.kt"; echo 'val x = a!!' > "$p/m/src/test/kotlin/t.kt"
expect "pola di kode tes diabaikan" 0 "$here/audit-forbidden-patterns.sh" "$p"
echo 'val x = 1 // TODO(Q-16): ok' > "$p/m/src/main/kotlin/id.kt"; expect "TODO ber-ID diizinkan" 0 "$here/audit-forbidden-patterns.sh" "$p"
[ "$fail" = 0 ] && echo "OK: $n skenario skrip lulus." || { echo "ADA SKENARIO GAGAL"; exit 1; }
