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
Catatan: AGP 9.x belum dicoba di repo ini; kompatibilitas dengan Gradle 9.9.1 harus dibuktikan oleh build nyata (M0b).

## Milestone
| M | Status | Bukti |
|---|---|---|
| M0 Fondasi | DOING | JVM: repo, wrapper, katalog, LICENSE/NOTICE/CONTRIBUTING/SECURITY/CHANGELOG, ADR 0001, skrip audit (teruji), CI. Sisa: modul Android (`app`, `driver-*`, `data`) + audit izin pada APK nyata |
| M1 core-protocol | DONE (JVM) | `./gradlew :core-protocol:test` → 43 tes, 0 gagal; sanity mutation `PairingSecret` (4 tes merah, dikembalikan, hijau lagi). Sisa M1: mock server TLS (dipindah ke M2 bersama transport, lihat bawah) |
| M2 driver-atv | TODO | |
| M3 driver-ir/ir-db | TODO | |
| M4 driver-bthid | TODO | |
| M5 orkestrator/data/layanan | TODO | |
| M6 UI | TODO | |
| M7 pengerasan/audit | TODO | |
| M8 dokumen/lembar uji/rilis | TODO | |

## Keputusan terbuka
- Q-17b: lisensi `polo.proto` di AOSP belum diverifikasi (lihat NOTICE).
- Namespace `id.byremote.tv` bersifat sementara (ADR 0001).
- Mock server TLS Remote v2 ditaruh bersama transport TLS (M2) karena butuh soket; mesin pesan sudah teruji tanpa I/O.

## Langkah berikutnya
1. M0b: buat modul Android `app` kosong dengan AGP 9.5.1, buktikan `assembleDebug` + `lintDebug`; bila AGP 9.x gagal, catat dan pilih versi stabil sebelumnya lewat ADR.
2. Jalankan `scripts/check-permissions.sh` pada APK debug nyata.
3. M2: transport TLS + sesi pairing/kontrol di `driver-atv` + mock server TLS, TOFU, reconnect backoff, keyup `finally`.
