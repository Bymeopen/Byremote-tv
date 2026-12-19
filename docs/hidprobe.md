# Byremote HID Probe (aplikasi uji kedua)

Modul `:hidprobe` (paket `id.byremote.hidprobe`) adalah "TV palsu": dipasang di HP KEDUA untuk menguji Bluetooth HID dari Byremote TV tanpa TV.
Bukan bagian dari rilis Byremote; hanya build debug untuk uji pribadi.

## Yang diperiksa
- **Tab Input:** perangkat input yang muncul di sistem HP penerima (nama, VID:PID, sumber: keyboard, dpad, gamepad, mouse) dan tiap tombol atau gerakan
  yang masuk. Ini bukti paling langsung bahwa HID sampai dan dikenali Android, untuk jalur klasik maupun LE yang sudah terpasang.
- **Tab BLE:** memindai perangkat yang mengiklankan HID 0x1812, memasangkan (bond), lalu menyambung sebagai klien GATT seperti TV:
  daftar layanan, Report Map (dibandingkan byte demi byte dengan deskriptor Byremote FULL/GAMEPAD/CONSUMER_ONLY), Report Reference, HID Information,
  PnP ID, dan notifikasi report.
- **Tab Klasik:** mencari, memasangkan, dan memeriksa UUID SDP; UUID 0x1124 berarti perangkat mengiklankan profil HID klasik.
- **Tab Log:** log lengkap (20.000 baris, juga disimpan ke berkas dengan rotasi 2 MB). Tombol **Salin**, **Bagikan** (berkas utuh lewat aplikasi lain), dan **Bersihkan**; sakelar "Catat setiap event gerak".
  Header mencatat perangkat, versi Android, izin, nama adaptor, dan perangkat yang sudah terpasang. Peristiwa sistem Bluetooth (ACL tersambung/terputus, bond, mode terlihat, UUID) dicatat otomatis.

## Uji touchpad (Byremote sebagai mouse/touchpad Bluetooth)
Catatan hasil uji nyata (3 Des 2026, Xiaomi 17 ke POCO F4 GT): jenis **Remote** (deskriptor lengkap, termasuk mouse) tersambung stabil sekitar 61 detik, kursor bergerak dan klik terkirim.
Jenis **Mouse/touchpad** (hanya mouse) belum pernah diuji di perangkat nyata. Tiga percobaan sambung pertama pada sesi yang sama diputus peer dalam 1,2-1,6 detik; penyebabnya belum diketahui.
1. HP A (Byremote): **Tambah TV > Pairing Bluetooth**, pada Jenis perangkat pilih **Mouse/touchpad** (SDP mouse, deskriptor hanya mouse, paling sederhana untuk host).
2. HP B (Probe): tab **Klasik**, ketuk **Terlihat** lalu **Cari**. Di HP A ketuk **Cari**, pilih HP B, konfirmasi kode di kedua HP (atau pasangkan dari sisi Probe).
3. Setelah tersambung, Byremote langsung membuka layar Touchpad dalam mode kursor. Geser jari untuk menggerakkan kursor, ketuk untuk klik.
4. HP B: tab **Input** menampilkan perangkat mouse baru, lalu baris `GERAK ACTION_HOVER_MOVE ...` dan klik. Tab **Log** mencatat `Input: perangkat ditambah` dan `dilepas` beserta waktunya;
   selisih keduanya menunjukkan berapa lama host mempertahankan perangkat (jika selalu sekitar 2 detik, host yang memutus).

## Bila pemindaian BLE kosong
Probe mencatat tiap perangkat yang ditemukan dan, setelah 12 detik tanpa hasil, menulis petunjuk di log. Hasil kosong bisa berarti HP pengirim tidak mengiklankan:
periksa log Byremote (tombol bagikan log) untuk `ble_adv_started` (iklan menyala) atau `ble_adv_failed` (gagal, dengan kode), dan pastikan pairing LE masih terbuka di Byremote.
Bawaan Probe sekarang menampilkan semua perangkat (HID ditandai ●); nyalakan filter hanya bila daftar terlalu ramai.

## Cara uji dua HP
Pasang KEDUA aplikasi di KEDUA HP supaya peran bisa ditukar: log nyata menunjukkan ada HP yang profil HID klasiknya tidak pernah siap (`hid_proxy_ready` = 0),
jadi HP itu hanya mungkin berperan sebagai penerima atau lewat LE.

