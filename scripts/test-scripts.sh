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
for bad in 'val a = x!!.length' 'val s = GlobalScope.launch {}' 'fun f() { Thread.sleep(5) }' 'fun f() { try { g() } catch (e: Exception) { } }' 'fun f(e: Exception) { e.printStackTrace() }' 'fun f() { Log.d("t","m") }' 'val t = object : X509TrustManager { }' 'fun f() { Runtime.getRuntime().exec("ls") }' 'val c = DexClassLoader(a,b,c,d)' 'fun f(w: W) { w.addJavascriptInterface(o, "x") }' 'val o = TYPE_APPLICATION_OVERLAY' 'fun f(p: P) = p.getInstalledPackages(0)' 'val id = Settings.Secure.ANDROID_ID' 'fun f(c: C) = c.primaryClip' 'val r = Runtime . getRuntime()' 'val b = ProcessBuilder ("ls")' 'val id = "android_id"' 'fun f(c: C) = c.addPrimaryClipChangedListener(l)' 'fun checkServerTrusted(c: Array<X>, a: String) {}' '// TODO perbaiki nanti\nval x = 1; // TODO'; do
  printf "$bad\n" > "$p/m/src/main/kotlin/bad.kt"; expect "pola terlarang terdeteksi: $bad" nonzero "$here/audit-forbidden-patterns.sh" "$p"
done
rm "$p/m/src/main/kotlin/bad.kt"; echo 'val x = a!!' > "$p/m/src/test/kotlin/t.kt"
expect "pola di kode tes diabaikan" 0 "$here/audit-forbidden-patterns.sh" "$p"
echo 'val x = 1 // TODO(Q-16): ok' > "$p/m/src/main/kotlin/id.kt"; expect "TODO ber-ID diizinkan" 0 "$here/audit-forbidden-patterns.sh" "$p"
mkdir -p "$p/.claude/worktrees/x/m/src/main/kotlin"; echo 'val y = a!!.b' > "$p/.claude/worktrees/x/m/src/main/kotlin/bad.kt"
expect ".claude/ dikecualikan dari audit pola terlarang" 0 "$here/audit-forbidden-patterns.sh" "$p"
# ---- check-apk-size
echo 1000000 > "$T/base.txt"
expect "ukuran di dalam batas lulus" 0 "$here/check-apk-size.sh" --size 1100000 "$T/base.txt"
expect "ukuran sama dengan baseline lulus" 0 "$here/check-apk-size.sh" --size 1000000 "$T/base.txt"
expect "ukuran > baseline+10% gagal" nonzero "$here/check-apk-size.sh" --size 1100001 "$T/base.txt"
echo 16000000 > "$T/base_big.txt"
expect "ukuran > batas keras 15 MB gagal walau di bawah baseline+10%" nonzero "$here/check-apk-size.sh" --size 15500000 "$T/base_big.txt"
expect "baseline tidak ada gagal" nonzero "$here/check-apk-size.sh" --size 1 "$T/tidak-ada.txt"
echo "abc" > "$T/base_bad.txt"; expect "baseline bukan angka gagal" nonzero "$here/check-apk-size.sh" --size 1 "$T/base_bad.txt"
expect "APK tidak ada gagal" nonzero "$here/check-apk-size.sh" "$T/tidak-ada.apk" "$T/base.txt"
head -c 900000 /dev/zero > "$T/fake.apk"; expect "APK nyata (berkas) dalam batas lulus" 0 "$here/check-apk-size.sh" "$T/fake.apk" "$T/base.txt"
# ---- check-log-events
l="$T/logs"; mkdir -p "$l/m/src/main/kotlin" "$l/m/src/test/kotlin"
printf 'class A(val log: L) { fun f() { log.log("channel_failed", mapOf("ch" to 1)) } }\n' > "$l/m/src/main/kotlin/ok.kt"
expect "log dengan nama literal valid lulus" 0 python3 "$here/check-log-events.py" "$l"
printf 'class B(val log: L?) { fun f() { log?.log("tls_connected", mapOf("ms" to 5, "protocol" to "TLSv1.3")) } }\n' > "$l/m/src/main/kotlin/ok2.kt"
expect "log aman-null dengan field sah lulus" 0 python3 "$here/check-log-events.py" "$l"; rm "$l/m/src/main/kotlin/ok2.kt"
for bad in 'fun f(n: String) { log.log(n) }' 'fun f(n: String) { log?.log(n) }' 'fun f() { log?.log("ok_nama", mapOf("m" to e.message)) }' 'fun f() { log.log("ok_nama", mapOf("keycode" to 1)) }' 'fun f() { diag?.log("ok_nama", mapOf("pinned" to true)) }' 'fun f(n: String) { log.log("a_$n") }' 'fun f() { log.log("Nama Dengan Spasi") }' 'fun f() { log.log("ok_nama", mapOf("m" to e.message)) }' 'fun f() { log.log("ok_nama", mapOf("m" to x.toString())) }' 'fun f() { log.log("a" + "b") }' 'fun f() { log.log("ok_nama", mapOf("m" to e.stackTraceToString())) }'; do
  printf "$bad\n" > "$l/m/src/main/kotlin/bad.kt"; expect "log berbahaya terdeteksi: $bad" nonzero python3 "$here/check-log-events.py" "$l"
