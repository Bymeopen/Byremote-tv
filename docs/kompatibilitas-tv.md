# Kompatibilitas TV (jujur): apa yang terbukti, apa yang percobaan

Tidak ada jaminan bahwa semua TV di Indonesia bekerja. Tabel ini memisahkan **teruji di TV nyata**, **percobaan** (ditulis dari riset, hanya diuji
terhadap server tiruan), dan **belum ada**. Satu-satunya perangkat nyata yang pernah diuji: TV HKC/Polytron "2K PA Smart TV" (Android TV 14, layanan
Remote 7.00) dengan HP Xiaomi.

| Platform / merek (perkiraan, per model bisa berbeda) | Saluran Wi-Fi | Bluetooth | IR | Status |
|---|---|---|---|---|
| Android TV / Google TV (Polytron, Coocaa Google TV, Xiaomi, TCL, Sharp, Changhong, Aqua, Skyworth, Sony Bravia, Philips Android) | Remote v2 (TLS 6466/6467) | HID klasik / LE (percobaan) | wizard | **Wi-Fi teruji di 1 TV (HKC/Polytron)**: pairing, tombol, volume, peluncuran aplikasi sebagian, kisi PIN. Merek lain: belum teruji |
| Samsung Tizen (2016+) | WebSocket 8002/8001 | HID/LE (percobaan) | wizard | **Percobaan**, belum teruji di TV Samsung (ADR 0018) |
| LG webOS | SSAP 3001/3000 + soket penunjuk | HID/LE (percobaan) | wizard | **Percobaan**, belum teruji di TV LG; manifest tanpa tanda tangan LG |
| Sony Bravia non-Android, Panasonic Viera, Philips non-Android, Sharp non-Android | belum ada | HID/LE (percobaan) | wizard | Hanya IR dan Bluetooth |
| Roku, Vizio, Hisense VIDAA, Fire TV, Apple TV | belum ada (alasan di ADR 0018) | HID/LE (percobaan) | wizard | Pindai jaringan mendeteksi sebagian dan menyatakan belum didukung |
| TV non-smart | tidak ada | tidak ada | wizard (database merek terbatas; merek tak terdaftar: coba semua kode) | IR hanya dikirim sepihak, tanpa umpan balik |

## Bluetooth
- HID klasik: pairing berhasil di TV HKC/Polytron tetapi TV memutus sambungan 28-311 ms setelah tersambung (REMOTE dan tak terkategori sudah dicoba).
  Kelas perangkat (CoD) HP tidak bisa diubah tanpa akses sistem; ikon di daftar TV tidak bisa diatur aplikasi.
- Bluetooth LE (HOGP): percobaan, belum teruji di perangkat mana pun (ADR 0017).
- Mode kursor hanya tersedia lewat HID; Remote v2 dan driver merek tidak punya kursor.

## Pindai jaringan
Layar pemasangan Samsung/LG punya "Cari TV di jaringan": memindai alamat IPv4 di subnet Wi-Fi HP (maks. 1022 alamat, ke /24 milik HP bila lebih besar)
pada port khas dan mengenali Android TV (6466), Samsung (8001 + isi REST), LG (3001/3000, tidak pasti), serta Roku/Vizio/Philips (tidak didukung).
Hanya dijalankan atas permintaan pengguna.
