# Keamanan teknis aplikasi Android remote TV tanpa backend dan supply chain (kondisi per 27 November 2026)

Legenda: [V] terverifikasi dari sumber primer yang saya buka pada sesi ini; [K] sumber komunitas/sekunder; [TV] tidak terverifikasi (pengetahuan umum atau tidak sempat dibuka, harus dicek sebelum dipakai sebagai fakta).

Catatan cakupan: batas jumlah panggilan alat tercapai. Teks resmi per kontrol MASVS, dokumentasi Dependency-Check, Dependabot/Renovate, FileProvider, backup rules, R8, reproducible builds, dan Play App Signing TIDAK sempat dibuka dan ditandai [TV] atau masuk Gaps.

## 1. Kontrol MASVS v2 mana yang relevan, dan pemetaan praktik Byremote

### Takeaway
MASVS v2 punya 8 kategori (STORAGE, CRYPTO, AUTH, NETWORK, PLATFORM, CODE, RESILIENCE, PRIVACY) dengan ID kontrol yang terverifikasi dari navigasi situs resmi. Untuk aplikasi tanpa backend, STORAGE, CRYPTO, NETWORK, PLATFORM, CODE, dan PRIVACY inti relevan; AUTH sebagian besar tidak berlaku (tanpa akun) kecuali pemakaian kunci klien; RESILIENCE bersifat opsional dan kurang bernilai untuk app open source. Pembagian L1/L2/R tidak lagi tertulis di kontrol MASVS v2; profil dipindah ke MASTG/MASWE (sumber sekunder, belum diverifikasi primer).

