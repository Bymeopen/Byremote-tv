# Draf isian Play Console (belum diajukan)

Untuk ditinjau pemilik. Jawaban resmi ditentukan pemilik akun dan kebijakan Google saat pengajuan; ini hanya titik awal yang dicocokkan ke kode dan manifest.

## Keamanan data (Data safety)
- **Data dikumpulkan pengembang:** tidak ada. Tidak ada server, akun, analitik, iklan, atau SDK pihak ketiga yang menghubungi luar.
- **Data dibagikan ke pihak ketiga:** tidak ada.
- **Audio (Suara):** pada sambungan jaringan, dikirim ke TV milik pengguna di jaringan lokal selama tombol ditahan, tidak ke pengembang. **Pada saluran Bluetooth/IR** memakai `SpeechRecognizer` sistem tanpa `PREFER_OFFLINE`: audio dapat diproses penyedia pengenalan ucapan perangkat di luar jaringan lokal. Ini harus diungkapkan pada formulir Data safety (penilaian akhir oleh pemilik). Pemilik memutuskan bagaimana mengisinya setelah membaca panduan Google tentang data yang diproses di perangkat/jaringan lokal pengguna.
- **Enkripsi saat transit:** koneksi Remote v2 memakai TLS dengan pin sertifikat; Bluetooth dan IR mengikuti protokol masing-masing. **Penghapusan data:** Hapus TV di aplikasi menghapus kunci dan data TV; mencopot aplikasi menghapus semuanya.

## Deklarasi izin dan layanan
- **Layanan latar `connectedDevice`:** menjaga koneksi ke TV/perangkat Bluetooth yang dipasangkan pengguna selama remote dipakai; selalu ada notifikasi (tombol aksi cepat opsional di Pengaturan); layanan berhenti lewat Putuskan atau bila tampilan aplikasi tidak terlihat selama 5 menit (`ConnectionService`, `IDLE_STOP_MS`). Play meminta video demonstrasi. Lihat PRD Lampiran A.
- **RECORD_AUDIO:** fitur Suara; diminta saat dipakai, bukan saat awal. Sebelum dialog izin sistem, aplikasi menampilkan penjelasan sekali (`MicDisclosureDialog`: kapan mikrofon aktif, ke mana suara pergi pada jalur jaringan vs Bluetooth/IR, aplikasi tidak merekam/menyimpan).
- **BLUETOOTH_ADVERTISE:** hanya dipakai oleh transport Bluetooth LE (percobaan, mati secara bawaan); izin runtime baru diminta saat pengguna menyalakannya.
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
- Mutu: baru satu TV (HKC/Polytron) yang teruji dan masih putus-putus; jalur Samsung/LG, Bluetooth LE, mode gamepad, dan stabilitas Wi-Fi terbaru belum terbukti di TV nyata. Sebaiknya tidak dirilis ke publik sebelum itu terbukti.
