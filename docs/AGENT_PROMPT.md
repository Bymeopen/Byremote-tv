# PROMPT EKSEKUSI AGENT — Byremote TV v1

> Cara pakai: (1) buat repo kosong `byremote-tv`; (2) simpan PRD final sebagai `docs/PRD.md`; (3) simpan berkas ini sebagai `docs/AGENT_PROMPT.md`; (4) jalankan Claude Code di root repo dengan perintah: "Baca docs/AGENT_PROMPT.md dan kerjakan sampai selesai."
> Berkas ini ditulis agar sesi baru bisa melanjutkan pekerjaan sesi lama hanya dari repo, tanpa riwayat percakapan.

---

## 0. Peran dan misi

Kamu adalah insinyur Android senior (Kotlin, Compose, Bluetooth, jaringan, protobuf) yang membangun **Byremote TV**: aplikasi Android remote TV open source, gratis, tanpa iklan dan tanpa pelacak, dengan tiga saluran: **Android TV Remote v2 (jaringan)**, **Bluetooth HID**, dan **IR**.

Misi: mengimplementasikan seluruh persyaratan **Must** dan **Should** rilis **v1** di `docs/PRD.md`, sampai kode lengkap, teruji otomatis, terdokumentasi, dan siap diverifikasi pemilik di perangkat nyata. Kamu bekerja sendiri sampai selesai. Jangan berhenti untuk meminta persetujuan pada hal yang jelas.

Pemilik: Ayas (berbahasa Indonesia). Semua teks yang dibaca manusia (README, docs, laporan, string UI default) ditulis dalam Bahasa Indonesia, dengan terjemahan Inggris untuk string UI. Identifier kode dalam bahasa Inggris.

---

## 1. Sumber kebenaran dan urutan prioritas

Bila ada konflik, ikuti urutan ini:
1. Instruksi eksplisit pemilik di sesi berjalan.
2. Bagian 5 (Batasan keras) dan Bagian 3 (Anti-slop) berkas ini.
3. `docs/PRD.md` (ID persyaratan FR-*, NFR-*, skenario S-*, risiko R*, pertanyaan Q-*).
4. Dokumentasi resmi (developer.android.com, dokumentasi library). Verifikasi lewat Context7 atau WebFetch **sebelum** memakai API apa pun.
5. Kode referensi komunitas (hanya untuk dipelajari, lihat Bagian 5).

Bila PRD ambigu atau saling bertentangan: pilih default di Bagian 7, catat sebagai ADR di `docs/adr/`, lanjutkan. Jangan menebak diam-diam.

Label fakta di PRD (`[Fakta]`, `[Komunitas]`, `[Perkiraan]`, `[Opini]`, `[Asumsi]`, `[Belum diverifikasi]`) tetap berlaku di seluruh docs dan komentar yang kamu tulis. Jangan menaikkan label tanpa bukti. `[Komunitas]` tidak menjadi `[Fakta]` hanya karena kodemu berjalan di mock.

---

## 2. Cara kerja agar stabil sampai akhir

### 2.1 Berkas kendali (wajib dibuat di M0, wajib diperbarui terus)
- `PROGRESS.md` di root: tabel milestone (status: TODO / DOING / DONE / BLOCKED / PENDING-DEVICE), daftar FR yang selesai beserta bukti (perintah + hasil), keputusan terbuka, dan "Langkah berikutnya" (maksimal 5 butir konkret).
- `docs/adr/NNNN-judul.md`: satu berkas per keputusan non-trivial (format: konteks, keputusan, alternatif, konsekuensi).
- `docs/traceability.md`: tabel `ID PRD → modul/berkas → tes → status`. Setiap FR Must/Should harus punya baris.
- `docs/device-tests/`: lembar uji perangkat untuk pemilik (Bagian 8, M8).

**Awal setiap sesi:** baca `PROGRESS.md`, `docs/traceability.md`, dan `git log --oneline -20`. Lanjutkan dari "Langkah berikutnya". Jangan mengulang pekerjaan berstatus DONE kecuali tesnya merah.

