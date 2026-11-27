# Review lanjutan: build, keamanan, dokumen (perubahan sejak fa63c81, HEAD b794c4d)

Penelaah independen, hanya baca. Tidak ada kode/dokumen yang diubah, tidak ada commit/push. Uji destruktif (berkas versionCode hilang/rusak, clone bersih) dijalankan di salinan `/tmp/claude-0/clone`, bukan di repositori.
Status verifikasi: **[V]** = dijalankan/dibaca langsung dan terbukti; **[D]** = dugaan.

## Ringkasan gerbang kualitas (bagian 4)

| Gerbang | Hasil |
|---|---|
| `scripts/test-scripts.sh` | LULUS, 100 skenario [V] |
| `check-test-counts.py` | LULUS [V], tetapi rapuh (temuan P-6) |
| `gen-strings.py --check` | LULUS, 314 string [V] |
| `gen-icons.py --check` | LULUS [V] |
| `audit-forbidden-patterns.sh` | LULUS, 88 berkas [V] |
| `./gradlew :app:assembleDebug :app:assembleRelease` | LULUS di repositori ini (sudah up-to-date) [V]; GAGAL di clone bersih (K-1) |
| `audit-release.sh` | 6/6 LULUS [V] di mesin ini; akan gagal di mesin/CI lain (K-1) |
| `mutations.json` | semua `from` ada dan unik [V]; mutan tidak dijalankan oleh gerbang mana pun |
| Varian rilis | `versionCode=1 versionName=1.0.0-rc`, tidak terpengaruh [V] (`aapt2 dump badging` + `BuildConfig.java`) |
| Varian debug | `versionCode=2 versionName=0.0.1`; `BuildConfig.VERSION_NAME/VERSION_CODE` konsisten dengan APK [V] |

## KRITIS

### K-1. `signing/debug.keystore` tidak ada di git (di-ignore), sehingga build debug dan CI gagal di mesin lain [V]
- `.gitignore:7` berisi `*.keystore`. `git ls-files signing` hanya mengembalikan `signing/README.md`; `git log --all -- signing/debug.keystore` kosong: berkas tidak pernah masuk riwayat. Berkas hanya ada di mesin ini (dibuat 18 Nov 2026).
- `app/build.gradle.kts:41-43` menunjuk `rootProject.file("signing/debug.keystore")`.
- Skenario: `git clone` ke folder baru lalu `./gradlew :app:validateSigningDebug` menghasilkan `Keystore file '.../signing/debug.keystore' not found for signing config 'debug'` dan BUILD FAILED (direproduksi di `/tmp/claude-0/clone`). Akibatnya:
  - `.github/workflows/ci.yml:27` (`assembleDebug`) dan langkah `audit-release.sh` gagal di GitHub Actions (CI merah sejak commit ab255db/7bbc663).
  - `scripts/dist-debug.sh` gagal di mesin pemilik lain.
  - Tujuan yang dinyatakan di README ("tanda tangan yang SAMA di mesin mana pun, HP bisa memperbarui tanpa mencopot") tidak tercapai: mesin lain tidak bisa membangun, atau jika membuat keystore sendiri, tanda tangan berbeda sehingga HP menolak pembaruan dan pairing hilang bila dicopot.
- Perbaikan yang disarankan: `git add -f signing/debug.keystore` plus pengecualian di `.gitignore` (`!signing/debug.keystore`), atau ubah kebijakan dan dokumen. Pemilik perlu memutuskan karena menyangkut risiko K-2.

