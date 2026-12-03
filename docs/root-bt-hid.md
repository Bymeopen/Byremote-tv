# HP berroot tanpa profil HID Device (mis. POCO F4 GT)

**Gejala (log nyata):** `getProfileProxy(HID_DEVICE)` mengembalikan `started=true` tetapi `onServiceConnected` tidak pernah datang (`hid_proxy_ready` = 0), lalu
layar Byremote menampilkan "profil tidak tersedia". Artinya layanan profil HID Device di aplikasi Bluetooth sistem tidak berjalan.

**Penyebab yang paling sering dilaporkan (sumber komunitas, Android 9-10; belum dibuktikan untuk Android 17):** pabrikan mematikan konfigurasi
`profile_supported_hid_device` (nama lama `profile_supported_hidd`) saat build, sehingga layanan `HidDeviceService` tidak dimulai.

## Langkah, dari yang paling ringan
1. **Diagnosis (hanya membaca).** Build debug Byremote: Pengaturan > Bluetooth > Cek dukungan Bluetooth HID > bagian **Mode root** > *Diagnosis HID Device (root)*.
   Beri izin root ke Byremote: di Magisk muncul permintaan; di KernelSU/KernelSU Next buka pengelolanya, daftar Superuser, lalu aktifkan Byremote (tanpa itu `su` ditolak dan diagnosis menulis "root: TIDAK tersedia"). Hasil ringkas tampil di layar; rincian (paket Bluetooth, overlay, properti, dumpsys, logcat) ada di log
   (`root_cmd`, `root_out`). Bagikan log itu bila langkah berikutnya gagal.
2. **Percobaan runtime yang bisa dibalik.** Tombol *Aktifkan HID Device (root)* menjalankan `pm enable <paket>/com.android.bluetooth.hid.HidDeviceService`,
   mematikan dan menyalakan Bluetooth, lalu mengecek dukungan HID lagi. *Kembalikan ke bawaan (root)* menjalankan `pm default-state`.
   Catatan: bila layanan dimulai berdasarkan konfigurasi (bukan hanya status komponen), langkah ini saja tidak cukup; lanjut ke langkah 3.
3. **Modul overlay (Magisk atau KernelSU/KernelSU Next).** `tools/bt-hid-enabler/build.sh` membangun `dist/byremote-bt-hid-enabler-magisk.zip`: overlay statis yang menyalakan
   `profile_supported_hid_device` dan `profile_supported_hidd` untuk `com.android.bluetooth` dan `com.google.android.bluetooth`.
   Pasang lewat pengelola root (Magisk: Modul > Pasang dari penyimpanan; KernelSU/KernelSU Next: Modul > Pasang), lalu **mulai ulang HP**. Setelah itu jalankan *Cek dukungan* lagi.
   **KernelSU:** menurut panduan resminya, modul yang mengubah `/system` perlu **metamodule** (mis. meta-overlayfs) terpasang lebih dulu; tanpa itu berkas modul tidak dipasang. Untuk KernelSU Next saya tidak menemukan keterangan apakah aturan yang sama berlaku; periksa di pengelolanya (daftar modul/metamodule) sebelum menyimpulkan modul gagal.
   **Membatalkan:** nonaktifkan atau hapus modul di pengelola root dan mulai ulang.

## Peringatan
- Modul dan langkah 2 **belum pernah dijalankan** di Android 17 atau di POCO; ditulis dari sumber komunitas lama. Overlay statis hanya mengubah dua nilai boolean
  konfigurasi Bluetooth dan tidak menyentuh partisi sistem sungguhan (Magisk dan KernelSU bersifat systemless), tetapi tetap lakukan dengan sadar risiko.
- Kode root hanya ada di build debug; build rilis tidak memuat eksekusi proses (docs/security-posture.md).
- Setelah profil aktif, apakah TV menerima HP sebagai remote tetap hal terpisah.
