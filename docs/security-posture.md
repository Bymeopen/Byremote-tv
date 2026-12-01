# Postur keamanan dan pengurangan deteksi palsu

Tujuan: aplikasi tidak melakukan hal yang dianggap berbahaya oleh Android (Play Protect, pemeriksaan izin dan komponen), pemindai antivirus, maupun aplikasi lain
(perbankan, MDM, dsb.). **Tidak ada jaminan bebas deteksi**; dokumen ini memuat apa yang dihindari, bagaimana hal itu ditegakkan secara otomatis, dan apa yang tersisa.

## 1. Pemicu umum dan kondisi aplikasi

| Pemicu yang lazim dianggap berbahaya | Kondisi Byremote TV | Penegakan |
|---|---|---|
| Izin berisiko: aksesibilitas, overlay, pasang paket, daftar semua aplikasi, SMS, kontak, lokasi, status telepon, penyimpanan | Tidak ada. Hanya 13 izin (jaringan lokal, Bluetooth terhubung, IR, mikrofon saat Suara, layanan latar jenis perangkat terhubung, notifikasi) | `scripts/check-permissions.sh` (daftar putih `scripts/allowed-permissions.txt`) dan `audit-forbidden-patterns.sh` |
| Perilaku mencurigakan: menjalankan shell/proses, memuat kode dinamis, jembatan JavaScript WebView, membaca clipboard, membaca pengenal perangkat (IMEI, serial, ANDROID_ID), mendata aplikasi lain, menyalakan akses root | Tidak ada satu pun di kode produksi. Clipboard hanya DITULIS (tombol Salin log) | `scripts/audit-forbidden-patterns.sh` (diuji di `scripts/test-scripts.sh`) |
| Lalu lintas jaringan tak terduga, pelacak, iklan | Tidak ada analitik, iklan, atau pelacak. Koneksi hanya ke alamat IP lokal TV pilihan pengguna. Izin INTERNET diperlukan oleh Android untuk soket LAN, bukan untuk layanan luar | Daftar dependensi (`scripts/check-licenses.py`), `dependenciesInfo` dimatikan |
| Lalu lintas teks-biasa dan sertifikat longgar | `usesCleartextTraffic=false` dan `network_security_config.xml` eksplisit. TLS ke TV memakai pin sertifikat per TV (TOFU), bukan TrustManager permisif | `check-manifest.py`, pola terlarang `TrustManager permisif` |
| Data sensitif bocor atau ikut cadangan | `allowBackup=false`, aturan ekstraksi data mengecualikan semua domain, kunci klien di AndroidKeyStore, log menyamarkan sebagian IP/MAC dan sepenuhnya kode pairing dan teks ketikan (redaksi best-effort, bukan jaminan mutlak; lihat ADR 0007) | `check-manifest.py`, `check-log-events.py` |
| Komponen terekspos | Tiga komponen diekspor: `MainActivity` (peluncur), `RemoteTileService` (dilindungi `BIND_QUICK_SETTINGS_TILE`), dan `ProfileInstallReceiver` milik androidx (dilindungi `DUMP`); FileProvider log tidak diekspor | `check-manifest.py` |
| Mikrofon di latar | `RECORD_AUDIO` diminta saat dipakai, perekaman hanya selama tombol Suara ditahan; layanan latar bertipe `connectedDevice`, bukan `microphone`; tidak ada audio yang disimpan | Tinjauan kode; tes `Voice*` |
| APK dipaket/dikaburkan atau tanda tangan berganti | Tanpa packer; R8 hanya mengecilkan; tanda tangan build uji tetap (`signing/README.md`); rilis ditandatangani kunci pemilik | `scripts/verify-signing.sh` (di `audit-release.sh`) |
| API usang atau target SDK rendah | `minSdk 28`, `targetSdk 36` (Android 17 belum diadopsi, FR-SET-003) | Gradle |

