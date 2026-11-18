# PROGRESS — Byremote TV v1
Baca ini, `docs/traceability.md`, dan `git log --oneline -20` di awal setiap sesi. Tidak ada push ke GitHub (instruksi pemilik).

## Lingkungan (dicek 2026-11-18)
| Item | Hasil |
|---|---|
| OS/arsitektur | Linux 6.18, x86_64 |
| JDK | OpenJDK 21.0.13 |
| Gradle | wrapper 9.9.1 (terpasang sistem 8.14.3 hanya untuk membuat wrapper) |
| Android SDK | `/opt/android-sdk` (`ANDROID_HOME`): cmdline-tools 23.0, platform android-36, build-tools 36.0.0, platform-tools 37.0.1 |
| `aapt2` | ada (build-tools 36.0.0); `adb` ada tetapi **tidak ada perangkat/emulator** |
| Jaringan | Maven Google/Central, dl.google.com, GitHub raw: terjangkau; Central sempat 429 sesaat (transien) |
| Perangkat/TV/emulator HID-IR | tidak ada. Semua perilaku perangkat = PENDING-DEVICE |

Versi (dari metadata Maven stabil, 2026-11-18): AGP 9.5.1, Kotlin 2.4.21, Compose BOM 2026.09.00, coroutines 1.11.0,
protobuf 4.36.2, Room 2.8.5, lifecycle 2.11.0, activity-compose 1.13.0, BouncyCastle 1.87 (hanya tes).
AGP 9.5.1 + Gradle 9.9.1 + Kotlin 2.4.21: terbukti membangun (M0).

