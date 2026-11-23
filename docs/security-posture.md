# Postur keamanan dan pengurangan deteksi palsu

Tujuan: aplikasi tidak melakukan hal yang dianggap berbahaya oleh Android (Play Protect, pemeriksaan izin dan komponen), pemindai antivirus, maupun aplikasi lain
(perbankan, MDM, dsb.). **Tidak ada jaminan bebas deteksi**; dokumen ini memuat apa yang dihindari, bagaimana hal itu ditegakkan secara otomatis, dan apa yang tersisa.

## 1. Pemicu umum dan kondisi aplikasi

| Pemicu yang lazim dianggap berbahaya | Kondisi Byremote TV | Penegakan |
|---|---|---|
| Izin berisiko: aksesibilitas, overlay, pasang paket, daftar semua aplikasi, SMS, kontak, lokasi, status telepon, penyimpanan | Tidak ada. Hanya 12 izin (jaringan lokal, Bluetooth terhubung, IR, mikrofon saat Suara, layanan latar jenis perangkat terhubung, notifikasi) | `scripts/check-permissions.sh` (daftar putih `scripts/allowed-permissions.txt`) dan `audit-forbidden-patterns.sh` |
| Perilaku mencurigakan: menjalankan shell/proses, memuat kode dinamis, jembatan JavaScript WebView, membaca clipboard, membaca pengenal perangkat (IMEI, serial, ANDROID_ID), mendata aplikasi lain, menyalakan akses root | Tidak ada satu pun di kode produksi. Clipboard hanya DITULIS (tombol Salin log) | `scripts/audit-forbidden-patterns.sh` (diuji di `scripts/test-scripts.sh`) |
| Lalu lintas jaringan tak terduga, pelacak, iklan | Tidak ada analitik, iklan, atau pelacak. Koneksi hanya ke alamat IP lokal TV pilihan pengguna. Izin INTERNET diperlukan oleh Android untuk soket LAN, bukan untuk layanan luar | Daftar dependensi (`scripts/check-licenses.py`), `dependenciesInfo` dimatikan |
| Lalu lintas teks-biasa dan sertifikat longgar | `usesCleartextTraffic=false` dan `network_security_config.xml` eksplisit. TLS ke TV memakai pin sertifikat per TV (TOFU), bukan TrustManager permisif | `check-manifest.py`, pola terlarang `TrustManager permisif` |
| Data sensitif bocor atau ikut cadangan | `allowBackup=false`, aturan ekstraksi data mengecualikan semua domain, kunci klien di AndroidKeyStore, log menyamarkan IP/MAC/kode/teks | `check-manifest.py`, `check-log-events.py` |
| Komponen terekspos | Hanya `MainActivity` (peluncur), `RemoteTileService` (dilindungi `BIND_QUICK_SETTINGS_TILE`); FileProvider log tidak diekspor | `check-manifest.py` |
| Mikrofon di latar | `RECORD_AUDIO` diminta saat dipakai, perekaman hanya selama tombol Suara ditahan; layanan latar bertipe `connectedDevice`, bukan `microphone`; tidak ada audio yang disimpan | Tinjauan kode; tes `Voice*` |
| APK dipaket/dikaburkan atau tanda tangan berganti | Tanpa packer; R8 hanya mengecilkan; tanda tangan build uji tetap (`signing/README.md`); rilis ditandatangani kunci pemilik | `scripts/verify-signing.sh` (di `audit-release.sh`) |
| API usang atau target SDK rendah | `minSdk 28`, `targetSdk 36` (Android 17 belum diadopsi, FR-SET-003) | Gradle |

## 2. Yang TIDAK bisa dijamin
- **Peringatan "aplikasi tidak umum" dari Play Protect** pada aplikasi yang dipasang dari luar toko dan belum punya reputasi. Itu ditentukan reputasi tanda tangan, bukan perilaku aplikasi. Cara menguranginya: sebarkan lewat Play Store atau F-Droid, pakai satu kunci rilis yang sama selamanya, dan ajukan "Kirim untuk dipindai" pada dialog Play Protect bila muncul.
- **Deteksi heuristik antivirus pihak ketiga.** Belum ada pemindaian antivirus yang dijalankan terhadap APK ini. Mengunggah APK ke layanan seperti VirusTotal bersifat publik dan tidak dilakukan tanpa keputusan pemilik.
- **Build uji berkunci publik.** APK debug memakai kunci debug standar yang ada di repositori; siapa pun bisa menandatangani APK dengan kunci itu. Hanya untuk uji pribadi; jangan dibagikan sebagai rilis.
- **Perilaku di perangkat nyata.** Pengujian sejauh ini: tes JVM/Robolectric, emulator Android tanpa crash, dan uji manual pemilik. Pengujian dengan Play Protect aktif di berbagai merk HP belum dilakukan.