**Klasik** (HP A = Byremote sebagai perangkat, HP B = Probe sebagai penerima)
1. HP A: Pengaturan > Bluetooth: transport Klasik, jenis Remote atau Keyboard. Tambah TV > Pairing Bluetooth, lalu "Jadikan HP terlihat".
2. HP B: tab Klasik > Cari, ketuk Pasangkan pada HP A, lalu Periksa UUID. Harapan: HID 0x1124 ADA.
3. HP A: pilih HP B di daftar perangkat Bluetooth untuk menyambung. Tekan tombol di remote HP A.
4. HP B: tab Input harus menampilkan perangkat baru dan event tombol.

**LE (HOGP)** (revisi setelah uji nyata 3 Des 2026)
1. HP A (Byremote): Pengaturan > Bluetooth: transport LE, jenis perangkat (Remote/Keyboard/Kombo/Mouse/Gamepad), lalu mulai Pairing Bluetooth. **Setiap kali jenis perangkat diganti, iklan diulang dan alamat acak HP A berubah**: pindai ulang di HP B dan pasangkan segera (alamat yang tidak terlihat 20 detik dibuang dari daftar).
2. HP B (Probe): tab BLE > Pindai > Pasangkan. Pemasangan LE berhasil bila log menunjukkan `bond ... -> TERPASANG`. Lalu Inspeksi untuk melihat pohon GATT (layanan HID 0x1812 dan jumlah karakteristik Report, yang harus sama dengan jumlah report ID jenis perangkatnya: Remote/Kombo 3, Gamepad 2, Mouse 1).
3. **Isi HID tidak bisa dibaca aplikasi biasa.** Android menjatuhkan pembacaan Report Map/Report/HID Information oleh aplikasi non-sistem tanpa jawaban (butuh izin sistem). Karena itu Inspeksi melewati bagian itu (sakelar "Coba baca karakteristik HID" hanya untuk HP berizin khusus).
4. Bukti HID sebenarnya: di HP B buka Pengaturan Bluetooth sistem, ketuk HP A di daftar terpasang dan nyalakan profil **Perangkat input**. Bila berhasil, tab **Input** menampilkan perangkat baru dan event tombol/gerak, dan log Byremote di HP A memuat `ble_read` untuk 2A4A/2A4B serta `ble_cccd`.

## Uji touchpad (Byremote sebagai mouse/touchpad Bluetooth)
Catatan hasil uji nyata (3 Des 2026, Xiaomi 17 ke POCO F4 GT): jenis **Remote** (deskriptor lengkap, termasuk mouse) tersambung stabil sekitar 61 detik, kursor bergerak dan klik terkirim.
Jenis **Mouse/touchpad** (hanya mouse) belum pernah diuji di perangkat nyata. Tiga percobaan sambung pertama pada sesi yang sama diputus peer dalam 1,2-1,6 detik; penyebabnya belum diketahui.
1. HP A (Byremote): **Tambah TV > Pairing Bluetooth**, pada Jenis perangkat pilih **Mouse/touchpad** (SDP mouse, deskriptor hanya mouse, paling sederhana untuk host).
2. HP B (Probe): tab **Klasik**, ketuk **Terlihat** lalu **Cari**. Di HP A ketuk **Cari**, pilih HP B, konfirmasi kode di kedua HP (atau pasangkan dari sisi Probe).
3. Setelah tersambung, Byremote langsung membuka layar Touchpad dalam mode kursor. Geser jari untuk menggerakkan kursor, ketuk untuk klik.
4. HP B: tab **Input** menampilkan perangkat mouse baru, lalu baris `GERAK ACTION_HOVER_MOVE ...` dan klik. Tab **Log** mencatat `Input: perangkat ditambah` dan `dilepas` beserta waktunya;
   selisih keduanya menunjukkan berapa lama host mempertahankan perangkat (jika selalu sekitar 2 detik, host yang memutus).

## Bila pemindaian BLE kosong
Probe mencatat tiap perangkat yang ditemukan dan, setelah 12 detik tanpa hasil, menulis petunjuk di log. Hasil kosong bisa berarti HP pengirim tidak mengiklankan:
periksa log Byremote (tombol bagikan log) untuk `ble_adv_started` (iklan menyala) atau `ble_adv_failed` (gagal, dengan kode), dan pastikan pairing LE masih terbuka di Byremote.
Bawaan Probe sekarang menampilkan semua perangkat (HID ditandai ●); nyalakan filter hanya bila daftar terlalu ramai.