## Milestone
| M | Status | Bukti |
|---|---|---|
| M0 Fondasi | DONE | repo, wrapper 9.9.1, katalog, dokumen kebijakan, ADR 0001, skrip audit teruji, CI, modul `app` kosong: `:app:assembleDebug`, `:app:lintDebug`, `:app:testDebugUnitTest`, `:app:assembleRelease` sukses (AGP 9.5.1); `check-permissions.sh` pada APK debug nyata: OK; APK rilis R8 kosong 68.007 byte |
| M1 core-protocol | DONE (JVM) | `./gradlew :core-protocol:test` → 43 tes, 0 gagal; sanity mutation `PairingSecret` (4 tes merah, dikembalikan, hijau lagi). Sisa M1: mock server TLS (dipindah ke M2 bersama transport, lihat bawah) |
| M2 driver-atv | DONE (JVM+mock) | `driver-atv` (JVM): TLS pin TOFU, PairingSession, ControlSession (keyup `finally`, voice, power cerdas), backoff/Reconnector, probe port, dedup discovery, wake 6465 (eksperimental). 43 tes terhadap mock TLS. Mutasi: keyup/finally (2 dan 1 tes merah), pin TOFU (5 merah), backoff (1 merah); dipulihkan, hijau. **Sisa M2 → M5**: adaptor Android `NsdManager` + multicast lock ≤30 s dan identitas klien Android Keystore (Q-16) di `app`; reconnect berbasis IP-terakhir-lalu-discovery dirangkai di orkestrator |
| M3 driver-ir/ir-db | DONE (JVM) | `driver-ir`: parser `.ir`, encoder NEC/NECext/Samsung32/RC5/SIRC/SIRC15/SIRC20 + raw, batas <2 s, `IrSender` (di luar main thread, tekan-tahan = kirim berulang), pemilih carrier, wizard. 32 tes; encoder dicocokkan dengan 5 tangkapan raw nyata (NEC, Samsung32, SIRC; RC5 hanya vs spesifikasi). Mutasi: inversi NEC (2 merah), batas 2 s (1), wizard (2), hold (JVM tes macet → gagal). `ir-db`: 85 berkas MIT + provenance (ADR 0003). **Sisa → M5**: adaptor `ConsumerIrManager` di `app` + FR-IR-001 deteksi emitter, FR-IR-005 impor berkas di UI. Kaseikyo/RC6/RCA/RC5X/Pioneer belum didukung (ditolak dengan nama) |
| M4 driver-bthid | DONE (JVM) | `driver-bthid`: `BtHidManager` (state machine §9.3 berbasis channel, token generasi, timeout per state, deteksi profil/konflik, re-register, reconnect 2-4-8 s lalu menyerah), descriptor + report builder, scancode ASCII US (tes keunikan seluruh ASCII cetak), `HidInput` (key-up di `finally`, mouse dipecah). 38 tes waktu virtual. Tes menemukan bug indeks backoff (diperbaiki). Mutasi: token generasi (2), timeout CONNECTING, ambang menyerah, key-up, Shift: semua terdeteksi; 1 mutan ekuivalen → kode mubazir dihapus. **Sisa → M5**: adaptor `BluetoothHidDevice` di `app`, FGS. Semua perilaku nyata PENDING-DEVICE (S-05..S-09) |
| M5 orkestrator/data/layanan | DONE (JVM+kompilasi) | `controller` (orkestrator, DiagLog, ForgetTv); driver `TvDriver` per saluran (`AtvTvDriver`, `HidTvDriver`, `IrTvDriver`) dengan tes; `data` (Room v1: Ruang>TV>Saluran, skema diekspor) 8 tes Robolectric termasuk `MigrationTestHelper` validasi skema; `app`: `AppContainer`, `TvSessionManager` (reconnect: IP terakhir lalu mDNS), `ConnectionService` (FGS `connectedDevice`, notifikasi + aksi, berhenti 5 mnt tanpa UI), `RemoteTileService`, manifest + izin, aturan backup, string ID+EN. **254 tes JVM/Robolectric hijau (setelah review)**; `:app:lintDebug` bersih; APK rilis R8 340.708 byte; `check-permissions.sh` pada APK rilis nyata: 12 izin, sesuai PRD §11. **Tidak teruji tanpa perangkat**: adaptor HID/IR/NSD/Keystore, FGS, notifikasi, tile, R8 vs protobuf-lite (ada aturan keep, belum dijalankan), Keystore untuk TLS klien (Q-16) |
| M6 UI | DONE (JVM+Robolectric+kompilasi) | 9 layar Compose stateless (Remote, Papan ketik/Aplikasi, Touchpad penuh, Onboarding, Pairing, Kesehatan, Pengaturan, Lupakan, Tentang) + `AppViewModel`; keputusan pemilik (ADR 0006): teks tanpa kata ganti, Power ditahan 0,5 dtk, volume fisik & aksi notifikasi mati default. Logika UI di JVM (`controller/ui`: sheet, hold Power, kode pairing, gestur, onboarding, kesehatan, `RemoteUiState`). Tes: **369 hijau seluruh modul** (controller 93, app 55 termasuk Robolectric/Compose). `:app:lintDebug` bersih; APK rilis R8 3,16 MB (gerbang ≤8 MB); `check-permissions` 12 izin sesuai; `audit-forbidden-patterns` bersih; string ID+EN 209 (generator + cek parity/tanpa kata ganti). Temuan: tahan-Power yang sudah terkirim dianggap tap singkat saat dilepas (diperbaiki `hasFired`, mutasi tertangkap); loop hold dipindah dari `LaunchedEffect(state)` ke `launch` di gestur. **Tidak teruji tanpa perangkat**: TalkBack/Scanner (S-16), haptik, IME nyata, layout ukuran layar nyata. **Kekurangan yang tadinya tercatat sudah ditutup (lihat baris "Penutupan M6")** |
| Penutupan M6 (6 kekurangan) | DONE (JVM+Robolectric+kompilasi) | (1) `AtvTvDriver.attach` kini menutup sesi lama (bocor sebelumnya). (2) Discovery: entri dengan IP sama digabung dan "sudah dipasangkan" juga lewat IP terakhir; **dedup berdasarkan sidik jari sertifikat TIDAK dikerjakan**: butuh handshake TLS per TV sebelum pairing, belum bisa diverifikasi tanpa perangkat. (3) Baris Kesehatan "TV ditemukan" kini nyata (`TvPresence`, discovery ≤4 dtk, baris tampil dulu lalu diperbarui). (4) Teks non-ASCII via Bluetooth: peringatan inline saat mengetik menyebut karakter (per code point, emoji = satu), pesan kirim menyebut karakter yang dilewati; heuristik ganda di ViewModel diganti sumber tunggal `HidKeyboardText`. (5) FR-NET-004: pintasan aplikasi dapat disunting (tambah/ubah/hapus/bawaan, validasi `skema://tujuan`, maks 24, tersimpan, toleran data rusak). **Deviasi jujur**: protokol tidak membalas peluncuran tautan, jadi galat "aplikasi tidak terpasang" hanya bisa tampil di TV; ponsel hanya melaporkan gagal-kirim dan menampilkan petunjuk (verifikasi: S-03, PENDING-DEVICE). (6) APK debug 33,9 MB bukan bug: ±12.000 kelas Compose/Material3 tidak disusutkan di debug (kode aplikasi 857 kelas); rilis R8 3,3 MB. 424 tes hijau seluruh modul; 8 mutan tertangkap. |
| Log sistem (permintaan lanjutan) | DONE (JVM+Robolectric+kompilasi) | ADR 0007. `DiagLog` kini berlevel (DEBUG mati default, "Log rinci" di Pengaturan), `LogFile` (2 berkas bergilir ≤1 MB, thread latar, di luar backup), muat sesi sebelumnya, `SystemReport` (potret sistem tanpa ID/IP), `CrashFormat` (tipe+frame, tanpa pesan), penangan crash yang menulis ke berkas sebelum proses mati, pencatatan jaringan/Bluetooth/izin/navigasi/sesi TV/pairing/tombol (DEBUG). Layar **Log sistem** (filter level, salin, bagikan via FileProvider, hapus dengan konfirmasi). Tes: 401 hijau seluruh modul (controller 115, app 64); 6 mutan tertangkap. Temuan: membuat `container` di `Application.onCreate` merusak 55 tes dan akan membangun Keystore/Room saat start/crash → `AppLog` dipisah, ada tes penjaga; `flush()` tak terdeteksi karena tes bergantung waktu → berkas lambat disuntikkan. **PENDING-DEVICE**: penulisan berkas dan berbagi di perangkat nyata, ukuran log pemakaian panjang |
| M7 pengerasan/audit | TODO | |
| M8 dokumen/lembar uji/rilis | TODO | |

