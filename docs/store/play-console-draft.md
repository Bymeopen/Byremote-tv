# Draf isian Play Console (belum diajukan)

Untuk ditinjau pemilik. Jawaban resmi ditentukan pemilik akun dan kebijakan Google saat pengajuan; ini hanya titik awal yang dicocokkan ke kode dan manifest.

## Keamanan data (Data safety)
- **Data dikumpulkan pengembang:** tidak ada. Tidak ada server, akun, analitik, iklan, atau SDK pihak ketiga yang menghubungi luar.
- **Data dibagikan ke pihak ketiga:** tidak ada.
- **Audio (Suara):** dikirim ke TV milik pengguna di jaringan lokal selama tombol ditahan, tidak ke pengembang. Pemilik memutuskan bagaimana mengisinya setelah membaca panduan Google tentang data yang diproses di perangkat/jaringan lokal pengguna.
- **Enkripsi saat transit:** koneksi Remote v2 memakai TLS dengan pin sertifikat; Bluetooth dan IR mengikuti protokol masing-masing. **Penghapusan data:** Hapus TV di aplikasi menghapus kunci dan data TV; mencopot aplikasi menghapus semuanya.

## Deklarasi izin dan layanan
- **Layanan latar `connectedDevice`:** menjaga koneksi ke TV/perangkat Bluetooth yang dipasangkan pengguna selama remote dipakai; selalu ada notifikasi (tombol aksi cepat opsional di Pengaturan); sesi berhenti lewat Putuskan atau setelah idle 5 menit (angka dari log sesi; konfirmasi di kode sebelum diajukan). Play meminta video demonstrasi. Lihat PRD Lampiran A.
- **RECORD_AUDIO:** fitur Suara; diminta saat dipakai, bukan saat awal.
- **Tidak diminta:** SMS/Log panggilan, lokasi, aksesibilitas, overlay, QUERY_ALL_PACKAGES, REQUEST_INSTALL_PACKAGES, kamera, kontak.

## Persyaratan lain (dari PRD Lampiran A, diverifikasi November 2026)
- Target SDK: API 36 sudah dipenuhi (`targetSdk 36`).
- Akun personal baru: closed test ≥12 tester selama 14 hari berturut-turut.
- Tanda tangan: unggah ke Play dengan Play App Signing; simpan kunci unggahan sendiri (`signing/README.md`).
- Kebijakan privasi: draf di `docs/store/privacy-policy.md`; perlu URL publik.

## Mengapa lewat Play membantu
Pemeriksaan "risiko akses aplikasi" Play Integrity membedakan aplikasi dari Play dan aplikasi tidak dikenal. Sumber dan batasnya ada di `docs/security-posture.md` bagian 4.