### K-2. `signing/README.md` dan `docs/security-posture.md` menyatakan hal yang salah tentang kunci debug, dan risikonya tidak dijelaskan [V]
- `signing/README.md:3-5` menulis "sengaja ada di repositori" dan "Kunci ini publik". Kenyataannya: tidak ada di repositori (K-1), dan ini bukan keystore debug bawaan Android yang terkenal, melainkan pasangan kunci RSA unik yang dibuat 18 Nov 2026 dengan sandi `android` (`keytool -list`: SHA-256 `04:74:F5:...:FB:E3`, cocok dengan README). Jadi sebutan "debug standar Android" menyesatkan: hanya DN dan sandinya yang standar.
- Risiko yang tidak dijelaskan di README maupun `security-posture.md` bagian 2:
  1. Jika kelak dikomit (sesuai niat README) repositori GitHub publik `Bymeopen/Byremote-tv` membuat siapa pun dapat menandatangani APK lain berpaket `id.byremote.tv` dengan versionCode lebih tinggi. HP yang memasang build uji akan menerimanya sebagai pembaruan sah dengan akses ke data aplikasi dan entri Keystore lama. Ini pembajakan pembaruan, bukan sekadar "hanya untuk uji pribadi".
  2. APK debug itu `debuggable=true` dan memuat `androidx.activity.ComponentActivity` dengan `exported=true` (dari `debugImplementation(libs.compose.ui.test.manifest)`). Saya jalankan `check-manifest.py` pada `app-debug.apk`: `GAGAL: aplikasi debuggable` dan `komponen exported tidak diizinkan: androidx.activity.ComponentActivity` [V]. Gerbang audit hanya memeriksa APK rilis (`audit-release.sh` baris manifest), sehingga APK yang dibagikan ke penguji tidak pernah dicek. Dokumen menyatakan "Komponen terekspos: hanya MainActivity, RemoteTileService" tanpa catatan bahwa itu hanya untuk rilis.
  3. Bila kunci hilang di mesin ini, tidak ada jalur pembaruan (kebalikan dari klaim README).
- Tingkat kritis karena menyangkut klaim keamanan yang salah di dokumen yang akan dirujuk pengguna. Perbaiki dokumen sesuai keputusan pemilik di K-1.

## PENTING

### P-1. Privasi: jalur suara Bluetooth/IR memakai `SpeechRecognizer` sistem; audio bisa keluar perangkat dan tidak diungkapkan [V baca kode, perilaku jaringan = D]
- `app/.../ui/AppViewModel.kt:421` memilih `startSpeechToText()` bila tidak ada sesi Remote v2; `AppViewModel.kt:465-481` memanggil `SpeechRecognizer.createSpeechRecognizer` + `ACTION_RECOGNIZE_SPEECH` tanpa `EXTRA_PREFER_OFFLINE`. Pengenal bawaan sistem (umumnya layanan Google) dapat mengirim audio ke server.
- Bertentangan dengan `docs/store/privacy-policy.md:12-18` ("Tidak ada koneksi ke server ... pihak ketiga", "audio dikirim ke TV Anda") dan `docs/store/play-console-draft.md:7-9` ("tidak ke pengembang"). Dokumen hanya menggambarkan jalur TV. Pengguna HID/IR tidak diberi tahu.
- Skenario: pengguna TV non-Android memakai tombol Suara, audio diproses penyedia STT sistem, padahal kebijakan menyatakan tidak ada pihak ketiga. Risiko penolakan Play (Data safety tidak akurat) dan kepercayaan pengguna.
- Saran: tambahkan paragraf ke kebijakan dan Data safety, dan/atau setel `EXTRA_PREFER_OFFLINE`.

### P-2. `docs/store/play-console-draft.md:11` dan konfirmasi "idle 5 menit" kurang tepat [V]
- Kode `ConnectionService.kt:45-49,118` + `AppContainer.kt:121`: layanan berhenti bila **UI tidak terlihat** selama ≥5 menit (`IDLE_STOP_MS = 5 * 60_000`), bukan "idle" pemakaian. Selama aplikasi terlihat, sesi tidak pernah berhenti oleh timer ini. Frasa draf "setelah idle 5 menit (angka dari log sesi; konfirmasi di kode sebelum diajukan)" harus diubah menjadi "setelah aplikasi tidak terlihat 5 menit". Kode sendiri menandai angka itu `[Opini]` (ConnectionService.kt:26). Konfirmasi dari draf sudah bisa dilakukan: angkanya benar, maknanya yang keliru.

### P-3. Pesan gagal bila `app/debug-version-code.txt` hilang/rusak tidak jelas, dan berdampak pada SEMUA varian [V]
- `app/build.gradle.kts:72` membaca berkas di blok `onVariants(selector().withBuildType("debug"))`. Diuji di clone:
  - berkas hilang: `Failed to notify project evaluation listener. > .../debug-version-code.txt (No such file or directory)`; gagal saat konfigurasi, jadi `assembleRelease`, lint, test pun gagal, bukan hanya debug.
  - isi `abc`, kosong, atau `2147483648`: pesan hanya `For input string: "abc"` tanpa menyebut berkas atau cara memperbaikinya.
  - isi `0` atau `-3`: diterima diam-diam (tidak ada validasi `>= 1`); APK dengan versionCode tidak sah baru ditolak saat dipasang.
