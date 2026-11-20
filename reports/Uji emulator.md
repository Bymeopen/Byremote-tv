# Uji emulator Byremote TV

Berkas bukti: `/tmp/claude-0/-home-user-Byremote-tv/f67111fa-b4d4-5014-a739-f2e3c7c85918/scratchpad/emulator/` (PNG 01-19, `logcat_full.txt`, `logcat_crash.txt`, `emulator.log`). SDK ada di `.../scratchpad/sdk/` (±4,4 GB, di luar repo).

## Lingkungan
- Android Emulator 37.3.10 (QEMU), TCG tanpa KVM. Emulator 37 menolak `-accel off` kecuali `ANDROID_I_WANT_MY_TCG=yes`; dengan variabel itu berjalan.
- System image `android-30;default;x86_64` (Android 11), AVD 720x1280, 280 dpi, RAM 2 GB, 3 core, `-no-window -no-snapshot -gpu swiftshader_indirect`.
- Boot selesai (`sys.boot_completed=1`) dalam 375 detik. Total sesi sampai emulator dimatikan ±20 menit.
- APK: `byremote-tv-debug-d8158dd.apk`, paket `id.byremote.tv`, versi 1.0.0-rc, minSdk 28.
- Emulator lambat: `adb install` 1 m 43 s; System UI sempat ANR saat pertama (dialog "System UI isn't responding", saya tutup dengan Wait; lalu `hide_error_dialogs=1` dan animasi 0). Itu artefak TCG, bukan bug aplikasi.
- UI aplikasi tampil berbahasa Inggris (locale emulator), bukan Indonesia.

## Yang benar-benar diuji dan dilihat
- Peluncuran: MainActivity fokus, tidak ada crash. `logcat -b crash` kosong (0 baris), 0 "FATAL EXCEPTION" di logcat penuh.
- Layar awal "Which kind of TV is it?" (Langkah 1 dari 3), 4 pilihan + Continue, tautan Settings / System log / About, dan "Test mode without a TV (debug)": tata letak rapi, tidak ada teks terpotong (01-02).
- Layar pencarian (Langkah 2 dari 3): dibuka 30 detik; pesan "No TV found ..." dengan Try again / Enter IP manually / Use Bluetooth (03-04).
- Log sistem (05), diamati di dalam aplikasi (bukan logcat; logcat tidak memuat tag ini): `nsd_diag_start wifiEnabled=true lockHeld=true sdk=30 target=_androidtvremote2._tcp probe=_googlecast._tcp`, `nsd_started`, `discovery_timeout seconds=15`, `nsd_closed found=0 resolved=0 probeFound=0 elapsedMs=30139 verdict=no_mdns_at_all`, `discovery_end total=0`. Hasil sesuai harapan tanpa TV. Peristiwa `nsd_progress` tidak muncul (wajar, found=0). Catatan: `elapsedMs=30139` sedangkan timeout tampak 15 detik; selisih ±15 detik antara `discovery_timeout` dan `nsd_closed` mungkin disengaja (fase probe), belum saya selidiki.
- Settings (06) dan About (07, "Version 1.0.0-rc", lisensi): terbaca, tidak ada tumpang tindih pada bagian yang terlihat. Hanya bagian atas yang saya tangkap; saya tidak menggulir ke bawah.
- Mode demo "Test TV (demo)" (08): D-pad, OK, BACK/HOME/MENU/VOICE, volume, panel TYPE/NUMBERS/MEDIA/APPS tampil. Panel angka terbuka (10), tetapi di layar 720x1280 hanya baris 1-2-3 terlihat; sisanya di bawah lipatan dan saya tidak menguji apakah panel bisa digulir (swipe 15 tidak mengubah apa pun).
- Font besar: skala 2.0 (13): label "NUMBERS" terpotong jadi "NUMBE", "MEDIA" terpotong, nama TV "Test TV (demo)" menjadi "Test ...", panel bawah terpotong tanpa kolom ketik. Skala 1.3 (12) hanya ditangkap, tidak saya telaah rinci.
- Landscape (16, 18): kolom kiri (D-pad, tombol, volume) lebih tinggi dari layar 720 px; baris BACK/HOME/MENU/VOICE terpotong sebelum digulir, volume tidak terlihat; setelah menggulir (18) semuanya terjangkau. Panel kanan memuat teks "The TV has not asked for text. Select a search field on the TV first". Nama TV terpotong "Test T...".
- 800x1280 @213 dpi (17): tata letak utuh, tidak terpotong; area kosong besar di antara header dan D-pad.
- Setelah restart orientasi / skala font kembali (15, 19): panel bawah portrait hanya menampilkan baris TYPE/NUMBERS/MEDIA/APPS, lalu pita kosong di bawahnya (tidak ada kolom ketik seperti di 08). Belum jelas apakah ini bug (tinggi sheet tidak dihitung ulang setelah perubahan konfigurasi) atau keadaan sheet normal; belum saya reproduksi tanpa perubahan konfigurasi.
- Pop up 1 detik: TIDAK terverifikasi. Screenshot butuh beberapa detik di TCG (09, 14 tidak menampilkan pop up).
- Tidak diuji: layar Kesehatan Koneksi, Pintasan, onboarding penuh, mengetik, tombol Voice, ganti TV dari dropdown, tema/ bagian bawah Settings.

## Temuan ringkas
1. Tidak ada crash/ANR dari aplikasi pada alur yang diuji.
2. Font 2.0: label tombol panel dan nama TV terpotong (13).
3. Landscape: konten kolom kiri melebihi tinggi layar, harus digulir (16 vs 18); perlu dipastikan itu disengaja.
4. Portrait setelah perubahan konfigurasi: panel bawah tampak terpotong dengan pita kosong (19). Perlu verifikasi di perangkat nyata.

## Tidak bisa diuji di emulator
IR (tidak ada ConsumerIrManager), Bluetooth HID, penemuan mDNS dengan TV nyata, pairing Android TV Remote v2, getar, tombol volume fisik, kinerja nyata (TCG jauh lebih lambat).

## Catatan
Emulator dimatikan dengan `adb emu kill`, adb server dihentikan, tidak ada proses emulator tersisa. Kode sumber tidak diubah, tidak ada commit/push.