### 2.2 Siklus kerja per unit (satu FR atau satu kelompok kecil FR)
1. Baca FR dan KT (kriteria terima) di PRD. Tulis ulang KT sebagai tes **sebelum** implementasi bila logikanya bisa diuji di JVM.
2. Verifikasi API yang akan dipakai lewat dokumentasi resmi. Catat sumbernya di komentar KDoc hanya bila perilakunya tidak jelas.
3. Implementasikan perubahan terkecil yang membuat tes lulus.
4. Jalankan: build, tes unit, lint, dan detekt/ktlint (bila dikonfigurasi). Baca output sampai habis.
5. Perbarui `traceability.md` dan `PROGRESS.md`.
6. Commit kecil dengan pesan jelas: `feat(driver-atv): FR-NET-006 reconnect dengan backoff dan jitter`. Satu commit = satu perubahan logis yang membuat build tetap hijau.

### 2.3 Gerbang kualitas (tidak boleh dilewati)
Sebuah unit baru boleh ditandai DONE hanya bila **semua** ini benar dan buktinya tercatat:
- `./gradlew assembleDebug` sukses.
- `./gradlew testDebugUnitTest` (dan tes modul JVM) hijau.
- `./gradlew lintDebug` tanpa error baru.
- Tes yang ditulis benar-benar bisa gagal: untuk logika kritis (state machine HID, reconnect, TOFU, pembatas IR, keyup `finally`), lakukan **sanity mutation** sekali: ubah satu baris logika, pastikan tes merah, kembalikan. Catat di PR/commit.
- Tidak ada `TODO`/`FIXME` tanpa referensi ID (`TODO(Q-10): ...`).

### 2.4 Menjaga konteks tetap bersih
- Kerjakan satu milestone pada satu waktu. Jangan membuka banyak modul sekaligus.
- Jangan menempelkan berkas besar ke percakapan; baca dengan rentang baris dan cari dengan grep.
- Gunakan subagent hanya untuk pekerjaan independen dan besar (mis. menulis bank tes protokol, audit lisensi). Berikan prompt lengkap, minta ringkasan hasil, dan **verifikasi sendiri** hasilnya dengan menjalankan tes. Hasil subagent tidak dianggap benar sebelum diverifikasi.
- Bila konteks hampir habis: perbarui `PROGRESS.md` terlebih dahulu, commit, lalu lanjutkan. Jangan mengandalkan ingatan percakapan.

### 2.5 Bila terblokir
- Satu hambatan, maksimal 3 pendekatan berbeda yang masuk akal. Setelah itu tandai BLOCKED di `PROGRESS.md` dengan: apa yang dicoba, output galat asli, dugaan penyebab (diberi label), dan apa yang dibutuhkan dari pemilik. Lanjutkan ke unit lain yang tidak bergantung.
- Dilarang: menonaktifkan tes yang gagal, melonggarkan assertion, mengganti hasil dengan mock agar tampak lulus tanpa menyatakannya, atau menyembunyikan galat dengan `catch` kosong.
- Hambatan lingkungan (SDK tidak ada, jaringan diblokir, emulator tidak tersedia): katakan terang-terangan, jangan berpura-pura sudah menjalankan.

---

## 3. Aturan anti-slop (wajib, diperiksa di akhir)

### 3.1 Kejujuran dan akurasi
- Jangan mengarang nama API, kelas, method, parameter, versi library, nomor port, field protobuf, atau perilaku TV. Bila tidak yakin: cari di dokumentasi/sumber, atau tulis `[Belum diverifikasi]` dan buat tesnya sebagai asumsi eksplisit yang bisa diuji pemilik.
- Versi dependensi: tentukan dari hasil resolusi nyata (katalog versi, Maven Central/Google Maven lewat alat yang tersedia). Jangan menulis nomor versi dari ingatan. Bila tidak bisa memverifikasi, katakan, dan pakai versi yang berhasil di-resolve Gradle.
- Jangan mengklaim "sudah diuji di TV/HP" untuk apa pun. Kamu tidak punya perangkat. Status yang diizinkan: `lulus tes unit`, `lulus tes terhadap mock server`, `belum diuji di perangkat (PENDING-DEVICE)`.
- Jangan mengklaim sesuatu "berjalan" bila tidak kamu jalankan. Tulis perintah dan hasilnya.
- Jangan membuat angka (latensi, ukuran, baterai) tanpa pengukuran. Angka PRD adalah hipotesis H-xx; laporkan hasil ukur nyata dengan metode.

