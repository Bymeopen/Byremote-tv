# Riset hubungan remote ↔ TV (Wi-Fi dan Bluetooth), 16 Des 2026

Dasar: log nyata Redmi/Xiaomi dan Oppo (build 75–91), pustaka referensi `androidtvremote2` (tronikos, kode dibaca langsung), dan tes otomatis. Tidak ada TV fisik di lingkungan pengembangan; semua "terbukti" di bawah berarti terbukti oleh tes terhadap TV tiruan (`MockTv`) atau log nyata.

## Wi-Fi (Android TV Remote v2, TLS 6466/6467)
| Perilaku | Referensi | Aplikasi | Status |
|---|---|---|---|
| Ping dibalas `ping_response.val1 = request.val1` | ya | ya | sama |
| Konfigurasi/`set_active` dibalas dengan fitur aktif | ya | ya | sama |
| Teks lewat `ime_batch_edit` (insert, start=end=len) memakai counter dari `ime_key_inject`/`show_request` | ya | ya | sama; tes `sendTextUsesCountersAnnouncedByTv` |
| Idle: koneksi dianggap mati bila 16 dtk tanpa pesan dari TV **atau kiriman klien** | 16 dtk, direset oleh kedua arah | dulu 10 dtk, hanya pesan TV | **cacat ditemukan, diperbaiki (build 93)** |
| TV memutus setelah 3 ping tak terjawab (≈15 dtk); TV hanya mengirim ping saat tidak ada perintah | disebut di kode referensi | tidak dipertimbangkan | **sumber `IDLE_TIMEOUT` palsu** (log Oppo: ping terakhir 1797357907, tombol dikirim 909–915, lalu timeout 917) |

Temuan lain dari log:
- **Pairing hilang di TV** (hotel/TV direset): TLS selesai lalu TV memutus tanpa data, berulang (88×). Dulu percobaan tak berujung; kini berhenti setelah 3× dan menawarkan pasang ulang (terbukti pada log 01:34: pasang ulang berhasil, Wi-Fi `OK`).
- Jalur teks: kode tombol huruf tidak tampil di kolom pencarian YouTube/Play Store (log Oppo), jalur IME dipakai bila TV sudah mengumumkan kolom aktif (build 89; belum terbukti di TV Polytron).
- TV hotel di luar jangkauan/tidur: 56 `IO_ERROR` tanpa data (EHOSTUNREACH/TIMEOUT); pemulihan bertahap bekerja.

## Bluetooth (HID klasik dan BLE/HOGP)
- BLE: HP adalah peripheral; **TV yang menyambung**. Upaya sambung dari HP selalu timeout (log) → dihentikan (build 83).
- Setelah TV memutus, iklan BLE dimulai ulang dengan callback lama → `ALREADY_STARTED` (error=3) → HP tak terlihat → TV baru menyambung >100 dtk; pendaftaran baru membuat TV menyambung <2 dtk (4 kejadian di log). Perbaikan: callback baru + ulang sekali (build 87). **Belum terbukti di perangkat.**
- Class of Device/appearance tidak bisa diatur aplikasi biasa; apakah HP muncul di "Mencari aksesori" TV tidak terbukti.
- Wi-Fi dan Bluetooth satu TV sengaja entri terpisah (permintaan pengguna, build 90).

## Tes yang menutup area ini
`ControlSessionTest` (handshake, teks, idle dua arah), `ReconnectTest`/`ReconnectChaosTest` (backoff, penolakan pairing), `BtHidManagerTest` (negara HID, BLE tanpa dial-out), `RemoteControllerTest` (fallback saluran), `PointerMotionTest`, `FileShareServerTest`.

## Belum bisa dibuktikan tanpa TV/HP nyata
Keyboard IME di TV HKC Polytron; BLE reconnect setelah perbaikan iklan; TV menerima tautan berkas; kode AC yang cocok.