## 2. Yang TIDAK bisa dijamin
- **Peringatan "aplikasi tidak umum" dari Play Protect** pada aplikasi yang dipasang dari luar toko dan belum punya reputasi. Itu ditentukan reputasi tanda tangan, bukan perilaku aplikasi. Cara menguranginya: sebarkan lewat Play Store atau F-Droid, pakai satu kunci rilis yang sama selamanya, dan ajukan "Kirim untuk dipindai" pada dialog Play Protect bila muncul.
- **Deteksi heuristik antivirus pihak ketiga.** Belum ada pemindaian antivirus yang dijalankan terhadap APK ini. Mengunggah APK ke layanan seperti VirusTotal bersifat publik dan tidak dilakukan tanpa keputusan pemilik.
- **Build uji dan kunci debug.** APK debug bersifat `debuggable` dan hanya untuk uji pribadi. Kunci debug pemilik (`signing/debug.keystore`) PRIVAT dan tidak dikomit; bila kunci itu bocor atau dikomit ke repositori publik, siapa pun bisa menandatangani APK lain berpaket sama dengan `versionCode` lebih tinggi dan HP penguji menerimanya sebagai pembaruan sah. Lihat `signing/README.md`.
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
- **Tidak diketahui:** aturan deteksi internal Google tidak dipublikasikan. Aplikasi perbankan juga memakai pemeriksa buatan sendiri atau vendor (RASP) yang kriterianya tertutup. Tidak ada sumber publik yang menyatakan bahwa Byremote TV, atau fitur Bluetooth HID perangkat-ke-TV yang ia pakai, ditandai atau tidak ditandai oleh aplikasi perbankan tertentu. Hal itu tidak dapat diverifikasi dari repositori ini.
- Pengujian yang bisa dilakukan pemilik: pasang build uji, buka aplikasi bank yang dipakai (jangan lakukan transaksi bila ragu) sambil Byremote TV berjalan dan tidak berjalan; bila bank memblokir, catat pesannya dan kirim log. Bila perbedaan hanya muncul saat Byremote TV terpasang, itu data nyata untuk ditindaklanjuti.
- Status dari Play (dipasang lewat Play) hanya mengubah label `UNKNOWN_` menjadi dikenal bila aplikasi punya kemampuan yang diperiksa; ia tidak mengubah hasil untuk aplikasi tanpa kemampuan itu. Jalur Play tetap disiapkan: `docs/store/`.

## Kunci klien TLS (ADR 0013)

Kunci klien Remote v2 adalah kunci perangkat lunak yang disimpan terenkripsi (AES-GCM, kunci pembungkus di Android Keystore) di penyimpanan privat tanpa cadangan. Kunci Keystore langsung gagal pada jabat tangan TLS ke TV nyata (lihat ADR 0013). Konsekuensi keamanan dan batasnya dicatat di sana.

## Pembaruan jaringan, suara, dan tautan (ADR 0014-0016)

- Izin: tidak ada izin baru sampai titik ini; daftar putih `scripts/allowed-permissions.txt` tidak berubah (sebelum ADR 0017: 12 izin; sekarang 13 dengan BLUETOOTH_ADVERTISE). Pengikatan soket ke Wi-Fi memakai `ACCESS_NETWORK_STATE` yang sudah ada.
- Skema tautan pintasan aplikasi `javascript`, `intent`, `file`, `content`, `data`, dan `vbscript` diblokir (`AppShortcuts.BLOCKED_SCHEMES`) supaya pintasan tidak dapat memulai aktivitas sembarang di TV.
- Log baru memuat kekuatan sinyal Wi-Fi (`rssi_dbm`, `link_mbps`, `freq_mhz`), `same_subnet`, errno, dan statistik audio (jumlah byte, pesan, puncak amplitudo). Tidak memuat SSID/BSSID, isi audio, atau teks hasil pengenalan ucapan (hanya jumlah karakter). Redaksi log tetap best-effort (ADR 0007).
- Mode "suara lewat HP" memakai `SpeechRecognizer` sistem; audio dapat diproses penyedia layanan di luar kendali aplikasi (lihat `docs/store/privacy-policy.md`). Perilaku itu belum diverifikasi pada build rilis.
- Opsi Bluetooth (`btSubclass`, `btCompat`, `btHostConnect`) hanya mengubah catatan SDP, QoS, dan arah sambungan HID; tidak menambah izin atau komponen. Kemampuan itu tidak terbukti memperbaiki sambungan (ADR 0015).

## Percobaan Bluetooth LE (ADR 0017)

`BLUETOOTH_ADVERTISE` ditambahkan hanya untuk transport LE (percobaan, default mati) dan diminta saat dinyalakan. Iklan hanya berisi UUID layanan HID dan nama perangkat; tidak ada data pengguna. Belum terbukti diterima TV.