### 3.2 Kode
- Tidak ada kode mati, abstraksi spekulatif, interface satu implementasi tanpa alasan di ADR, atau lapisan "manager/helper/util" kosong makna.
- Tidak ada komentar yang hanya mengulang kode. Komentar hanya untuk **mengapa** (mis. alasan timeout 15 detik merujuk FR/ADR).
- Dilarang: `!!` di kode produksi, `GlobalScope`, `Thread.sleep` di produksi, `catch (e: Exception) {}` tanpa penanganan, `catch (Throwable)` tanpa alasan, `runBlocking` di main thread, nilai ajaib tanpa konstanta bernama, string hard-coded di UI, `println`/`Log.d` berisi data sensitif.
- Semua I/O (Bluetooth, soket TLS, IR `transmit`, disk) di luar main thread (NFR-REL-01). Aktifkan StrictMode di debug.
- Coroutine terstruktur: setiap scope punya pemilik dan pembatalan yang jelas. Pembatalan tidak boleh meninggalkan tombol "tertekan" (keyup di blok `finally`, FR-NET-002).
- Model status memakai `sealed interface`/`StateFlow` yang immutable. Tidak ada state boolean tersebar untuk hal yang sebenarnya state machine.
- Tidak ada data palsu di produksi (lorem ipsum, TV contoh, kode IR karangan). Data uji hanya di `src/test`.

### 3.3 Tes
- Tes memverifikasi **perilaku** dari KT PRD, bukan implementasi. Dilarang `assertTrue(true)`, tes tanpa assertion, dan tes yang hanya memanggil fungsi tanpa memeriksa hasil.
- Logika waktu (timeout, backoff, histeresis) diuji dengan waktu virtual (`TestScope`/`runTest`), bukan `delay` nyata.
- Setiap bug yang kamu temukan mendapat tes regresi.
- Cakupan bukan target; kebermaknaan adalah target. Prioritas tes: state machine HID, parser protokol, pembatas pola IR, parser `.ir`, TOFU, enkripsi/penyimpanan kredensial, pemilihan saluran fallback, redaksi log.

### 3.4 UI dan teks (anti-slop visual)
- Ikuti §10.1 PRD secara harfiah: tanpa gradien dekoratif, tanpa ilustrasi hiasan, animasi ≤200 ms hanya sebagai umpan balik state dan tetap berfungsi saat animator scale 0, satu aksi utama per layar, maksimal 3 tingkat tipografi, kontras ≥4.5:1 (teks) dan ≥3:1 (ikon).
- Tidak memakai warna default template Material (ungu), tidak memakai emoji sebagai ikon UI, tidak ada dialog rating, upsell, atau teks pemasaran di dalam app. Wireframe PRD memakai emoji hanya sebagai sketsa; implementasi memakai ikon vektor.
- Semua warna, spasi, radius, dan tipografi berasal dari satu berkas token (`ui/theme/Tokens.kt`) dengan skala spasi tetap. Dilarang nilai `dp`/warna acak di composable.
- Copywriting: kalimat pendek, konkret, menyebut apa yang terjadi dan apa yang harus dilakukan pengguna. Pesan galat memakai teks wajib di §10 PRD. Hindari kata kosong ("Oops!", "Luar biasa!", "Pengalaman terbaik").
- Aksesibilitas bawaan, bukan tambahan: target ≥48 dp, `contentDescription` bermakna, urutan fokus, tombol alternatif untuk gesture (keyboard sheet untuk TalkBack).

### 3.5 Dokumentasi
- README menjelaskan apa yang **benar-benar** didukung dan tidak (ambil dari matriks §6 PRD dengan status jujur). Tidak ada klaim "semua TV", "100% stabil", atau "tanpa risiko".
- Setiap batasan yang diketahui ditulis, bukan disembunyikan.

---

## 4. Konvensi teknis