## Temuan proses
- JUnit 5 mengabaikan diam-diam metode tes yang tidak mengembalikan `Unit`. Hampir separuh `ControlSessionTest` tidak berjalan dan mutasi pertama lolos. Diperbaiki; `scripts/check-test-counts.py` kini membandingkan jumlah `@Test` dengan hasil XML dan dijalankan di CI.

- Basis CC0 Lucaslhm hanya 3 dari 397 berkas TV yang memenuhi syarat lisensi (ADR 0003); dipakai flipperdevices/IRDB (MIT). Polytron/Xiaomi/Aqua/Coocaa tanpa kode.
- `git sparse-checkout set docs` yang salah dijalankan di repo proyek (karena `cd` gagal) sempat menyembunyikan folder; dipulihkan dengan `git sparse-checkout disable`, tanpa kehilangan commit. Aturan: selalu `cd X || exit`.

- Ketegangan FR-BT-003 (≤60 s vs menyerah setelah 3 kali) diselesaikan di ADR 0004; perlu bukti S-07.

- Tinjauan bug (sebelum lanjut M5) menemukan dan memperbaiki: hex bertanda di parser `.ir`, IPv6 tidak disamarkan di log, exception driver menembus orkestrator, exception `transmit` menembus `IrSender`, toggle RC5 tetap, `start()` HID tidak idempoten, helper tes non-`Unit` (dua kali), `startForeground` bertipe butuh API 29 (lint), tes flaky karena TCP self-connect pada port ephemeral. Semua punya tes regresi.
- `advanceUntilIdle()` pada `runTest` tidak menjalankan tugas `backgroundScope`; tes memakai `runCurrent()`/`advanceTimeBy`.