- Pendapat: lebih baik `val f = rootProject.file(...)` + `require(f.isFile)` dan `toIntOrNull()?.takeIf { it > 0 } ?: error("app/debug-version-code.txt harus berisi bilangan bulat positif")`. Pembacaan memakai `providers.fileContents` agar menjadi input yang dilacak jika konfigurasi cache dinyalakan (saat ini `gradle.properties` hanya mengaktifkan build cache; configuration cache tidak aktif, jadi tidak ada bug nyata sekarang [V]).
- Build cache dan up-to-date: nilai masuk lewat `variant.outputs` sehingga tugas manifest/package ikut berubah; saya mengonfirmasi versionCode 2 pada APK yang ada [V].

### P-4. `audit-release.sh` dan `verify-signing.sh` tidak melindungi dari penandatanganan rilis yang salah [V baca kode]
- `scripts/audit-release.sh:8` mengunci jalur `app-release-unsigned.apk`. Begitu kunci rilis diberikan lewat `BYREMOTE_*`, AGP menghasilkan `app-release.apk` dan audit berhenti dengan `GAGAL: APK tidak ada` (exit 2), jadi gerbang audit tidak bisa dipakai pada build rilis bertanda tangan, tepat saat paling dibutuhkan.
- `audit-release.sh:20` hanya memverifikasi APK debug. Klaim `security-posture.md:17` "`verify-signing.sh` (di `audit-release.sh`)" melindungi tanda tangan rilis hanya benar untuk debug; tak ada gerbang otomatis yang menjalankan `--release`. Selain itu skrip mencetak sidik jari tetapi tidak membandingkannya dengan nilai di `signing/README.md`, padahal komentar skrip bilang "untuk dibandingkan", dan sidik jari dicetak tanpa titik dua sehingga tidak cocok secara visual dengan README.
- `build.gradle.kts:47-54`: bila `BYREMOTE_KEYSTORE` diisi tetapi `BYREMOTE_KEYSTORE_PASSWORD`/`ALIAS`/`KEY_PASSWORD` kosong, nilai `null` diteruskan dan gagal dengan pesan AGP yang tidak menyebut variabel mana. `file(releaseStore)` relatif ke `app/`, bukan root repo (README memakai jalur absolut, jadi aman bila diikuti). Minor.

### P-5. Klaim "log menyamarkan IP/MAC/kode/teks" dan SECURITY.md terlalu mutlak [V]
- `SECURITY.md:3-4`: "log tidak memuat kunci, kode pairing, teks ketikan, atau audio". Kode `DiagLog.kt:62-95` adalah redaksi pola (best-effort); ADR 0007 baris 16 sendiri berkata "isi log tidak dijamin bebas dari data pribadi". Penyamaran juga parsial: IPv4 menjadi `192.168.1.x`, MAC mempertahankan tiga oktet pertama (OUI); kode 6-heks hanya disamarkan pada nilai string. Kunci/teks/audio tidak dicatat karena nama field sensitif (`SENSITIVE_PARTS`) dan `ui_text_sent` hanya mencatat panjang [V], jadi klaim kunci/teks/audio kuat, tetapi kata "tidak memuat" sebaiknya "tidak dicatat secara sengaja; penyamaran bersifat best-effort".
- `docs/security-posture.md` menyebut `check-log-events.py` sebagai penegak. Skrip itu memeriksa nama peristiwa literal, bukan isi nilai; jangan dianggap menjamin isi.
- Kebijakan privasi tidak menyebut tombol "Salin log" (menyalin hingga 200.000 karakter ke clipboard, `AppViewModel.kt:898`, `MainActivity.kt:43`) sebagai jalur keluarnya log selain "Bagikan". Pernyataan "Log hanya keluar dari perangkat bila Anda memilih Bagikan" kurang lengkap: clipboard dapat dibaca aplikasi lain (terutama Android lama) dan tidak diberi flag sensitif.

## MINOR