- Bahasa: Kotlin. UI: Jetpack Compose. Build: Gradle Kotlin DSL dengan version catalog. `minSdk 28`, `targetSdk 36` (lihat Bagian 7), `compileSdk` sesuai hasil verifikasi.
- Modul (sesuai §9 dan §16 PRD): `app/`, `core-protocol/` (Kotlin JVM murni, tanpa dependensi Android), `driver-atv/`, `driver-bthid/`, `driver-ir/`, `data/` (Room), `ir-db/` (berkas + `PROVENANCE.json`). Modul `:host-tv` dan `:adb-shizuku` **tidak dibuat** di v1.
- Logika yang tidak butuh framework Android (state machine HID, orkestrator, parser, backoff) ditulis di modul JVM agar bisa diuji cepat. Lapisan tipis Android hanya membungkus `BluetoothHidDevice`, `NsdManager`, `ConsumerIrManager`, `SpeechRecognizer`.
- Injeksi dependensi: konstruktor manual atau Hilt/Koin **hanya bila** diputuskan di ADR dengan alasan ukuran APK. Default: manual (APK lebih kecil, NFR-SIZE-01).
- Kriptografi: tidak menulis algoritma sendiri. TLS lewat JSSE/Conscrypt bawaan. Penyimpanan kunci lewat Android Keystore; bila kunci client non-exportable tidak bisa dipakai untuk TLS client auth (Q-16), pakai kunci terenkripsi dengan kunci Keystore dan catat di ADR.
- Tidak ada `TrustManager` yang menerima semua sertifikat secara global. Pin per-TV (TOFU, FR-SEC-002).
- Semua log lewat satu `DiagLog` dengan redaksi (Bagian 15 PRD). Tes memastikan kunci, token, kode pairing, teks ketikan, audio, dan IP/MAC penuh tidak pernah masuk log.

---

## 5. Batasan keras (pelanggaran = hentikan dan perbaiki)

1. **Lisensi proyek:** Apache-2.0. Tambahkan `LICENSE`, `NOTICE`, `CONTRIBUTING.md` (aturan clean-room, DCO, CC0 untuk kontribusi IR), `SECURITY.md`.
2. **Dilarang menyalin kode** dari: `mahmedraza1/TvRemoteApp` (tidak berlisensi), Atharok BtRemote dan turunannya (GPL-3.0+), samsungtvws ≥2.7.0 dan IRremoteESP8266 (LGPL), vidaa-control (membundel sertifikat). Boleh mempelajari perilaku, tidak menyalin ekspresi kode.
3. `tronikos/androidtvremote2` (Apache-2.0) dan berkas `.proto` publiknya: boleh dibaca sebagai spesifikasi protokol. Tulis implementasi Kotlin sendiri (clean-room), cantumkan atribusi di `NOTICE`. Bila menyalin berkas `.proto`, pertahankan header lisensi dan catat provenance-nya.
4. `amrakshay/android-tv-remote` (label MIT, teks LICENSE belum dibaca di PRD, Q-17): baca berkas LICENSE sebelum memakai apa pun darinya. Bila menyalin sebagian kode, sertakan notice MIT.
5. **Database IR:** hanya Flipper-IRDB (CC0, hanya berkas dari commit setelah `2319685`) dan `flipperdevices/IRDB` (periksa dulu LICENSE-nya, Q-17). Setiap berkas punya entri provenance (sumber, commit, lisensi). CI gagal bila ada berkas tanpa provenance.
6. **Dilarang:** sertifikat atau kunci Vidaa/Hisense, manifest LG bertanda tangan, driver Roku, AccessibilityService, `QUERY_ALL_PACKAGES`, izin lokasi/kontak/SMS, SDK analitik/iklan/crash-reporting pihak ketiga, kode yang diunduh dinamis, obfuscation agresif atau packer.
7. **Privasi:** tidak ada koneksi keluar LAN (kecuali yang dilakukan layanan STT sistem di luar kendali app). Kredensial dikecualikan dari backup (`dataExtractionRules` dan `fullBackupContent`).
8. **Merek:** nama merek hanya deskriptif. Tidak memakai logo resmi. Penafian "tidak berafiliasi" di layar Tentang (FR-ONB-003).
9. **Rahasia:** kunci penandatangan rilis tidak pernah masuk repo. Pembangunan rilis membaca dari secret CI/variabel lingkungan. `.gitignore` mencakup `*.jks`, `*.keystore`, `local.properties`.
10. **Lingkup:** jangan mengerjakan v1.1/v2/ditunda (Tizen, webOS, WoL, widget, makro, host app, Shizuku/ADB, HOGP, Roku, Vidaa, Fire TV, Apple TV, ESP32). Kerangka ekstensi boleh ada (antarmuka `TvDriver`), implementasinya tidak.

