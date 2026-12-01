# Riset remote dan TV Polytron

Tanggal: 2026-12-01. Metode: pencarian web oleh dua agen, ditambah pengamatan dari TV dan HP pemilik. Label: **V** = terverifikasi dari sumber, **D** = dugaan, **TD** = tidak ditemukan.

## 1. Lini TV dan sistem operasi

| Temuan | Status | Sumber |
|---|---|---|
| Seri Smart Cinemax Soundbar Google TV (mis. PLD 32BG9058, 50BUG5058, 55BUG5058) memakai Google TV dan Google Play | V | polytron.co.id/produk/polytron-4k-uhd-smart-cinemax-soundbar-google-tv-50-inch-pld-50bug5058/ ; biz.kompas.com/read/2022/12/23/151245228/ |
| Generasi 2020 "Smart TV Android Cinemax Soundbar" memakai Android TV | V | jagatreview.com/2020/12/review-polytron-cinemax-smart-soundbar/ |
| "OK Google" hanya untuk Google TV | V (sumber sekunder) | berita yang mengutip Polytron |
| Satu unit pemilik: "2K PA Smart TV", Android TV 14, perangkat lunak `MTK_V` (MediaTek), patch keamanan 1 Mei 2026 | V (foto layar Tentang) | pengamatan langsung |
| Chipset MediaTek untuk seluruh lini, serta seri EQLED, Mini LED, Digital TV non-smart | TD / D | tidak ada sumber |

## 2. Remote

- Remote Bluetooth Polytron mendukung Google Assistant (V): jagatreview.com/2022/12/polytron-smart-cinemax-soundbar-google-tv-pld-50bug5959-smarttv-4k-murah-dengan-audio-terbaik/2/
- Remote IR pengganti "POLYTRON 81J112 / 81I960 SMART TV" dijual pihak ketiga (V lemah, klaim penjual): alibaba.com/product-introduction/Custom-IR-Remote-Control-REMOTE-CONTROL_1600626430182.html
- Remote milik pemilik: model **81J273**, berbentuk remote IR dengan tombol warna, TEXT, SUBT, AUDIO, rekam. Pemetaan 81J273 ke seri TV: **TD**.
- Pairing remote Bluetooth: sumber berbeda. Tahan Back + Home, atau ◄ + OK, sampai lampu berkedip; alternatif Setelan > Tambah Aksesori (V sebagian). Panduan resmi suara: polytron.co.id/berita/cara-aktifkan-perintah-suara-pada-google-tv-polytron/
- Aplikasi remote resmi Polytron di Play Store: TD. Kemungkinan memakai aplikasi Google TV (D).

## 3. Kode IR

**Tidak ditemukan di sumber publik mana pun yang diperiksa.** Tidak ada kode yang ditulis dari ingatan.

| Sumber | Hasil |
|---|---|
| probonopd/irdb, `codes/index` (3206 baris) | Tidak ada Polytron atau pabrikan OEM kembaran |
| Flipper-IRDB (Lucaslhm), folder TVs | Tidak terlihat; daftar terpotong, tebakan path 404 (tidak konklusif) |
| LIRC, SmartIR | Halaman 404 (tidak terverifikasi) |
| Pencarian web (Tasmota, ESPHome, Home Assistant, Broadlink, IRremoteESP8266, remotecentral) | Tidak ada hasil Polytron |

Akibat di aplikasi: Polytron tidak ada di daftar merek wizard IR. Solusi yang diterapkan: opsi **"Merek tidak ada di daftar: coba semua kode"** (menguji seluruh kode bawaan, pasangan pola identik hanya sekali; pengguna menilai kode mana yang membuat TV bereaksi). Tidak ada jaminan cocok. Satu-satunya cara pasti untuk 81J273 adalah menangkap sinyalnya dengan penerima IR (VS1838B/TSOP dengan IRremoteESP8266, atau Flipper Zero), lalu menambahkannya dengan sumber dan lisensi yang jelas.

## 4. Sambungan jaringan (Android TV Remote v2)

- Alur normal: port 6466 (kontrol) dan 6467 (pairing, kode 6 karakter). Pustaka rujukan: pypi.org/project/androidtvremote2 (V).
- Laporan "kode tidak muncul" atau timeout 6467 ada di forum openHAB dan Home Assistant, tanpa solusi pasti (V).
- Tidak ditemukan laporan khusus TV Polytron atau MediaTek generik yang gagal jabat tangan TLS (TD).
- Pengamatan pada unit pemilik: port 6467 menerima TCP, jabat tangan TLS ditolak. Tindakan: percobaan ulang dengan TLS 1.2 dan pencatatan alasan penolakan (versi debug 10 ke atas). Hasil pada TV tersebut belum diketahui.

## 5. Bluetooth HID dari HP

- Profil HID Device disediakan ROM. Pada POCO F4 GT (21121210G) aplikasi lain (Bluetooth Remote) juga gagal ("HID service has not been initialized"), jadi profil itu tidak tersedia. Pada Xiaomi 17 aplikasi yang sama tidak menampilkan galat (profil kemungkinan tersedia; belum diuji kirim ke TV).
- Sumber pembanding: dokumentasi BluetoothHidDevice; kasus Fairphone 6 (profil dimatikan ROM).

## 5b. Mengapa HP tidak muncul di layar "Mencari aksesori" TV (hasil baca kode AOSP)

- TvSettings (`BluetoothScanner`) memakai inquiry Bluetooth klasik dan `InputDeviceCriteria` menyaring perangkat dengan Class of Device **Major = PERIPHERAL** (keyboard, pointing, joystick, gamepad, remote). HP berkelas PHONE disaring dan tidak tampil. Sumber: android.googlesource.com/platform/packages/apps/TvSettings (accessories/InputDeviceCriteria.java, util/bluetooth/BluetoothScanner.java). Status: V dari kode; bahwa inilah penyebab di TV pemilik masih D.
- `BluetoothHidDevice.registerApp` hanya menulis rekaman SDP dan tidak mengubah Class of Device HP (bta_hd_act.cc, btif_hd.cc, hidd_api.cc: tanpa BTM_SetDeviceClass). Aplikasi biasa tidak bisa mengubah CoD.
- Remote bawaan Polytron (HOME + LEFT) memakai jalur Bluetooth LE yang terpisah; TvSettings tidak memindai BLE.
- Pengamatan nyata (Xiaomi 17): HP tersambung HID ke TV, lalu TV memutus dalam 8-46 ms, berulang. Konsisten dengan TV yang hanya menerima perangkat berkelas peripheral. Sony menyatakan ponsel tidak bisa dihubungkan sebagai perangkat input lewat Bluetooth TV (sumber: sony.ca/en/electronics/support/articles/00186140). Status: dugaan kuat, belum pasti.
- Kesimpulan: jalur Bluetooth dari HP ke TV ini kemungkinan tidak bisa diandalkan; jalur utama adalah Wi-Fi (Remote v2), dengan IR sebagai cadangan.

## 6. Belum diketahui

- Kode dan tombol Netflix, Prime, MOLA, Vidio, YouTube, SOURCE, teletext Polytron.
- Apakah remote 81J273 memakai protokol NEC atau lain, dan alamatnya.
- Perilaku Remote v2 Polytron MediaTek pada pairing nyata.