### M-1. Klaim "komponen terekspos hanya MainActivity dan RemoteTileService" kurang satu [V]
`docs/security-posture.md` baris "Komponen terekspos". `check-manifest.py` mengizinkan juga `androidx.profileinstaller.ProfileInstallReceiver` (dilindungi `DUMP`), dan audit melaporkan "3 komponen exported". Tambahkan ke dokumen.

### M-2. `audit-forbidden-patterns.sh`: celah regex dan cakupan [V diuji]
Saya uji dengan berkas sementara. Lolos (rc=0) padahal sebaiknya ditangkap:
- `Runtime` dan `.getRuntime()` dipisah baris; `ProcessBuilder ("ls")` (spasi sebelum kurung).
- `Settings.Secure.getString(r, "android_id")` (huruf kecil), `addPrimaryClipChangedListener` (membaca klip saat berubah), `Log.wtf` (hanya `[dviwe]` dicakup), alias `import android.util.Log as L`.
- `"TYPE_ACCESSIBILITY_OVERLAY"` tidak tercakup.
Terdeteksi dengan benar: `Class.forName("...DexClassLoader")`, `getPrimaryClip`, `!!`. Pemindaian hanya `*.kt` di `src/main`; Java/Kotlin skrip dan `AndroidManifest.xml` tidak dipindai langsung (izin berbahaya tetap ditangkap oleh daftar putih `check-permissions.sh`). Wajar sebagai tripwire, tetapi dokumen tidak boleh menyiratkan kepastian; teks `security-posture.md` bagian 1 "Tidak ada satu pun di kode produksi" benar untuk keadaan sekarang (skrip lulus) namun bukan jaminan. Tidak ada false positive di basis kode ini; potensi false positive: pengenal apa pun bernama `ANDROID_ID` atau string `"su"` di literal.

### M-3. `check-permissions.sh` tidak memeriksa `maxSdkVersion` [V baca]
Daftar putih hanya nama. `BLUETOOTH`/`BLUETOOTH_ADMIN` yang kehilangan `maxSdkVersion=30` tidak terdeteksi, padahal kebijakan privasi menyatakan "hanya Android 11 ke bawah". Manifest sekarang benar (baris 7-8).

### M-4. `scripts/dist-debug.sh` [V baca]
- Hasil `verify-signing.sh` disaring `grep -E "SHA-256|OK"` sehingga pesan GAGAL disembunyikan; `set -e` tetap keluar dengan status 1 tanpa penjelasan.
- Tidak ada fallback `ANDROID_HOME` (hanya `local.properties`, tidak seperti `verify-signing.sh`).
- Nama berkas `byremote-tv-debug-0.0.1.apk` sama untuk semua versionCode: build 2, 3, dst. saling menimpa dan penguji tidak bisa membedakan. Keputusan pemilik "nama tetap" tercatat, tetapi mudah salah pasang; pertimbangkan `-vc<code>`.

### M-5. `network_security_config.xml` dan cleartext: klaim lebih kuat dari yang ditegakkan [V]
`security-posture.md` baris "Lalu lintas teks-biasa" mengandalkan `usesCleartextTraffic=false` dan NSC. Keduanya hanya mengikat stack HTTP platform, bukan `Socket`/`SSLSocket` mentah yang dipakai driver-atv. Perlindungan sebenarnya adalah kode (`Tls.kt`, pin sertifikat, `LanAddress`). Tidak ditemukan soket teks-biasa di kode produksi (grep `Socket(`, `HttpURLConnection`, `URL(` kosong di `src/main`), jadi klaim "TLS ke TV" benar, tetapi kalimat "ditegakkan oleh `check-manifest.py`" menyesatkan. Manifest dan NSC sendiri benar: `cleartextTrafficPermitted=false`, trust anchor `system`, komponen tidak diekspor selain yang diizinkan, FileProvider `exported=false`.

### M-6. `check-test-counts.py` dapat lulus dengan hasil usang [V baca]
Skrip membandingkan jumlah `@Test` di sumber dengan `tests="N"` pada XML di `build/test-results` tanpa memeriksa waktu/versi. XML lama yang jumlahnya kebetulan sama lolos walau tes belum dijalankan setelah perubahan isi. Di CI aman (build bersih), di mesin lokal rapuh. Hal serupa: `mutations.json` hanya divalidasi bahwa `from` ada dan unik (`test-scripts.sh:196-201`); tidak ada gerbang yang benar-benar menjalankan `mutate.py`, jadi mutasi yang tidak lagi tertangkap tes tidak ketahuan. Dua entri diperbarui di commit ini dan valid sekarang [V].