done
rm "$l/m/src/main/kotlin/bad.kt"; echo 'fun f(n: String) { log.log(n) }' > "$l/m/src/test/kotlin/t.kt"
expect "log dinamis di kode tes diabaikan" 0 python3 "$here/check-log-events.py" "$l"
printf '// log.log(x)\nfun f() {}\n' > "$l/m/src/main/kotlin/c.kt"; expect "komentar diabaikan" 0 python3 "$here/check-log-events.py" "$l"
expect "tanpa berkas produksi gagal" nonzero python3 "$here/check-log-events.py" "$T/tidak-ada"
# ---- check-r8-proto (fixture keluaran dexdump)
dx() { # kelas super field... -> blok dexdump ringkas
  local cls="$1" sup="$2"; shift 2
  printf "  Class descriptor  : '%s'\n  Superclass        : '%s'\n  Instance fields   -\n" "$cls" "$sup"
  local i=0; for f in "$@"; do printf "    #%d              : (in %s)\n      name          : '%s'\n      type          : 'I'\n" "$i" "$cls" "$f"; i=$((i+1)); done
  printf "  Direct methods    -\n"
}
M='Lcom/google/protobuf/GeneratedMessageLite;'; E='Ljava/lang/Enum;'; P='Lcom/google/polo/wire/protobuf/PoloProto$'
base() { dx 'Lremote/Remotemessage$RemoteMessage;' "$M" a_ b_; dx 'Lremote/Remotemessage$RemoteKeyInject;' "$M" keyCode_ direction_; dx "${P}OuterMessage;" "$M" x_; dx "${P}PairingRequest;" "$M" y_; dx "${P}Secret;" "$M" z_; dx 'Lid/byremote/tv/Main;' 'Ljava/lang/Object;' f; }
base > "$T/r8_debug.txt"; { base; dx 'Lremote/Remotemessage$Unused;' "$M" u_; dx "${P}Options\$RoleType;" "$E" value; } > "$T/r8_debug_extra.txt"
base > "$T/r8_ok.txt"
expect "R8 menjaga field pesan lulus" 0 python3 "$here/check-r8-proto.py" --from-dumps "$T/r8_debug.txt" "$T/r8_ok.txt"
expect "kelas tak terpakai dibuang utuh lulus; field enum boleh hilang" 0 python3 "$here/check-r8-proto.py" --from-dumps "$T/r8_debug_extra.txt" "$T/r8_ok.txt"
{ dx 'Lremote/Remotemessage$RemoteMessage;' "$M" a_; dx 'Lremote/Remotemessage$RemoteKeyInject;' "$M" keyCode_ direction_; dx "${P}OuterMessage;" "$M" x_; dx "${P}PairingRequest;" "$M" y_; dx "${P}Secret;" "$M" z_; dx 'Lid/byremote/tv/Main;' 'Ljava/lang/Object;' f; } > "$T/r8_missing_field.txt"
expect "field pesan dibuang R8 gagal" nonzero python3 "$here/check-r8-proto.py" --from-dumps "$T/r8_debug.txt" "$T/r8_missing_field.txt"
{ dx 'Lremote/Remotemessage$RemoteMessage;' "$M" a_ b_; dx "${P}OuterMessage;" "$M" x_; dx "${P}PairingRequest;" "$M" y_; dx "${P}Secret;" "$M" z_; dx 'Lid/byremote/tv/Main;' 'Ljava/lang/Object;' f; } > "$T/r8_missing_class.txt"
expect "kelas wajib dibuang R8 gagal" nonzero python3 "$here/check-r8-proto.py" --from-dumps "$T/r8_debug.txt" "$T/r8_missing_class.txt"
{ dx 'La/a;' "$M" a_ b_; dx 'La/b;' 'Ljava/lang/Object;' f; } > "$T/r8_obf.txt"
expect "nama aplikasi diaburkan gagal" nonzero python3 "$here/check-r8-proto.py" --from-dumps "$T/r8_debug.txt" "$T/r8_obf.txt"
expect "argumen salah gagal" nonzero python3 "$here/check-r8-proto.py"
# ---- check-manifest (fixture keluaran aapt2)
A='http://schemas.android.com/apk/res/android'
mkman() { # dir allowBackup extra-komponen
  local d="$1"; mkdir -p "$d"
  { echo "N: android=$A (line=2)"; echo "  E: manifest (line=2)"; echo "    E: application (line=4)"
    echo "      A: $A:allowBackup(0x01010280)=$2"; [ "${NOTHEME:-0}" = 1 ] || echo "      A: $A:theme(0x01010000)=@0x7f0c0000"; echo "      A: $A:fullBackupContent(0x010104eb)=@0x7f0b0000"; echo "      A: $A:dataExtractionRules(0x0101063e)=@0x7f0b0001"
    echo "        E: activity (line=6)"; echo "          A: $A:name(0x01010003)=\"id.byremote.tv.MainActivity\" (Raw: \"id.byremote.tv.MainActivity\")"; echo "          A: $A:exported(0x01010010)=true"
    echo "        E: service (line=9)"; echo "          A: $A:name(0x01010003)=\"id.byremote.tv.service.RemoteTileService\" (Raw: \"x\")"; echo "          A: $A:permission(0x01010006)=\"android.permission.BIND_QUICK_SETTINGS_TILE\" (Raw: \"x\")"; echo "          A: $A:exported(0x01010010)=true"
    printf "%b" "$3"; } > "$d/manifest.txt"
  printf '    resource 0x7f0b0000 xml/backup_rules\n      () (file) res/Qq.xml type=XML\n    resource 0x7f0b0001 xml/data_extraction_rules\n      () (file) res/4j.xml type=XML\n' > "$d/resources.txt"
}
excl() { for dm in "$@"; do printf '      E: exclude (line=3)\n        A: domain="%s" (Raw: "%s")\n' "$dm" "$dm"; done; }
mkrules() { # dir cloud-domains transfer-domains full-domains
  { echo '  E: full-backup-content (line=2)'; excl $4; } > "$1/res_Qq.xml.txt"
  { echo '  E: data-extraction-rules (line=2)'; echo '    E: cloud-backup (line=3)'; excl $2; echo '    E: device-transfer (line=9)'; excl $3; } > "$1/res_4j.xml.txt"
}
ALL="root file database sharedpref external"
mkman "$T/man_ok" false ""; mkrules "$T/man_ok" "$ALL" "$ALL" "$ALL"
expect "manifest dengan backup penuh dikecualikan lulus" 0 python3 "$here/check-manifest.py" --from-dir "$T/man_ok"
NOTHEME=1 mkman "$T/man_nt" false ""; mkrules "$T/man_nt" "$ALL" "$ALL" "$ALL"
expect "aplikasi tanpa android:theme gagal (ActionBar bawaan)" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_nt"
mkman "$T/man_bk" true ""; mkrules "$T/man_bk" "$ALL" "$ALL" "$ALL"
expect "allowBackup=true gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_bk"
mkman "$T/man_c" false ""; mkrules "$T/man_c" "root file database sharedpref" "$ALL" "$ALL"
expect "cloud-backup tanpa 'external' gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_c"
mkman "$T/man_t" false ""; mkrules "$T/man_t" "$ALL" "root file" "$ALL"
expect "device-transfer kurang domain gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_t"
mkman "$T/man_f" false ""; mkrules "$T/man_f" "$ALL" "$ALL" "file database"
expect "fullBackupContent kurang domain gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_f"
mkman "$T/man_inc" false ""; mkrules "$T/man_inc" "$ALL" "$ALL" "$ALL"; printf '      E: include (line=20)\n        A: domain="file" (Raw: "file")\n' >> "$T/man_inc/res_4j.xml.txt"
expect "aturan memakai <include> gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_inc"
mkman "$T/man_x" false "        E: service (line=12)\n          A: $A:name(0x01010003)=\"id.byremote.tv.service.Evil\" (Raw: \"x\")\n          A: $A:exported(0x01010010)=true\n"; mkrules "$T/man_x" "$ALL" "$ALL" "$ALL"
expect "komponen exported tak diizinkan gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_x"
mkman "$T/man_np" false ""; mkrules "$T/man_np" "$ALL" "$ALL" "$ALL"; sed -i 's#="android.permission.BIND_QUICK_SETTINGS_TILE"#="android.permission.NONE"#' "$T/man_np/manifest.txt"
expect "tile exported tanpa izin BIND gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_np"
mkman "$T/man_dbg" false ""; mkrules "$T/man_dbg" "$ALL" "$ALL" "$ALL"; sed -i "s#^      A: $A:allowBackup.*#&\n      A: $A:debuggable(0x0101000f)=true#" "$T/man_dbg/manifest.txt"
expect "debuggable gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_dbg"
mkman "$T/man_nr" false ""; rm -f "$T/man_nr/res_4j.xml.txt"; mkrules "$T/man_nr" "$ALL" "$ALL" "$ALL"; rm "$T/man_nr/res_4j.xml.txt"
expect "berkas aturan ekstraksi tidak ditemukan gagal" nonzero python3 "$here/check-manifest.py" --from-dir "$T/man_nr"
# ---- check-licenses (POM palsu di gradle-home palsu)
g="$T/gh/caches/modules-2/files-2.1"
mkpom() { # group artifact version isi-licenses
  local d="$g/$1/$2/$3/abc"; mkdir -p "$d"
  printf '<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion><groupId>%s</groupId><artifactId>%s</artifactId><version>%s</version>%s</project>\n' "$1" "$2" "$3" "$4" > "$d/$2-$3.pom"
}
lic() { printf '<licenses><license><name>%s</name></license></licenses>' "$1"; }
mkpom com.ok apache 1.0 "$(lic 'The Apache Software License, Version 2.0')"
mkpom com.ok bsd 2.0 "$(lic 'BSD-3-Clause')"
mkpom com.bad gpl 1.0 "$(lic 'GNU General Public License v3')"
mkpom com.bad none 1.0 ""
mkpom com.ok child 1.0 '<parent><groupId>com.ok</groupId><artifactId>apache</artifactId><version>1.0</version></parent>'
repo="$T/lrepo"; mkdir -p "$repo/docs" "$repo/scripts"
printf 'NOTICE: lihat docs/third-party-licenses.md. Komponen: bsd (BSD-3-Clause)\n' > "$repo/NOTICE"
lc() { python3 "$here/check-licenses.py" --repo "$repo" --gradle-home "$T/gh" --deps "$1" "${@:2}"; }
printf '+--- com.ok:apache:1.0\n+--- com.ok:bsd:2.0\n\\--- com.ok:child:1.0\n' > "$T/d_ok.txt"
lc "$T/d_ok.txt" --write >/dev/null 2>&1
expect "dependensi berlisensi diizinkan lulus setelah --write" 0 lc "$T/d_ok.txt"
printf '+--- com.ok:apache:1.0\n+--- com.bad:gpl:1.0\n' > "$T/d_gpl.txt"
expect "lisensi GPL gagal" nonzero lc "$T/d_gpl.txt" --write
printf '+--- com.bad:none:1.0\n' > "$T/d_none.txt"
expect "lisensi tidak terbaca gagal" nonzero lc "$T/d_none.txt" --write
printf '+--- com.ok:apache:1.0\n+--- com.missing:pom:9.9\n' > "$T/d_nopom.txt"
expect "POM tidak ada di cache gagal" nonzero lc "$T/d_nopom.txt" --write
printf '+--- com.bad:gpl:1.0\n' > "$T/d_ov.txt"; printf 'com.bad:gpl\tApache-2.0\talasan uji\n' > "$repo/scripts/license-overrides.txt"
expect "override tertulis meloloskan" 0 lc "$T/d_ov.txt" --write; rm "$repo/scripts/license-overrides.txt"
lc "$T/d_ok.txt" --write >/dev/null 2>&1; printf '+--- com.ok:apache:1.0\n+--- com.ok:bsd:2.0\n+--- com.ok:child:1.0\n+--- com.ok:apache:1.0 -> 1.0\n' > "$T/d_same.txt"
expect "dokumen sinkron lulus" 0 lc "$T/d_same.txt"
printf '+--- com.ok:apache:1.0\n' > "$T/d_drift.txt"
expect "dokumen tidak sinkron (dependensi berkurang) gagal" nonzero lc "$T/d_drift.txt"
printf 'tanpa rujukan\n' > "$repo/NOTICE"; expect "NOTICE tanpa rujukan dokumen gagal" nonzero lc "$T/d_ok.txt" --write
printf 'lihat docs/third-party-licenses.md\n' > "$repo/NOTICE"; expect "NOTICE tidak menyebut komponen non-Apache gagal" nonzero lc "$T/d_ok.txt" --write
printf '(c) only\n+--- com.ok:apache:1.0 (c)\n' > "$T/d_c.txt"; expect "baris constraint (c) tidak dihitung; daftar kosong gagal" nonzero lc "$T/d_c.txt" --write
# ---- mutate.py (harness sanity-mutation)
mt="$T/mut"; mkdir -p "$mt"; printf 'ALPHA\nBETA\nALPHA2\n' > "$mt/f.txt"
mj() { printf '[{"id":"%s","file":"f.txt","from":"%s","to":"%s","cmd":"%s"}]' "$1" "$2" "$3" "$4" > "$mt/m.json"; }
mj killed BETA XXXX 'grep -q BETA f.txt'
expect "mutan yang membuat tes gagal dinyatakan tertangkap (exit 0)" 0 python3 "$here/mutate.py" --root "$mt" --file "$mt/m.json"
mj survived BETA XXXX 'true'
expect "mutan yang lolos membuat skrip gagal" nonzero python3 "$here/mutate.py" --root "$mt" --file "$mt/m.json"
mj ambiguous ALPHA XXXX 'false'
expect "pola 'from' yang muncul lebih dari sekali dianggap rusak (gagal)" nonzero python3 "$here/mutate.py" --root "$mt" --file "$mt/m.json"
mj missing NOPE XXXX 'false'
expect "pola 'from' yang tidak ada dianggap rusak (gagal)" nonzero python3 "$here/mutate.py" --root "$mt" --file "$mt/m.json"
[ "$(cat "$mt/f.txt")" = "$(printf 'ALPHA\nBETA\nALPHA2')" ] || { echo "GAGAL: berkas tidak dipulihkan setelah mutasi"; fail=1; }; n=$((n+1))
printf '[{"id":"a","file":"f.txt","from":"BETA","to":"X","cmd":"false"},{"id":"b","file":"f.txt","from":"BETA","to":"X","cmd":"true"}]' > "$mt/two.json"
expect "--only memilih subset (hanya mutan yang tertangkap)" 0 python3 "$here/mutate.py" --root "$mt" --file "$mt/two.json" --only a
expect "tanpa --only, satu mutan lolos membuat gagal" nonzero python3 "$here/mutate.py" --root "$mt" --file "$mt/two.json"
expect "--list tidak menjalankan apa pun" 0 python3 "$here/mutate.py" --root "$mt" --file "$mt/two.json" --list
expect "mutations.json repo valid dan semua 'from' unik di berkasnya" 0 python3 - "$here" <<'PY'
import json, os, sys
here = sys.argv[1]; root = os.path.join(here, "..")
for m in json.load(open(os.path.join(here, "mutations.json"))):
    t = open(os.path.join(root, m["file"])).read()
    assert t.count(m["from"]) == 1, (m["id"], t.count(m["from"]))
PY
[ "$fail" = 0 ] && echo "OK: $n skenario skrip lulus." || { echo "ADA SKENARIO GAGAL"; exit 1; }