## Review multi-agen M0–M5 (5 sub-agen: keamanan, protokol, HID/orkestrator, kualitas tes, IR/data/glue)
Semua temuan valid diperbaiki dengan tes regresi; mutasi atas perbaikan baru: 14 terdeteksi, 1 ekuivalen terdokumentasi (`invokeOnCancellation{abort()}` hanya membebaskan thread IO; soket sudah ditutup `readLoop`).
- Protokol/koneksi: race `close()` saat `open()`, soket bocor saat scope dibatalkan, tulis tanpa timeout (watchdog memutus TCP mentah; `SSLSocket.close()` ikut macet), `read` tidak bisa dibatalkan, backpressure event (DROP_OLDEST), backoff tidak direset oleh koneksi yang langsung mati, guard sesi suara, urutan pesan pairing divalidasi, sertifikat non-RSA tidak melempar mentah, TLS 1.2/1.3 saja, waktu tunggu wake akurat.
- HID: kesehatan DEGRADED memblokir fallback ke IR, hasil `sendReport` diabaikan, tanpa mutex per Report ID, jeda huruf ganda, proxy bocor saat rebind/disconnect-timeout, pergantian TV saat terhubung, koneksi dari TV tidak diingat, start()/BT-on tidak memulihkan ProfileUnavailable/Conflict.
- Orkestrator: thread-safety, timeout teks 3 s memotong tempelan, saluran gagal tidak pernah dicoba lagi (probe setengah-terbuka 30 s), `DiagLog` tipe-aman (nama peristiwa tetap, objek tidak di-toString, token 6-hex disamarkan).
- IR: BOM/komentar di header `.ir`, wizard memilih sinyal yang bisa di-encode + toggle RC5 bergantian, periode tekan-tahan awal-ke-awal, `!!` di produksi dihapus.
- Glue Android: multicast lock bocor, resolve NSD macet, proxy HID basi, crash Keystore/aset/`deactivate`, `CoroutineExceptionHandler`, jam monoton, BroadcastReceiver Bluetooth, `ir-db` jadi aset, `DIGEST_NONE` untuk Q-16 (belum terbukti).
- Skrip audit: `check-permissions` (paket sendiri saja), `audit-deps` (pola lebih lengkap, `files()`/.aar, gagal bila kosong), `check-ir-provenance` (sha256, pengecualian sempit), `audit-forbidden-patterns` (menemukan `!!` nyata), `test-scripts.sh` 33 skenario di CI.
- Dari review awal: `attach` dan dedup IP sudah ditutup (lihat Penutupan M6). Masih terbuka: dedup berdasarkan sidik jari (PENDING-DEVICE). `RECORD_AUDIO` dan dialog identitas berubah sudah ada di UI M6.

## Keputusan terbuka
- Q-17b: lisensi `polo.proto` di AOSP belum diverifikasi (lihat NOTICE).
- Namespace `id.byremote.tv` bersifat sementara (ADR 0001).
- Mock server TLS Remote v2 ditaruh bersama transport TLS (M2) karena butuh soket; mesin pesan sudah teruji tanpa I/O.

## Langkah berikutnya
1. M7 audit (R8, ukuran APK ≤+10%, izin, dependensi, log redaksi, backup, StrictMode, pindai lisensi → `docs/audit-v1.md`).
2. M8 README jujur, `docs/device-tests/S-01..S-21.md`, `fase0-spike.md`, `docs/PRD-conformance.md`, hanya `v1.0.0-rc`.