### M-7. `gen-icons.py --check` tidak ada di CI [V baca `ci.yml`]
CI menjalankan `gen-strings.py --check` tetapi tidak `gen-icons.py --check`; aset ikon bisa menyimpang dari skrip tanpa terdeteksi. CI juga tidak menjalankan `audit-release` terhadap keystore debug yang tidak ada (K-1).

## Klaim dokumen yang diverifikasi benar [V]
- 12 izin pada manifest cocok dengan `allowed-permissions.txt`; APK hanya menambah `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` internal. Tidak ada izin lokasi/kontak/penyimpanan/kamera/telepon/SMS/aksesibilitas/overlay.
- `allowBackup=false`; `data_extraction_rules` dan `backup_rules` mengecualikan root/file/database/sharedpref/external (cloud-backup dan device-transfer); `check-manifest.py` rilis LULUS.
- Kunci klien di `AndroidKeyStore` (RSA 2048, `AndroidCredentialStore.kt`). Catatan jujur: apakah JSSE bisa memakainya untuk TLS ke TV nyata "[Belum diverifikasi]" (Q-16); privacy-policy tidak berlebihan soal itu.
- Clipboard hanya ditulis (`setPrimaryClip`); tidak ada `primaryClip`/`getPrimaryClip` di produksi. Tidak ada `MediaProjection`.
- Perekaman mikrofon hanya selama tombol ditahan dan dihentikan saat aplikasi berhenti (`onAppStopped` memanggil `micUp`); audio PCM langsung dikirim, tidak ditulis ke berkas (jalur TV).
- Pintasan aplikasi (`AppShortcuts.kt`) berisi URL yang dikirim ke TV, bukan dibuka/diakses dari HP.
- Tidak ada analitik/iklan/pelacak: grep tidak menemukan URL jaringan atau pustaka analitik di `src/main` selain data pintasan; `dependenciesInfo` dimatikan.
- Dokumen `docs/ux/TEMA.md`: delapan nilai `ThemeMode`, lima skema, dan seluruh rasio kontras yang saya hitung ulang dari warna di `Themes.kt` (WCAG 2.x) sama dengan tabel (BLUE_LIGHT, BLUE_DARK, CREAM, EMERALD, DUSK, tiga puluh lebih pasangan, selisih ≤0,01). Klaim "tes menangkap pelanggaran" tidak saya jalankan ulang [tidak diverifikasi].
- `docs/brand/README.md`: palet (`#15161A`, `#F4F0E6`, `#FF6A2B`) dan zona aman 66 dp cocok dengan `scripts/gen-icons.py`; `--check` LULUS.
- `PROGRESS.md` aturan versi: `versionName 0.0.1`, versionCode dari berkas, rilis `1.0.0-rc` code 1 semua benar [V]. Catatan: aturan "naik satu angka tiap pembaruan" tidak ditegakkan apa pun (tidak ada skrip/tes yang mengecek kenaikan); `AboutScreen` di tes memakai string "1.0.0-rc" harfiah, tidak terpengaruh.
- Tidak ditemukan klaim "aman dari deteksi/bebas deteksi" yang tak bisa dijamin: `security-posture.md` bagian 2 dan 4 secara eksplisit menolak jaminan dan menandai "Tidak diketahui". Itu baik. Catatan kecil: kalimat "Jalur Play tetap disiapkan"/"Mengapa lewat Play membantu" di `play-console-draft.md` bisa dibaca sebagai janji; `security-posture.md:41` justru menyatakan Play tidak mengubah hasil untuk aplikasi tanpa kemampuan yang diperiksa, jadi sebaiknya samakan nadanya.

## Yang tidak saya periksa
- Tidak menjalankan `./gradlew test` maupun lint (hanya build APK dan skrip audit); tes `ThemesTest`/`IconsTest` tidak dijalankan ulang.
- Perilaku nyata SpeechRecognizer terhadap jaringan di perangkat (hanya dibaca dari kode).
- Tidak ada pemindaian antivirus/Play Protect.
- Tidak mengeksekusi `mutate.py`.
