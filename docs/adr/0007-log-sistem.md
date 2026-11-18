# ADR 0007 — Log sistem lokal

Permintaan pemilik: fitur "log full system". Diartikan sebagai log lintas sistem yang bertahan setelah proses mati, dengan layar untuk melihat, menyaring, menyalin, membagikan, dan menghapus. Tetap lokal (PRD §15: tanpa jaringan, tanpa analitik).

| Keputusan | Alasan |
|---|---|
| Satu `DiagLog` dengan level DEBUG/INFO/WARN/ERROR; DEBUG hanya bila "Log rinci" dinyalakan (mati default) | Log rinci mencatat tiap tombol dan perintah; tidak semua orang menginginkannya |
| Redaksi tidak berubah dan berlaku di semua level (nama field sensitif, IP/MAC, token 6-hex, hex ≥32); karakter kontrol di nilai diganti spasi | Mencegah pemalsuan baris log lewat `\n` |
| Persistensi: dua berkas bergilir ≤1 MB di `filesDir/logs` (`LogFile`); ditulis di thread latar; dikecualikan dari backup (aturan backup sudah mengecualikan `file`) | Bertahan setelah crash; tidak membebani thread utama |
| Crash: hanya nama kelas + 6 frame (`CrashFormat`), **tanpa pesan pengecualian**; ditulis ke berkas sebelum proses mati; penangan bawaan tetap dipanggil | Pesan pengecualian bisa memuat data pengguna |
| `AppLog` dipisah dari `AppContainer` | Penangan crash tidak boleh membangun graf berat (Keystore, Room, Bluetooth), apalagi saat sedang crash |
| Bagikan lewat `FileProvider` (`cache/logs`, tidak diekspor) dengan pemilih sistem; papan klip dibatasi 200.000 karakter terakhir | Batas Binder ±1 MB; berkas memuat semuanya |
| Laporan memuat potret sistem (versi, SDK, model, izin, Wi-Fi/Bluetooth/IR, status saluran, pengaturan, flag) **tanpa** serial/ID perangkat/IP/MAC | Berguna untuk diagnosis tanpa mengidentifikasi |
| Layar menampilkan maks 500 baris terbaru; tingkat ditulis sebagai teks selain warna | Performa dan keterbacaan |

Batas yang jujur: isi log tidak dijamin bebas dari data pribadi pada versi mana pun; redaksi bersifat best-effort dan pengguna diingatkan memeriksa sebelum membagikan. Perilaku penulisan berkas pada perangkat nyata, sistem berbagi, dan ukuran log pada pemakaian panjang: PENDING-DEVICE.

## Perluasan (v2): log lintas semua lapisan

Permintaan pemilik: "log perluas lagi untuk semua detailnya". Yang ditambahkan, dengan aturan privasi yang sama:

| Area | Peristiwa (awalan → kategori layar) | Yang TIDAK pernah dicatat |
|---|---|---|
| Jaringan/TLS | `tls_connect_start/connected/failed/rejected_non_lan` (protokol, cipher, tahap, ms), `net_caps/link/env`, `nsd_*` | alamat IP (hanya keluarga, panjang prefiks, jumlah DNS), SSID/BSSID |
| Pairing | `pair_start/phase/code_requested/code_sent/result` (hasil, alasan, ms) | kode, hash, rahasia |
| Sesi kontrol | `atv_ready/closed/event/hold_*/text_send/voice_*/…` (penyebab, uptime, byte/frame), `reconnect_*` | isi ketikan (hanya jumlah karakter), nama aplikasi, audio; digit → `DIGIT` |
| Bluetooth HID | `hid_state/input/notice/reconnect_wait/timeout`, `hid_platform_*`, `hid_text/keyboard_key/consumer` | isi report, teks; scancode digit disamarkan |
| IR | `ir_send` (pulsa, total µs, carrier), `ir_driver_ready`, `ir_cmd_*` | kode per digit |
| Orkestrator | `ctl_cmd` (cap, kanal, hasil, fallback, ms) → statistik latensi p50/p95 di laporan | isi perintah |
| Sistem | `sys_env` per kelompok (perangkat, layar, daya, fitur, radio), `net_env`, `activity_*`, `config_changed`, `svc_*`, `tile_*`, `trim_*` | serial, ID perangkat, ID iklan |

Layar Log mendapat chip kategori (`LogCategory`, dari awalan nama peristiwa) dan kolom pencarian; laporan memuat ringkasan (hitung level, peristiwa teratas, latensi). `check-log-events.py` menggagalkan nama field sensitif dan nama peristiwa non-literal. Perilaku pada perangkat nyata (mis. apakah `getMemoryInfo`/standby bucket tersedia di vendor tertentu): PENDING-DEVICE.