## 3. Aturan untuk perubahan ke depan
1. Izin baru, layanan, penerima siaran, atau komponen terekspos memerlukan ADR dan pembaruan `allowed-permissions.txt`/`check-manifest.py`; jangan menambah izin hanya demi kenyamanan.
2. Jangan menambah pustaka analitik, iklan, atau SDK yang menambah izin atau menghubungi server luar.
3. Gerbang wajib hijau sebelum build dibagikan: `./gradlew test :app:lintDebug :app:assembleDebug :app:assembleRelease`, lalu `scripts/audit-release.sh`, `scripts/test-scripts.sh`, dan `scripts/audit-forbidden-patterns.sh`.
4. Build rilis hanya dengan kunci pemilik (`signing/README.md`); catat SHA-256 APK di catatan rilis supaya pengguna bisa memverifikasi (`scripts/verify-signing.sh <apk> --release`).

## 4. Aplikasi perbankan dan "risiko akses aplikasi" (Play Integrity)
Fakta dari dokumentasi Google ([app access risk](https://developer.android.com/google/play/integrity/app-access-risk), [verdict](https://developer.android.com/google/play/integrity/verdict), diverifikasi 23 November 2026): saat aplikasi perbankan meminta verdict, Play Integrity melaporkan aplikasi lain yang **sedang berjalan**, **tidak dipasang lewat Play atau bawaan pabrik**, dan **dapat** (a) menangkap layar/masukan (`UNKNOWN_CAPTURING`), (b) mengendalikan perangkat dan masukan aplikasi itu (`UNKNOWN_CONTROLLING`, contohnya aplikasi remote-control), atau (c) menggambar overlay (`UNKNOWN_OVERLAYS`). Layanan aksesibilitas terverifikasi dikecualikan.

Yang dapat dipertanggungjawabkan untuk Byremote TV:
- Ia tidak memakai kemampuan yang diperiksa itu: tidak ada layanan aksesibilitas, tidak ada overlay (`SYSTEM_ALERT_WINDOW`), tidak ada perekaman/pembagian layar (`MediaProjection`), tidak ada akses baca clipboard, dan ia mengirim masukan ke TV, bukan ke HP. Kemampuan "mengendalikan perangkat" yang dimaksud Google adalah mengendalikan HP, sedangkan aplikasi ini mengendalikan TV. Gerbang `audit-forbidden-patterns.sh` dan `check-permissions.sh` menjaga hal ini.
- **Tidak diketahui:** aturan deteksi internal Google tidak dipublikasikan. Aplikasi perbankan juga memakai pemeriksa buatan sendiri atau vendor (RASP) yang kriterianya tertutup. Tidak ada sumber publik yang menyatakan bahwa Byremote TV, atau fitur Bluetooth HID perangkat-ke-TV yang ia pakai, ditandai atau tidak ditandai oleh aplikasi perbankan tertentu. Saya tidak bisa memverifikasi itu dari sini.
- Pengujian yang bisa dilakukan pemilik: pasang build uji, buka aplikasi bank yang dipakai (jangan lakukan transaksi bila ragu) sambil Byremote TV berjalan dan tidak berjalan; bila bank memblokir, catat pesannya dan kirim log. Bila perbedaan hanya muncul saat Byremote TV terpasang, itu data nyata untuk ditindaklanjuti.
- Status dari Play (dipasang lewat Play) hanya mengubah label `UNKNOWN_` menjadi dikenal bila aplikasi punya kemampuan yang diperiksa; ia tidak mengubah hasil untuk aplikasi tanpa kemampuan itu. Jalur Play tetap disiapkan: `docs/store/`.