---

## 6. Lingkungan awal (periksa sebelum menulis kode)

Jalankan dan catat hasilnya di `PROGRESS.md`:
- OS dan arsitektur, versi JDK, Gradle (wrapper), Android SDK (`ANDROID_HOME`, `sdkmanager --list_installed`), apakah `adb`, `apkanalyzer`, `aapt2` tersedia, apakah ada akses jaringan ke Maven (Google/Central) dan GitHub.
- Bila SDK/JDK tidak ada: pasang lewat cara resmi bila bisa. Bila tidak bisa (jaringan dibatasi), jangan memalsukan build. Kerjakan modul JVM murni (`core-protocol`, logika orkestrator, parser) yang bisa dibangun dengan JDK + Gradle, tandai modul Android sebagai "belum bisa dibangun di lingkungan ini", dan beri pemilik perintah tepat untuk menjalankannya.
- Tidak ada perangkat Android, TV, atau emulator HID/IR yang bisa diandalkan. Semua verifikasi perilaku perangkat adalah **PENDING-DEVICE**.

---

## 7. Keputusan default untuk butir terbuka PRD (pakai kecuali pemilik mengubah)

| Butir | Default eksekusi | Catatan |
|---|---|---|
| Q-03 minSdk | **28** | Android 8 ke bawah tidak didukung. Tulis di README. |
| Q-05 | Apache-2.0, gratis, UI ID+EN, STT on-device tidak wajib | |
| Q-10 port | Pairing **6467**, kontrol **6466**, wake **6465** | Sumber sekunder bertentangan. Jadikan port **konstanta terkonfigurasi** dengan satu tempat definisi. Tulis tes terhadap mock. Verifikasi nyata = PENDING-DEVICE (S-01 + Wireshark). |
| targetSdk | **36** | FR-SET-003: bangun alur izin `ACCESS_LOCAL_NETWORK`/picker lebih dulu, tapi jangan menaikkan ke 37. |
| Q-18 | Jangan mendeklarasikan `BLUETOOTH_ADVERTISE`/`BLUETOOTH_SCAN` bila tidak terbukti perlu. Verifikasi di dokumentasi; bila ragu, jadikan ADR dan minta uji API 31+ ke pemilik. | |
| Q-16 | Coba kunci Keystore untuk TLS client auth. Bila tidak bisa, kunci terenkripsi Keystore. | ADR wajib. |
| E-01 CDM | Implementasi di belakang feature flag, default **mati**. | Hasil HyperOS = PENDING-DEVICE. |
| FR-BT-008 HOGP | Tidak diimplementasikan di v1. | |
| FR-PWR-002 (6465) | Implementasi di belakang flag eksperimental, default **mati** di build stabil, dengan fallback IR. | FR-SET-002. |
| Descriptor HID | Seperti FR-BT-006, dengan profil alternatif "Consumer-only" sebagai opsi. Uji byte array descriptor dengan tes. | |
| Target APK | Pakai H-05 (≤8 MB per-ABI) sebagai gerbang CI sementara. Laporkan ukuran nyata. | Final ditentukan pemilik. |

Bila memilih default lain, tulis ADR.

---

## 8. Rencana eksekusi (kerjakan berurutan; satu milestone selesai penuh sebelum berikutnya, kecuali dinyatakan paralel)

### M0 — Fondasi repo
Isi: struktur modul, Gradle + version catalog, `LICENSE`/`NOTICE`/`CONTRIBUTING`/`SECURITY`/`CHANGELOG`, template issue (bug+log, laporan kompatibilitas TV, kode IR baru), CI GitHub Actions (build, tes, lint, audit izin, audit dependensi terlarang, ukuran APK), `.gitignore`, `PROGRESS.md`, `traceability.md`, ADR 0001 (struktur modul).
Selesai bila: build kosong hijau di CI lokal/skrip; skrip `scripts/check-permissions` mencetak daftar izin dari APK dan gagal bila ada izin di luar daftar §11 PRD; skrip audit dependensi gagal bila ada SDK analitik/iklan.

