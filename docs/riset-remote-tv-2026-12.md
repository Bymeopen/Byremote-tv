# Riset remote TV (24 Des 2026)

Label: **[Fakta]** ada di sumber yang ditautkan; **[Kode]** dicek di kode repo; **[Pendapat]** saran.

| Temuan | Status di Byremote |
|---|---|
| [Fakta] Pembaruan Play Store di Android/Google TV (Agu 2026) merusak peluncuran `market://launch?id=`; deep link aplikasi tetap jalan ([HA #179685](https://github.com/home-assistant/core/issues/179685), [AVA](https://support.ava.com/hc/en-us/articles/38717944348061-Fix-for-Google-TV-Android-TV-App-Launching-Broken-by-Google-s-Play-Store-Update-in-August-2026)) | [Kode] Aman: pintasan bawaan memakai deep link; `market://` hanya cadangan terakhir pintasan Play Store |
| [Fakta] `androidtvremote2` 0.3.3: teks diabaikan/urutan salah bila `ime_counter` ditimpa `batch_edit`; kursor harus setelah teks ([rilis](https://github.com/tronikos/androidtvremote2/releases)) | [Kode] Sudah sesuai (`RemoteEngine`, `RemoteCommands.text`) |
| [Fakta] 0.3.2: varint terbelah antar-baca; potongan suara terakhir di bawah 8 KB ditolak (sumber sama) | [Kode] Sudah sesuai (`FrameDecoder` + fuzz; padding setelah pemotongan) |
| [Fakta] Android 17: akses LAN butuh izin `ACCESS_LOCAL_NETWORK` bila targetSdk ≥37; targetSdk ≤36 masih diberi izin implisit, sementara ([dokumen](https://developer.android.google.cn/privacy-and-security/local-network-permission)) | [Kode] targetSdk 36, aman sekarang. Sebelum naik ke 37: tambah izin atau pemilih `NsdManager` |
| [Fakta] Aplikasi remote lain menawarkan banyak merek lewat Wi-Fi (Roku, Fire TV, VIDAA, Vizio, Sony, Philips) ([contoh listing](https://play.google.com/store/apps/details?hl=en&id=codematics.universal.tv.remote.control)) | [Kode] Byremote: Android TV v2, Samsung, LG, IR, Bluetooth HID. Belum: Roku, Fire TV lewat Wi-Fi |

## Peluang [Pendapat], belum dikerjakan
1. Buka aplikasi apa pun lewat `https://play.google.com/store/apps/details?id=<paket>` lalu tombol OK. Cara ini dilaporkan bekerja oleh pengguna Home Assistant di utas #179685; belum dicoba di TV Polytron.
2. Dukungan Roku (protokol HTTP terbuka, ECP) untuk memperluas merek. Belum diriset rinci.
3. Rencana izin LAN sebelum targetSdk 37.
