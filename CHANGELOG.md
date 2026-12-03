# Changelog
Format mengikuti Keep a Changelog; versi mengikuti SemVer.

## [Belum dirilis]
### Diperbaiki (pemburu bug, 4 area)
- Bluetooth: mengganti jenis perangkat/mode kompatibel/transport kini mendaftar ulang sambil mempertahankan TV tujuan (`BtHidManager.restart`), sebelumnya sambungan putus dan tidak pernah tersambung lagi. Sambungan masuk dari perangkat lain ditolak bila TV tujuan sudah ditentukan; pairing tidak lagi menyimpan perangkat asing sebagai TV. Semaphore notifikasi BLE direset saat putus.
- Cek dukungan HID: proxy yang datang terlambat ditutup (bocor sebelumnya), `unregisterApp` hanya bila probe sendiri yang mendaftar, probe dibatalkan bila sesi HID aplikasi mulai, hasil tidak lagi diambil dari sesi lama yang gagal.
- Sesi Wi-Fi: soket TLS yang selesai tepat saat pembatalan ditutup (bocor), pengamat status ATV dihentikan saat nonaktif, penutupan sesi di thread IO, `activate`/`deactivate` diserialkan, status "menyambung"/hitung mundur milik loop lama tidak menimpa loop baru.
- Samsung/LG dan pemindaian: batas waktu TOTAL handshake WebSocket dan permintaan HTTP pemindaian (host yang menetes 1 byte tidak lagi menahan tanpa batas); token Samsung tidak dikirim bila pin sertifikat hilang. Mode demo membuang koneksi HID TV sebelumnya; instance jaringan bernama `demo-tv` tidak lagi dijadikan TV demo.
- UI: "Suara lewat HP" kini berlaku pada tombol mikrofon (sebelumnya salah pasang di tahan-ulang D-pad/volume); TV yang dihapus lewat Pasang ulang tidak diaktifkan lagi; ganti nama TV aktif tidak kembali ke nama lama; mengubah pengaturan tidak mereset mode navigasi sementara; indeks sunting pintasan ikut bergeser saat geser/hapus; izin Bluetooth LE diminta terhadap transport baru; ketuk ganda "Selesai" IR dan layar yang sama tidak menggandakan; hasil uji koneksi TV lain dibersihkan.

### Diperbaiki
- Papan ketik aplikasi kini benar-benar bawaan: di mode panel "mengintip" tab Ketik menampilkan tombol "Buka papan ketik aplikasi" (bukan kolom teks yang memunculkan keyboard HP), dan permintaan keyboard dari TV menaikkan panel ke papan ketik aplikasi tanpa memanggil keyboard HP. Keyboard HP hanya bila dipilih lewat "Pakai keyboard HP". Panel yang tersembunyi kini ikut muncul saat TV meminta keyboard.
- `scripts/allowed-permissions.txt`: izin `INTERNET` kembali ke daftar (terhapus tidak sengaja di komit 70eba6b sehingga `audit-release.sh` gagal pada gerbang izin). Baseline ukuran APK rilis dinaikkan dari 3,31 MB ke 3,87 MB karena fitur baru (driver Samsung/LG, Bluetooth LE, cek dukungan HID, gamepad); batas keras 8 MB tetap.