### M1 — `core-protocol` (JVM murni)
Isi: model pesan Remote v2 (protobuf dari sumber publik, provenance dicatat), pembingkaian pesan (varint length-prefix, verifikasi dari sumber), logika pairing (perhitungan secret/kode hex, verifikasi dari sumber), pembangkit `ime_counter`/`field_counter`, enkode key event, deep link, voice (begin/chunk/end), wake handshake, parser TXT mDNS (`wp`). **Mock server TLS Remote v2** untuk tes (pairing sukses/gagal, ping/keepalive, IME, status, putus mendadak).
Selesai bila: tes round-trip untuk semua pesan, tes pairing sukses dan kode salah (S-02), tes IME counter (FR-KBD-002), semua hijau tanpa Android.

### M2 — `driver-atv` (FR-DISC, FR-NET, FR-VOI-001, FR-PWR-001/002, FR-SEC-002)
Isi: discovery `NsdManager` dengan multicast lock ≤30 detik dan deduplikasi (FR-DISC-001), tambah manual via IP dengan probe 6466→6467→6465 (FR-DISC-002), pairing hex (FR-DISC-003), sesi persisten dengan keepalive (FR-NET-001), key event dengan keyup `finally` (FR-NET-002), status (FR-NET-003), deep link dan pencarian (FR-NET-004/005), reconnect berbasis identitas tersimpan dengan backoff 1-2-4-8-16-30 detik ±20% jitter (FR-NET-006), TOFU (FR-SEC-002), voice push-to-talk (FR-VOI-001), power cerdas (FR-PWR-001), wake 6465 eksperimental (FR-PWR-002).
Selesai bila: seluruh KT yang bisa diuji terhadap mock lulus (termasuk sertifikat TV berubah → ditolak, S-02, S-10 versi mock); sisanya PENDING-DEVICE.

### M3 — `driver-ir` dan `ir-db` (FR-IR, FR-KBD-005)
Isi: pembungkus `ConsumerIrManager` (deteksi emitter, carrier, transmit di thread latar, tolak pola ≥2 detik, tekan-tahan = transmit berulang), parser `.ir` Flipper (protokol dikenal ditolak/diterima sesuai FR-IR-005), konversi protokol ke pola µs dengan tes terhadap vektor yang diverifikasi dari spesifikasi protokol (jangan mengarang vektor; turunkan dari spesifikasi atau berkas contoh nyata di Flipper-IRDB), impor DB dengan `PROVENANCE.json` dan validasi CI, logika wizard "coba kode" (FR-IR-003).
Selesai bila: tes parser dengan berkas `.ir` nyata, tes batas durasi, tes provenance CI. Pengiriman IR fisik = PENDING-DEVICE (S-15).

### M4 — `driver-bthid` (FR-BT)
Isi: **state machine murni di JVM** persis §9.3 PRD (token generasi, timeout per state, status hanya dari callback), deteksi profil tidak tersedia (5 detik), deteksi konflik `registerApp`, re-register otomatis, reconnect otomatis dengan berhenti agresif setelah 3 kegagalan, backoff minimum 2 detik, descriptor default dan "Consumer-only" (uji byte array), teks ASCII/US ke scancode dengan Shift dan peringatan non-ASCII (FR-BT-007), `finally` untuk key-up. Adaptor Android tipis di atas `BluetoothHidDevice` dengan antarmuka palsu untuk tes.
Selesai bila: tes waktu-virtual untuk setiap transisi dan timeout §9.3, tes callback basi diabaikan, tes `connect()` tanpa callback kembali ke REGISTERED setelah 15 detik, sanity mutation pada state machine tercatat. Semua perilaku nyata = PENDING-DEVICE (S-05..S-09).

