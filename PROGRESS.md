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
| M3 driver-ir/ir-db | TODO | |
| M4 driver-bthid | TODO | |
| M5 orkestrator/data/layanan | TODO | |
| M6 UI | TODO | |
| M7 pengerasan/audit | TODO | |
| M8 dokumen/lembar uji/rilis | TODO | |

## Temuan proses
- JUnit 5 mengabaikan diam-diam metode tes yang tidak mengembalikan `Unit`. Hampir separuh `ControlSessionTest` tidak berjalan dan mutasi pertama lolos. Diperbaiki; `scripts/check-test-counts.py` kini membandingkan jumlah `@Test` dengan hasil XML dan dijalankan di CI.

## Keputusan terbuka
- Q-17b: lisensi `polo.proto` di AOSP belum diverifikasi (lihat NOTICE).
- Namespace `id.byremote.tv` bersifat sementara (ADR 0001).
- Mock server TLS Remote v2 ditaruh bersama transport TLS (M2) karena butuh soket; mesin pesan sudah teruji tanpa I/O.

## Langkah berikutnya
1. M3: `driver-ir` + `ir-db` (parser `.ir`, konversi protokol, batas 2 detik, wizard). Lalu M4 `driver-bthid`.
2. M5: adaptor Android NSD + Keystore, orkestrator, Room, FGS.