### Cited Findings
- [V] Daftar ID kontrol MASVS: STORAGE-1,2; CRYPTO-1,2; AUTH-1,2,3; NETWORK-1,2; PLATFORM-1,2,3; CODE-1,2,3,4; RESILIENCE-1 sampai 4; PRIVACY-1 sampai 4. Teks kontrol dan profil tidak ada di halaman indeks yang terbaca. — [MASVS](https://mas.owasp.org/MASVS/)
- [K] MASVS-NETWORK-1 berbunyi kira-kira "The app secures all network traffic according to the current best practices" dan MASVS-NETWORK-2 terkait pinning identitas untuk endpoint yang dikendalikan developer; checklist menandai NETWORK-1 untuk L1 dan L2, serta pengujian custom certificate store/pinning untuk L2. Halaman checklist itu ditandai sementara dan kemudian beralih ke pengumuman MAS tertanggal 2026-07-14 tentang penghapusan checklist (isi tidak terbaca). — [MAS checklist NETWORK (hasil pencarian)](https://mas.owasp.org/checklists/MASVS-NETWORK)
- [K] Pada v2.0.0 (April 2023) level L1/L2/R dilepas dari kontrol; profil sekarang ditentukan MASTG/MASWE dan MASVS-PRIVACY ditambahkan di v2.1.0 (Januari 2024). Sumber vendor/mirror, bukan primer. — [appknox](https://www.appknox.com/cyber-security-jargons/masvs); [mirror rilis v2.1.0](https://www.sourceforge.net/projects/masvs.mirror/files/v2.1.0)
- [V] Android Keystore: materi kunci tidak pernah masuk proses aplikasi; dapat terikat TEE/StrongBox; `KeyInfo.getSecurityLevel()` untuk cek (targetSdk 29+); StrongBox opsional via `setIsStrongBoxBacked(true)` dengan fallback bila `StrongBoxUnavailableException`; dokumen sendiri menyebut StrongBox tidak perlu untuk kebanyakan app. — [Android Keystore](https://developer.android.com/privacy-and-security/keystore)
- [V] Key attestation didukung oleh StrongBox (tautan ke halaman attestation); pemakaian attestation hanya berguna bila ada verifier jarak jauh, yang tidak ada pada app tanpa backend. — [Android Keystore](https://developer.android.com/privacy-and-security/keystore) (bagian inferensi untuk relevansi)
- [V] Network Security Config: cleartext default nonaktif sejak API 28; CT tidak dijalankan pada koneksi dengan trust anchor kustom. — [Network security config](https://developer.android.com/privacy-and-security/security-config)
- [V] FLAG_SECURE adalah jalur yang direkomendasikan untuk mencegah Content Capture/tangkapan layar dari konten sensitif; untuk targetSdk 37 `setContentCaptureEnabled(false)` tidak lagi efektif. — [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)

### Inferences
Pemetaan praktik Byremote (kategori saja, ID hanya yang tertera di daftar [V] di atas; teks kontrol belum diverifikasi, jadi cocokkan sendiri sebelum dikutip di dokumen):
- Kunci klien di Android Keystore, non-exportable -> MASVS-CRYPTO (manajemen kunci) dan MASVS-STORAGE.
- Backup dimatikan, log dengan redaksi, FileProvider hanya untuk log -> MASVS-STORAGE (kebocoran lewat backup/log) dan MASVS-PLATFORM (FileProvider/komponen).
- TLS dengan sertifikat klien + TOFU pin sertifikat TV -> MASVS-NETWORK (padanan "identity pinning" NETWORK-2 secara semangat, tetapi pin TOFU bukan pin ke sertifikat yang diketahui sebelumnya).
- Tanpa akun, server, iklan, analitik -> MASVS-PRIVACY (minimisasi data) dan menghilangkan hampir seluruh MASVS-AUTH; izin 12 buah -> PRIVACY/PLATFORM (audit tiap izin).
- R8, dependensi, pemindaian -> MASVS-CODE.
- Anti-tamper/obfuskasi berat -> MASVS-RESILIENCE: untuk app open source tidak memberi nilai kerahasiaan; cukup R8 shrink untuk ukuran dan penandatanganan yang kuat ([TV] sebagai rekomendasi; tidak ada sumber primer yang dibuka).
- Rekomendasi target pragmatis: lulus semua pengujian L1 (profil dasar) dan item L2 yang masuk akal (pinning/TOFU, penyimpanan kunci), tanpa mengejar RESILIENCE.

### Gaps
- Teks resmi kontrol dan penetapan profil L1/L2/R/P per kontrol tidak berhasil diambil (halaman kontrol terlalu besar/terpotong). Perlu dibuka di https://mas.owasp.org/MASVS/ dan repo MASTG/MASWE.
- Daftar tes MASTG yang bisa dijalankan sendiri (mis. tes NETWORK, STORAGE, PLATFORM) tidak diverifikasi.
- Status checklist MAS (dihapus/diganti pada Juli 2026) tidak terverifikasi.

## 2. Verifikasi identitas perangkat LAN bersertifikat self-signed: TOFU vs pinning vs pairing code

### Takeaway
Dokumentasi resmi Android hanya membahas pinning SPKI/CA bawaan dan trust anchor kustom per domain; tidak ada panduan resmi khusus TOFU. Untuk perangkat LAN tanpa CA, praktik umum adalah TOFU atau pairing berbasis kode out-of-band; risiko utama TOFU adalah MITM pada sambungan pertama. Android TV Remote v2 sendiri memakai pairing dengan kode yang tampil di TV (konfirmasi hash) sebagai penyangga TOFU.

### Cited Findings
- [V] Pinning di NSC berupa hash SHA-256 dari SPKI, harus ada kunci cadangan, dan expiry pin dapat membuka celah bypass; hanya SHA-256 didukung. — [Network security config](https://developer.android.com/privacy-and-security/security-config)
- [V] Trust anchor kustom (self-signed) dapat dikonfigurasi lewat NSC untuk domain tertentu dengan sertifikat di res/raw; ini statis per build sehingga tidak cocok untuk sertifikat TV yang berbeda per perangkat. — [Network security config](https://developer.android.com/privacy-and-security/security-config)
- [V] Android 16/17: koneksi ke alamat LAN dibatasi izin (lihat bagian 5); penyetel NSC Android 17 hanya melindungi localhost secara implisit, bukan LAN. — [Security config](https://developer.android.com/privacy-and-security/security-config)

### Inferences
- Rekomendasi (berbasis prinsip umum, [TV] sebagai klaim best practice): pin TOFU harus disimpan sebagai hash SPKI/sertifikat per perangkat (id perangkat), bukan global; tolak otomatis bila pin berubah dan tampilkan peringatan "sertifikat TV berubah, pairing ulang" (setelah factory reset TV memang berubah); gunakan TrustManager kustom yang membandingkan pin, bukan menonaktifkan verifikasi; jangan simpan pin di tempat yang bisa dibackup.
- Pairing code yang diverifikasi pengguna (kode di layar TV, dihitung dari kedua sertifikat) menutup celah TOFU pertama kali; ini pola protokol Android TV Remote v2 (detail protokol ada di riset lain, tidak diverifikasi di sini).
- Risiko residual yang perlu dicatat jujur: penyerang di LAN yang aktif pada saat pairing pertama; sertifikat klien self-signed tanpa kedaluwarsa panjang; tidak ada pencabutan.

### Gaps
- Tidak ada sumber primer yang dibuka untuk TOFU/SSH-style pinning pada IoT atau untuk spesifikasi pairing TV Remote v2 di sini.

## 3. Status Jetpack Security Crypto (EncryptedSharedPreferences, MasterKey) dan alternatif

### Takeaway
[V] Seluruh API security-crypto dideprekasi sejak 1.1.0-alpha07 (April 2025) "in favour of existing platform APIs and direct use of Android Keystore"; 1.1.0 stabil dirilis 30 Juli 2025 dan halaman rilis tidak menunjukkan versi baru sampai laman terakhir diperbarui 9 September 2026. Alternatif yang paling sering dianjurkan komunitas: DataStore + Tink dengan kunci AES-GCM di Keystore.

### Cited Findings
- [V] "Deprecated all APIs in favour of existing platform APIs and direct use of Android Keystore" (1.1.0-alpha07, 9 April 2025, dan beta01, 4 Juni 2025); security-crypto 1.1.0 stabil 30 Juli 2025; tabel rilis menunjukkan security-crypto 1.1.0 sebagai stabil terakhir. — [AndroidX Security release notes](https://developer.android.com/jetpack/androidx/releases/security)
- [V] Dokumen API menyarankan `SharedPreferences` biasa untuk preferensi dan `KeyGenerator` dengan provider AndroidKeyStore untuk kunci (ringkasan hasil pencarian atas halaman referensi). — [Referensi EncryptedSharedPreferences](https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences)
- [K] Panduan migrasi komunitas: DataStore + Tink; fork komunitas tersedia sebagai stopgap. — [ProAndroidDev: Goodbye EncryptedSharedPreferences, 2026](https://proandroiddev.com/goodbye-encryptedsharedpreferences-a-2026-migration-guide-4b819b4a537a); [Include Security, Agustus 2026](https://blog.includesecurity.com/2026/08/encryptedsharedpreferences-is-dead-heres-what-you-should-use-instead/)
- [V] Pustaka AndroidX Security lain yang masih aktif: security-state 1.1.0 stabil (9 September 2026) dan security-state-provider 1.0.0; bukan pengganti crypto. — [AndroidX Security](https://developer.android.com/jetpack/androidx/releases/security)

### Inferences
- Untuk Byremote: karena kunci klien sudah di Keystore dan tidak ada rahasia selain pin/ID perangkat, tidak perlu EncryptedSharedPreferences. Pin sertifikat bukan rahasia (hanya integritas); simpan di DataStore/Room biasa dengan backup dimatikan. Hindari menambah dependensi yang sudah deprecated.

### Gaps
- Tidak ada sumber primer yang menyatakan alasan deprecasi atau "alternatif resmi" selain platform API/Keystore langsung.

## 4. Pemindaian dependensi, SBOM, penandatanganan, SLSA, CI untuk proyek Gradle kecil open source

### Takeaway
Paket realistis: Gradle dependency verification (checksum, opsional PGP) + gradle.lockfile + OSV-Scanner (mendukung gradle.lockfile dan verification-metadata.xml) di CI + SBOM CycloneDX lewat plugin `org.cyclonedx.bom` + Dependabot/Renovate. Penandatanganan APK dengan v2/v3 (minSdk 28 sudah dukung v3).

### Cited Findings
- [V] Verifikasi dependensi Gradle aktif otomatis bila `gradle/verification-metadata.xml` ada; bootstrap: `gradle --write-verification-metadata sha256 help` (atau `pgp`); `--dry-run` menulis file .dryrun. — [Gradle docs (hasil pencarian)](https://docs.gradle.org/current/userguide/dependency_verification.html)
- [V] Panduan Android: variasi `./gradlew --write-verification-metadata pgp,sha256 --export-keys help`; perubahan pada verification-metadata.xml/verification-keyring.keys harus direview ketat; checksum berubah tiap upgrade. — [Android: Dependency verification](https://developer.android.com/build/dependency-verification)
- [V] OSV-Scanner mendaftar dukungan Gradle: `gradle.lockfile`, `buildscript-gradle.lockfile`, `gradle/verification-metadata.xml`. — [OSV-Scanner supported artifacts](https://google.github.io/osv-scanner/supported-languages-and-lockfiles/)
- [V] Plugin CycloneDX Gradle: id `org.cyclonedx.bom`, versi 3.6.1 pada README yang dibaca, lisensi Apache-2.0, task `cyclonedxBom` (agregat) dan `cyclonedxDirectBom`, keluaran JSON dan XML, skema 1.6 default, 1.7 opt-in. — [cyclonedx-gradle-plugin](https://github.com/CycloneDX/cyclonedx-gradle-plugin)
  Contoh (Kotlin DSL): `plugins { id("org.cyclonedx.bom") version "3.6.1" }` lalu `./gradlew cyclonedxBom`. Versi aktual perlu dicek di rilis karena README mungkin dari branch.
- [V] APK Signature Scheme v2 (Android 7.0+) mencakup seluruh APK; v3 (Android 9+) menambah info di signing block; v1 tetap perlu untuk perangkat lama; sumber tidak membahas v3.1, v4, rotasi kunci. — [AOSP APK signing](https://source.android.com/docs/security/features/apksigning)
- [V] SLSA: spesifikasi saat ini 1.2 (halaman v1.1 ditandai retired); Build L1 = provenance ada (boleh tak bertanda), L2 = platform build ter-host menandatangani provenance, L3 = isolasi build kuat dan rahasia penandatangan terpisah dari langkah build. — [SLSA v1.1 levels](https://slsa.dev/spec/v1.1/levels)

### Inferences
- Target SLSA realistis: Build L2 dengan GitHub Actions + attestation provenance (penerapan spesifik [TV], tidak dibuka sumbernya).
- Untuk CI: pin action ke SHA commit, `permissions: contents: read` default dan token minimal, jangan simpan keystore di repo (praktik umum [TV]).
- Jika pakai Play App Signing, kunci upload dan kunci app terpisah (klaim [TV], tidak dibuka dokumennya); untuk distribusi APK langsung gunakan kunci rilis sendiri dan publikasikan sidik jari sertifikat.

### Gaps
- Tidak diverifikasi: OWASP Dependency-Check (lisensi Apache-2.0 [TV], butuh NVD API key, lambat dan banyak false positive untuk Android [K/TV]), Dependabot/Renovate konfigurasi dan lisensi (Renovate AGPL-3.0 [TV]), SPDX di Gradle, reproducible builds Android, rotasi kunci v3.1, SLSA provenance di GitHub, kebijakan pengelolaan kerentanan (SECURITY.md, CVD).
- Contoh konfigurasi OSV-Scanner CLI/Action tidak terbaca dari halaman yang dibuka.

## 5. Perubahan Android 15, 16, 17 yang berdampak

### Takeaway
Dampak terbesar bagi Byremote (targetSdk 36, LAN): Android 17 mewajibkan izin ACCESS_LOCAL_NETWORK (atau picker NSD) untuk app yang menargetkan API 37; app target 36 tetap mendapat akses implisit dan tidak boleh meminta izin tersebut sampai menaikkan target. Selain itu Safer Intents (opt-in), edge-to-edge wajib, dan hardening activity/PendingIntent.

### Cited Findings
- [V] Android 17: izin runtime `ACCESS_LOCAL_NETWORK` (grup NEARBY_DEVICES) wajib bagi app target >= 37; lalu lintas TCP/UDP keluar dan masuk ke alamat LAN, multicast, dan broadcast tercakup di semua API jaringan; jalur alternatif: `NsdManager` dengan `DiscoveryRequest.FLAG_SHOW_PICKER`; app target < 37 mendapat grant implisit dan "jangan menambahkan ACCESS_LOCAL_NETWORK ke manifest atau meminta saat runtime". Panduan Android 16 (`RESTRICT_LOCAL_NETWORK`, NEARBY_WIFI_DEVICES) dideprekasi. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission); [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)
- [V] Definisi jaringan lokal mencakup 10/8, 172.16/12, 192.168/16, 169.254/16, 100.64/10, multicast, dan 255.255.255.255; Bluetooth tidak termasuk. — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Android 17 (target 37): Certificate Transparency aktif default (Android 16: opt-in; CT tidak berlaku pada trust anchor kustom/inline); ECH aktif bila pustaka jaringan mendukung, elemen NSC `<domainEncryption>`; Safer Native DCL (library native via `System.load()` harus read-only); hardening Background Activity Launch (pindah dari `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` ke `..._ALLOW_IF_VISIBLE`); batas orientasi/resizability tidak bisa di-opt-out pada layar >= 600dp; RFCOMM `read()` kembali -1; hardening audio latar. — [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17); [Security config](https://developer.android.com/privacy-and-security/security-config)
- [V] Android 16 (target 36): opt-out edge-to-edge dihapus; predictive back default; Safer Intents opt-in lewat `android:intentMatchingFlags="enforceIntentFilter"` (intent eksplisit harus cocok intent filter; intent tanpa action tidak cocok filter manapun; flag `allowNullAction`, `none`); roadmap menjadikannya default; intent Bluetooth `ACTION_KEY_MISSING` dan `ACTION_ENCRYPTION_CHANGE` untuk kehilangan bond; `CompanionDeviceManager.removeBond(int)`. — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Android 15 (target 35): TLS 1.0/1.1 dilarang; PendingIntent memblokir background activity launch secara default; `StrictMode.detectUnsafeIntentLaunch()`; edge-to-edge wajib; `dataSync` FGS dibatasi 6 jam per 24 jam dengan `onTimeout`; `BOOT_COMPLETED` tidak boleh meluncurkan FGS tipe tertentu (dataSync, camera, mediaPlayback, phoneCall, mediaProjection, microphone); pengecualian SYSTEM_ALERT_WINDOW untuk start FGS dipersempit (butuh overlay terlihat). — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)

### Inferences
- Byremote: pertahankan targetSdk 36 untuk saat ini; sebelum naik ke 37 siapkan izin ACCESS_LOCAL_NETWORK atau picker NSD, UX untuk penolakan/pencabutan, dan uji pemblokiran TCP ke TV. Mengikat opt-in `enforceIntentFilter` di manifest layak dicoba karena tidak ada intent lintas-app yang sah selain FileProvider/tile.
- Jika FGS Byremote bertipe dataSync, cek batas 6 jam (tipe tepatnya perlu dicek di manifest). Hindari overlay (SYSTEM_ALERT_WINDOW) agar tidak kena pembatasan.
- Jika ada pembaruan Bluetooth HID, tangani `ACTION_KEY_MISSING` (target 36).

### Gaps
- Tidak terbaca: halaman "behavior changes for all apps" Android 15/16/17 (mis. pembatasan baterai/overlay, pembatasan intent untuk semua app), sehingga klaim tentang overlay dan perlindungan baterai di luar yang tertulis di atas [TV].
- Status distribusi Android 16/17 per November 2026 tidak diverifikasi di sesi ini (halaman Android 17 memperlakukannya sebagai rilis aktual dengan API 37).
- Backup/data extraction rules, FileProvider hardening, PendingIntent mutability (FLAG_IMMUTABLE), clipboard, WebView: tidak dibuka, praktik standar dianggap diketahui [TV].