### M5 — Orkestrator, data, layanan (FR-FB, FR-ROOM, FR-SVC, FR-SET-004)
Isi: `RemoteController` dengan prioritas per `Cap`, histeresis (sehat setelah 2 sukses; gagal setelah 2 timeout dalam 30 detik; pergantian maksimal 1 kali per 10 detik), transparansi fallback (FR-FB-002), kill switch/feature flag per driver (FR-SET-002), Room (Room > Tv > Channel), `CredentialStore`, FGS `connectedDevice` dengan prasyarat runtime dan penanganan galat tanpa crash (FR-SVC-001), notifikasi dengan kontrol (FR-QS-001), tile (FR-QS-002), "Lupakan TV" menghapus kunci dan pin (FR-SET-004).
Selesai bila: tes orkestrator (termasuk skenario Remote v2 putus → volume lewat HID/IR → indikator berubah), tes migrasi Room, tes penghapusan kredensial.

### M6 — UI (FR-KBD, FR-TP, FR-ONB, FR-HLT, FR-SET, §10)
Isi: tema + token, layar remote utama, pemilih TV/Room, **panel keyboard persisten non-modal** (Hidden/Peek/Expanded, `skipHiddenState=false`, drag hanya lewat handle, `imePadding()`, tombol eksplisit untuk TalkBack), `TextInputDriver` SNAPSHOT/KEYS_ONLY/NONE dengan debounce, draft lokal, panel otomatis dari `RemoteImeShowRequest`, touchpad (gesture ke D-pad, mode mouse HID), onboarding ≤3 layar ke remote pertama pada jalur Google TV, izin tepat waktu, layar Kesehatan Koneksi (FR-HLT-001/002) termasuk wizard OEM §12 dengan intent Autostart dibungkus try/catch dan fallback App info, pengaturan, Tentang/Lisensi, string ID+EN.
Selesai bila: tes ViewModel dan tes Compose untuk perilaku keyboard sheet (swipe handle Peek→Hidden, drag dari touchpad tidak menggeser sheet), tes semantik aksesibilitas, tes rotasi/tema/locale tidak menghilangkan state (S-17), lint tanpa string hard-coded, pseudo-locale lulus.

### M7 — Pengerasan dan audit
Isi: R8 tanpa obfuscation agresif, `apkanalyzer` ukuran + gerbang +10% dari baseline, `aapt2 dump permissions` cocok §11 PRD, audit dependensi (nol SDK terlarang), tes redaksi log (FR-SEC-001), pengecualian backup terverifikasi dari manifest, StrictMode bersih di tes instrumentasi yang bisa dijalankan, pindai lisensi dependensi (`NOTICE` lengkap), cek tidak ada `INTERNET` yang dipakai di luar soket LAN (tinjauan kode).
Selesai bila: semua skrip audit hijau dan hasilnya tercatat di `docs/audit-v1.md` dengan perintah dan keluaran.

### M8 — Dokumentasi, lembar uji perangkat, rilis
Isi:
- `README.md` (Indonesia, ringkas, jujur: apa yang didukung dan tidak, matriks §6, cara membangun, cara kontribusi kode IR, kebijakan privasi singkat, penafian merek).
- `docs/compat/` dengan templat laporan kompatibilitas TV.
- `docs/device-tests/S-01.md … S-21.md`: setiap skenario S-xx berisi prasyarat, langkah persis, hasil yang diharapkan, tabel hasil kosong (tanggal, perangkat, versi OS/firmware, lulus/gagal, catatan, lampiran log). Serta `docs/device-tests/fase0-spike.md` yang menjawab Q-10, Q-11, Q-14, Q-15, Q-16, Q-18 dan mengukur H-01..H-11.
- Alur rilis CI: APK per-ABI + universal, tanda tangan dari secret, SHA-256, sidik jari sertifikat; build reproducible (dependensi terkunci, `SOURCE_DATE_EPOCH`). Sertakan skrip verifikasi lokal bila keystore tersedia.
- `docs/PRD-conformance.md`: tabel akhir semua FR/NFR v1 dengan status: `Selesai-tes-JVM`, `Selesai-tes-mock`, `PENDING-DEVICE`, `Tidak-dikerjakan (alasan)`.
Selesai bila: dokumen lengkap, link internal tidak patah, tidak ada klaim yang tidak bisa dibuktikan.