## Cara uji dua HP
Pasang KEDUA aplikasi di KEDUA HP supaya peran bisa ditukar: log nyata menunjukkan ada HP yang profil HID klasiknya tidak pernah siap (`hid_proxy_ready` = 0),
jadi HP itu hanya mungkin berperan sebagai penerima atau lewat LE.

**Klasik** (HP A = Byremote sebagai perangkat, HP B = Probe sebagai penerima)
1. HP A: Pengaturan > Bluetooth: transport Klasik, jenis Remote atau Keyboard. Tambah TV > Pairing Bluetooth, lalu "Jadikan HP terlihat".
2. HP B: tab Klasik > Cari, ketuk Pasangkan pada HP A, lalu Periksa UUID. Harapan: HID 0x1124 ADA.
3. HP A: pilih HP B di daftar perangkat Bluetooth untuk menyambung. Tekan tombol di remote HP A.
4. HP B: tab Input harus menampilkan perangkat baru dan event tombol.

**LE (HOGP)** (revisi setelah uji nyata 3 Des 2026)
1. HP A: Pengaturan > Bluetooth: transport LE (izin iklan), jenis Remote/Keyboard/Gamepad, mulai pairing Bluetooth (iklan menyala).
2. HP B: tab BLE > Pindai (hanya HID) > Pasangkan > Inspeksi. Harapan: layanan 0x1812, Report Map "SAMA PERSIS" dengan deskriptor Byremote, notifikasi aktif.
3. Tekan tombol di HP A: baris NOTIFIKASI muncul di hasil inspeksi, dan (bila HP B memperlakukan HOGP sebagai input) event di tab Input.

## Batas yang jujur
- Aplikasi ini belum dijalankan di perangkat nyata oleh pembuatnya; yang teruji otomatis hanya logika murni (pembaca Report Map, nama UUID, nama sumber input).
- Apakah HP B meneruskan HID klasik atau LE sebagai perangkat input bergantung pada Bluetooth stack pabrikannya, sama seperti sisi perangkat.
  Bila tab Input kosong padahal tab BLE menunjukkan notifikasi, penerimaan HOGP di HP B yang tidak aktif, bukan pasti kesalahan HP A.
- Hasil di sini tidak menjamin TV menerima HP sebagai remote; TV bisa memilih lebih ketat (mis. memeriksa nama, VID/PID, atau layanan suara).

## Daftar uji (0.9)

Tab Input menampilkan daftar kemampuan input yang sudah terlihat dari perangkat Bluetooth (mouse, keyboard, media, gamepad). Tiap baris berubah dari ○ menjadi ✓ saat event pertamanya diterima, dan dicatat sebagai `TERLIHAT: ...` di log. Dipakai bersama Pusat Input Byremote: jalankan tiap tab di Byremote lalu lihat baris mana yang tetap ○. Tombol Kosongkan mengulang dari awal. Daftar ini hanya membuktikan event sampai ke Android penerima, bukan bahwa sistem lain (Windows, macOS, TV) akan menerimanya.

## Penyaringan asal perangkat, pita status, tanda (Probe 0.61+)
- Perangkat input dipisah menjadi "kemungkinan Bluetooth" (nama cocok dengan perangkat terpasang/ACL tersambung, atau Android menandainya eksternal), "bawaan HP" (gpio-keys, pmic_*, Xiaomi_Touch_*, virtual) dan "asal tidak pasti". Hanya yang pertama menjadi bukti DIAGNOSA; daftar uji menghitung bluetooth dan tidak pasti, tidak menghitung bawaan. Tiap baris TERLIHAT memuat `dari: nama [VID:PID] (asal)`.
- Klik/seret mouse dicatat lewat `dispatchTouchEvent` (layar sentuh HP sendiri diabaikan). Tombol **Tangkap pointer** memakai pointer capture untuk delta relatif.
- Pita atas: "Probe tidak di depan: event tidak direkam" dan umur event terakhir. Tab Log: **Tandai** menulis `=== TANDA n HH:mm:ss.SSS epoch_ms=... ===`. Laporan Salin diawali ringkasan sesi (event per perangkat, perangkat muncul, ACL per alamat).
- Inspeksi ke perangkat yang sudah terpasang dan tersambung meminta konfirmasi (koneksi GATT klien kedua).