### Ditambahkan
- Jalur root untuk HP yang profil HID Device-nya dimatikan (mis. POCO F4 GT): bagian **Mode root** di layar Cek dukungan HID (hanya build debug; rilis memakai pengganti kosong): diagnosis hanya-baca, `pm enable` komponen HidDeviceService + mulai ulang Bluetooth + cek ulang, dan `pm default-state`. Perintah hanya disusun dari daftar paket yang diizinkan. Modul Magisk overlay (`tools/bt-hid-enabler`) untuk menyalakan `profile_supported_hid_device`. Panduan: `docs/root-bt-hid.md`. Belum diuji di Android 17. Panduan Bluetooth mode LE kini menjelaskan alur dari sisi penerima dan menyembunyikan daftar pilih-TV klasik. Probe: tombol UUID sistem di tab BLE.
- Probe 0.4: pengamat waktu 8 detik untuk tiap operasi GATT (operasi yang tidak dijawab dilaporkan dan inspeksi berhenti setelah dua kali), pembacaan karakteristik HID dilewati secara bawaan karena Android menjatuhkannya untuk aplikasi biasa (bukti: log uji nyata 3 Des 2026; sumber pengembang menyebut butuh BLUETOOTH_PRIVILEGED), daftar pindai membuang alamat yang tidak terlihat 20 detik, dan nama status GATT. Byremote: `ble_stale_callback` dan `ble_read_response` di server GATT.
- Log lengkap. Byremote: peristiwa Bluetooth tingkat sistem (`bt_adapter_state`, `bt_scan_mode`, `bt_acl`, `bt_bond_state`, `bt_uuids`), rincian peer saat HID tersambung/terputus (`hid_peer`: bond, jenis tautan, kelas perangkat, UUID SDP), profil deskriptor yang dipakai di `hid_register_profile`, hasil `registerApp` (`hid_register_result`), dan klik mouse (`hid_mouse_click`). Probe 0.3: log 20.000 baris dengan jam, disimpan ke berkas dengan rotasi 2 MB, tombol Bagikan, header lingkungan, peristiwa ACL/bond/status Bluetooth, rincian perangkat input saat ditambah beserta lama hidupnya saat dilepas, rincian event tombol/gerak, iklan BLE mentah dan seluruh pohon GATT.
- Layar Touchpad: tombol **Klik kiri** dan **Klik kanan** (HID mouse tombol 1 dan 2) di bawah area sentuh, dan tombol panah atas/bawah/kiri/kanan di empat sisi area sentuh (tahan untuk mengulang). Panah butuh report keyboard, jadi tersedia pada jenis Remote/Keyboard/Kombo; pada jenis Mouse/touchpad (hanya mouse) panah nonaktif dengan alasannya.
- Jenis perangkat Bluetooth **Mouse/touchpad**: deskriptor hanya mouse (profil `MOUSE`), SDP subclass mouse, hanya kemampuan Mouse; setelah tersambung layar Touchpad langsung terbuka dalam mode kursor. GATT HOGP kini hanya memuat report yang ada di Report Map (sebelumnya selalu ID 1..3, jadi profil gamepad dan touchpad tidak bisa mengirim lewat LE).
- Modul `:hidprobe` (Byremote HID Probe, `id.byremote.hidprobe`): aplikasi uji kedua untuk HP penerima. Menampilkan perangkat input dan event yang masuk, memeriksa layanan GATT HOGP (Report Map dibandingkan dengan deskriptor Byremote), dan memasangkan/memeriksa UUID HID klasik, sehingga Bluetooth HID klasik dan LE bisa diuji antar dua HP tanpa TV. Panduan: `docs/hidprobe.md`. Belum dijalankan di perangkat nyata.
- Layar jenis TV: kartu **Pairing Bluetooth** tepat di bawah kartu Wi-Fi (membuka panduan Bluetooth; HP jadi perangkat input TV). Panduan Bluetooth punya pilihan jenis perangkat (Remote, Keyboard, Kombo, Gamepad percobaan), dan bila HP tidak menyediakan profil HID klasik muncul tombol "Coba lewat Bluetooth LE (percobaan)" yang beralih ke transport LE (HOGP) lalu mengulang pemasangan.
- Persiapan Play: tautan "Coba tanpa TV" di layar awal juga di build rilis (TV demo tanpa jaringan, untuk reviewer toko dan pengguna tanpa TV); panel uji tetap hanya di build debug. Dokumen kebijakan privasi dan isian Play Console diperbarui (BLUETOOTH_ADVERTISE, pencarian jaringan lokal, token Samsung/LG, akses reviewer, status kesiapan).
- Mode gamepad Bluetooth HID (percobaan): pilihan jenis perangkat "Gamepad" memakai deskriptor gamepad (15 tombol, hat, 4 sumbu) + consumer dan SDP SUBCLASS2_GAMEPAD. Panah jadi hat, OK jadi tombol A, tombol media tetap consumer; ketik teks, digit, dan touchpad tidak tersedia di mode ini. Pemetaan tombol mengikuti urutan BTN_GAMEPAD Linux dan belum terbukti diterima TV.
- Layar Pengaturan > Bluetooth > Cek dukungan Bluetooth HID: probe terpisah (ikat profil HID Device, daftar SDP minimal, lepas lagi) dengan 10 hasil (didukung, tanpa Bluetooth, Android lama, Bluetooth mati, izin kurang, profil ditolak, tak menjawab, pendaftaran ditolak/timeout, sesi sibuk). Hanya menjawab dukungan HP, bukan penerimaan TV; belum dicoba di HP nyata selain lewat tes.
- Jaringan: soket TV diikat ke Wi-Fi, `TCP_NODELAY`, keepalive 4/2/3 dtk, log `net_bind`/`net_tune`/`atv_target`, errno pada `tls_failed` (ADR 0014; efek di TV nyata belum terbukti).
- Sambung ulang dengan batas jeda 4 dtk saat layar terlihat dan `nudge` saat Wi-Fi aktif atau aplikasi dibuka; deteksi TV diam 10 dtk, sebelumnya 16 (ADR 0016).
- Uji koneksi dengan kesimpulan (sehat, lambat, putus-putus, TV diam, layanan mati, TV tidak ditemukan, subnet beda) dan log `conn_diag`.
- Pengaturan Bluetooth `btCompat`, `btSubclass`, `btHostConnect` dan pengaturan suara `voicePhone` (ADR 0015; belum terbukti memperbaiki di TV nyata).
- Suara: pesan 20 KiB, ekor hening, berhenti otomatis saat TV selesai, kunci mikrofon untuk ketukan singkat, statistik audio di `atv_voice_end`.
- Antrean tombol serial (umur maks. 1,5 dtk), kisi PIN (`PinGrid`), panel Angka tidak loncat ke tab Ketik.
- Skema tautan berbahaya pada pintasan aplikasi diblokir; log `hid_cb_*`, `stt_event`, `voice_chunk`, `key_stale`, `queued_ms`/`total_ms`.
- Verifikasi checksum dependensi Gradle (`gradle/verification-metadata.xml`), Dependabot, dan token CI read-only (riset standar global R06/R07).
- Log alasan proses sebelumnya berakhir (`process_exit`, ApplicationExitInfo) untuk mendiagnosis penghemat baterai OEM dan crash tanpa SDK pihak ketiga.
- Penjelasan mikrofon sebelum dialog izin sistem pada perintah suara.
- Lima tema warna (Biru terang, Biru gelap, Krem, Zamrud, Senja) dengan pemilih tema berpratinjau di Pengaturan; ikon status bar mengikuti tema yang dipilih.
- Fondasi repo dan modul `core-protocol` (framing, pairing, mesin Remote v2, parser TXT mDNS).

## Percobaan: Samsung dan LG lewat Wi-Fi

- Modul `driver-vendor` (ADR 0018): klien WebSocket RFC 6455, driver Samsung Tizen dan LG webOS, saluran `VENDOR_LAN`, layar pemasangan, pin sidik jari sertifikat. Belum teruji di TV nyata.

## Catatan pengujian

- Baru satu TV nyata yang pernah diuji (HKC/Polytron Android TV 14), dan sambungan Wi-Fi-nya masih putus-putus; lihat `docs/kompatibilitas-tv.md`. Fitur Samsung, LG, dan Bluetooth LE belum diuji di perangkat nyata.