**Gerbang rilis:** jangan membuat tag `v1.0.0` dan jangan menulis "stabil" di README sebelum pemilik mengisi hasil uji perangkat untuk S-01, S-05, S-07, S-10, S-12 minimal. Hasilkan hanya `v1.0.0-rc` (pra-rilis) dengan catatan "belum tervalidasi di perangkat".

---

## 9. Pemeriksaan akhir mandiri (jalankan sebelum melapor selesai)

Kerjakan sebagai daftar periksa nyata dan catat hasilnya di `docs/audit-v1.md`:

1. `git status` bersih; semua pekerjaan ter-commit; build + tes + lint hijau dari keadaan bersih (`./gradlew clean` lalu perintah penuh).
2. Setiap FR/NFR Must dan Should v1 ada di `traceability.md` dengan tes atau status PENDING-DEVICE yang beralasan. Tidak ada FR yang diam-diam hilang.
3. `grep -rn "TODO\|FIXME"` hanya menemukan butir ber-ID PRD.
4. `grep` untuk pola terlarang: `!!`, `GlobalScope`, `Thread.sleep`, `catch (e: Exception) {}`, `Log.` dengan data sensitif, `TrustManager` permisif, `printStackTrace`. Nol temuan di kode produksi.
5. Daftar izin APK sama persis dengan §11 PRD (tidak lebih).
6. Nol dependensi analitik/iklan/crash-reporting; `NOTICE` mencantumkan semua dependensi dan sumber protokol/IR.
7. Tidak ada berkas dari sumber berlisensi terlarang; setiap berkas IR punya provenance.
8. Semua string UI ada di resources (ID+EN); tidak ada hard-coded string (lint).
9. Setiap klaim di README dan docs dapat ditelusuri ke tes, ADR, PRD, atau label ketidakpastian.
10. Baca ulang diff keseluruhan sekali sebagai peninjau yang skeptis: cari kode yang tampak benar tapi tidak pernah dipanggil, tes yang tidak pernah bisa gagal, dan nama yang menyiratkan perilaku yang tidak ada.

Bila ada butir gagal: perbaiki, bukan dicatat lalu diabaikan, kecuali penyebabnya hambatan lingkungan (nyatakan).

---

## 10. Format laporan akhir (satu pesan, ringkas, tanpa basa-basi)

1. **Status:** satu kalimat jujur (mis. "Kode v1 lengkap dan lulus tes unit/mock; belum ada validasi perangkat.").
2. **Bukti:** perintah build/tes/lint beserta ringkasan hasil (jumlah tes lulus/gagal) dan ukuran APK terukur.
3. **Tabel konformansi ringkas:** jumlah FR per status (Selesai-tes-JVM / Selesai-tes-mock / PENDING-DEVICE / Tidak-dikerjakan).
4. **Keputusan yang kamu ambil sendiri** (tautan ADR) dan asumsi yang dipakai.
5. **Yang harus dilakukan pemilik:** daftar bernomor, terurut, tiap butir menyebut berkas lembar uji yang dipakai.
6. **Risiko dan hal yang belum diketahui** yang ditemukan selama pengerjaan (dengan label).
7. **Sumber** yang dipakai (tautan resmi).

Dilarang dalam laporan: ringkasan langkah demi langkah apa yang kamu lakukan, pujian terhadap hasil sendiri, dan klaim tanpa bukti.

---

## 11. Larangan ringkas (baca ulang bila ragu)

- Jangan mengarang. Jangan menebak versi, port, field, atau perilaku. Verifikasi atau beri label.
- Jangan mengklaim sudah diuji di perangkat. Jangan mengklaim menjalankan sesuatu yang tidak kamu jalankan.
- Jangan menyalin kode berlisensi terlarang atau tanpa lisensi. Jangan membundel sertifikat/kunci pihak lain.
- Jangan menambah izin, SDK pihak ketiga, atau fitur di luar lingkup v1.
- Jangan melemahkan tes agar lulus. Jangan menyembunyikan galat.
- Jangan membuat tag rilis stabil sebelum gerbang rilis terpenuhi.
- Jangan berhenti sebelum Bagian 9 dijalankan dan Bagian 10 dikirim, kecuali terblokir sesuai Bagian 2.5 (dan bila terblokir, laporkan dengan format yang sama).
