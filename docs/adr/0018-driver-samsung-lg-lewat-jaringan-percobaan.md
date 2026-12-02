# ADR 0018: Driver Samsung Tizen dan LG webOS lewat jaringan (percobaan)

Status: diterima sebagai PERCOBAAN. Tanggal: 2026-12-01.

## Konteks
Aplikasi hanya mengontrol TV Android/Google TV lewat Wi-Fi (Remote v2); TV Samsung dan LG hanya lewat IR atau Bluetooth HID. Proxy pangsa merek di
Indonesia (Top Brand Index 2025, survei persepsi, bukan penjualan): LG 18,0%, Samsung 17,8%, Sharp 10,0%, Panasonic 6,3%, Polytron 5,7%. Riset
(4 agen, sumber komunitas) menyimpulkan Samsung dan LG bernilai tertinggi; Roku (kalimat ToS yang melarang aplikasi pihak ketiga di dokumen ECP),
Vizio, Fire TV, Apple TV, Hisense VIDAA (kredensial hak milik, tidak resmi) ditunda; Sony Bravia sebagian besar Android/Google TV (sudah tercakup
Remote v2) dan kode IRCC hanya dari sumber komunitas; Philips Android TV umumnya juga Remote v2.

## Keputusan
Modul baru `driver-vendor` tanpa dependensi baru: `MiniWebSocket` (RFC 6455 ditulis sendiri), `SamsungLink`, `LgLink`, `VendorTvDriver`, saluran
`ChannelType.VENDOR_LAN`. Samsung: WebSocket `/api/v2/channels/samsung.remote.control` (8002 wss lalu 8001 ws), token dari `ms.channel.connect`.
LG: SSAP `register` (PROMPT) lalu `client-key`; tombol lewat soket penunjuk. Protokol ditulis ulang dari fakta (bukan menyalin kode LGPL samsungtvws).
Keamanan: sertifikat self-signed dipin dengan sidik jari SHA-256 (sambungan pertama mencatat, berikutnya wajib sama); token/client-key dan pin disimpan
terenkripsi (AES-GCM, kunci pembungkus Keystore) di folder tanpa cadangan. Tujuan dibatasi alamat LAN. Kartu Samsung/LG di onboarding membuka layar
pemasangan (merek + alamat IP + izin di TV) dan diberi label percobaan; IR dan Bluetooth tetap tersedia.

## Konsekuensi
- Fungsi: navigasi, volume, dan daya mati (Samsung KEY_POWER toggle). Tidak ada teks, suara, peluncuran aplikasi, atau daya nyala di versi ini.
- Alamat IP diisi manual (penemuan SSDP belum ada); IP berubah = TV perlu dipasangkan ulang.
- Penolakan izin di TV menghentikan sambung ulang otomatis (tidak memunculkan popup berulang).

## BELUM terbukti
- Aplikasi secara keseluruhan baru diuji di satu TV nyata (HKC/Polytron, Android TV), dan sambungannya di sana masih putus-putus.
- Semuanya belum diuji di TV Samsung atau LG nyata. Hanya diuji terhadap server WebSocket tiruan yang menirukan alur dari riset (termasuk TLS dengan pin).
- Konstanta tanda tangan manifest LG tidak terbaca utuh: manifest di sini tanpa blok tanda tangan, sehingga TV mungkin memberi izin terbatas.
- Nama tombol media Samsung (KEY_PLAY dsb.), format frame Samsung `ms.remote.control`, dan durasi popup izin tidak terverifikasi dari kode primer.
