# Draf isian Play Console (belum diajukan)

Nama aplikasi: **Byremote** (bukan "Byremote TV").

Untuk ditinjau pemilik. Jawaban resmi ditentukan pemilik akun dan kebijakan Google saat pengajuan; ini hanya titik awal yang dicocokkan ke kode dan manifest.

## Keamanan data (Data safety)
- **Data dikumpulkan pengembang:** tidak ada. Tidak ada server, akun, analitik, iklan, atau SDK pihak ketiga yang menghubungi luar.
- **Data dibagikan ke pihak ketiga:** tidak ada.
- **Audio (Suara):** pada sambungan jaringan, dikirim ke TV milik pengguna di jaringan lokal selama tombol ditahan, tidak ke pengembang. **Pada saluran Bluetooth/IR** memakai `SpeechRecognizer` sistem tanpa `PREFER_OFFLINE`: audio dapat diproses penyedia pengenalan ucapan perangkat di luar jaringan lokal. Ini harus diungkapkan pada formulir Data safety (penilaian akhir oleh pemilik). Pemilik memutuskan bagaimana mengisinya setelah membaca panduan Google tentang data yang diproses di perangkat/jaringan lokal pengguna.
- **Data lokal di HP:** alamat perangkat Bluetooth disimpan utuh di SharedPreferences privat (`ble_hid_hosts`, `bt_device_kinds`) dan di daftar entri lokal; tidak dikirim ke luar HP. Entri perangkat Bluetooth dibuat otomatis saat perangkat tersambung di luar alur pairing. *(Pemilik: tentukan apakah ini perlu dicantumkan pada Data safety; penilaian akhir ada pada pemilik.)*
- **Enkripsi saat transit:** koneksi Remote v2 memakai TLS dengan pin sertifikat; Bluetooth dan IR mengikuti protokol masing-masing. **Penghapusan data:** Hapus TV di aplikasi menghapus kunci dan data TV; mencopot aplikasi menghapus semuanya.

## Deklarasi izin dan layanan
- **Layanan latar `connectedDevice`:** menjaga koneksi ke TV/perangkat Bluetooth yang dipasangkan pengguna selama remote dipakai; selalu ada notifikasi (tombol aksi cepat opsional di Pengaturan). Layanan berhenti lewat Putuskan atau bila tampilan aplikasi tidak terlihat selama 5 menit (`ConnectionService`, `IDLE_STOP_MS`), KECUALI HID Bluetooth sengaja dinyalakan (sakelar "HID Bluetooth selalu aktif" dan sesi HID aktif, Bluetooth hidup): layanan tetap berjalan dan HP tetap beriklan sampai pengguna mematikannya di Pengaturan atau lewat tombol Matikan HID di notifikasi (`ServiceIdlePolicy`). *(Pemilik: ini mengubah alasan penggunaan layanan latar untuk video demonstrasi/pernyataan Play; tinjau.)* Play meminta video demonstrasi. Lihat PRD Lampiran A.
- **RECORD_AUDIO:** fitur Suara; diminta saat dipakai, bukan saat awal. Sebelum dialog izin sistem, aplikasi menampilkan penjelasan sekali (`MicDisclosureDialog`: kapan mikrofon aktif, ke mana suara pergi pada jalur jaringan vs Bluetooth/IR, aplikasi tidak merekam/menyimpan).
- **BLUETOOTH_ADVERTISE:** dipakai oleh transport Bluetooth LE untuk membuat HP terlihat oleh perangkat penerima; izin runtime diminta saat transport LE/HID dipakai. Kode saat ini menetapkan transport bawaan = Klasik (`btTransport`), jadi LE dipilih pengguna di Pengaturan. *(Pemilik: putuskan apakah LE menjadi bawaan dan pernyataan Play yang sesuai.)*
- **Pencarian jaringan lokal:** tombol Cari mencoba koneksi TCP ke alamat di subnet HP untuk mengenali merek TV. Tidak ada data keluar dari jaringan lokal.
- **Tidak diminta:** SMS/Log panggilan, lokasi, aksesibilitas, overlay, QUERY_ALL_PACKAGES, REQUEST_INSTALL_PACKAGES, kamera, kontak.

## Persyaratan lain (dari PRD Lampiran A, diverifikasi November 2026)
- Target SDK: API 36 sudah dipenuhi (`targetSdk 36`).
- Akun personal baru: closed test ≥12 tester selama 14 hari berturut-turut.
- Tanda tangan: unggah ke Play dengan Play App Signing; simpan kunci unggahan sendiri (`signing/README.md`).
- Kebijakan privasi: draf di `docs/store/privacy-policy.md`; perlu URL publik.

## Mengapa lewat Play membantu
Pemeriksaan "risiko akses aplikasi" Play Integrity membedakan aplikasi dari Play dan aplikasi tidak dikenal. Sumber dan batasnya ada di `docs/security-posture.md` bagian 4.

## Akses untuk reviewer (isian "App access")
Aplikasi memerlukan TV untuk fungsi nyatanya. Instruksi untuk reviewer: di layar awal ketuk **Coba tanpa TV** (tautan di bagian bawah). Aplikasi membuat "TV Uji (demo)" tanpa jaringan atau Bluetooth; semua tombol dapat diketuk dan hanya tercatat di log. Mode demo ini tidak membuktikan fungsi di TV nyata. *(Pemilik: periksa teks isian terakhir di Play Console.)*

## Status kesiapan (dicatat 2 Desember 2026)
- Bundel rilis: `./gradlew :app:bundleRelease` menghasilkan `app-release.aab`, **tanpa tanda tangan** karena kunci unggahan belum disediakan; lihat `signing/README.md`. Belum pernah dipasang atau dijalankan di perangkat; bukti statis R8 ada di `scripts/check-r8-proto.py`, perilaku saat jalan masih PENDING-DEVICE.
- Belum selesai oleh pemilik: akun Play Console, kunci unggahan, URL publik kebijakan privasi, uji tertutup (lihat Persyaratan lain), pernyataan layanan latar `connectedDevice` di Play Console, kuesioner rating konten.
- Mutu: baru satu TV (HKC/Polytron) yang teruji dan masih putus-putus; jalur Samsung/LG, mode gamepad, dan stabilitas Wi-Fi terbaru belum terbukti di TV nyata. Bluetooth LE dipakai nyata (laporan pemilik 19 Des 2026: tersambung ke HP Xiaomi 17 dan bisa mengetik; suara belum), tetapi belum dibuktikan pada TV nyata. Sebaiknya tidak dirilis ke publik sebelum itu terbukti.
