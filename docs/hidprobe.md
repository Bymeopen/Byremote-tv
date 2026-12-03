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

**LE (HOGP)**
1. HP A: Pengaturan > Bluetooth: transport LE (izin iklan), jenis Remote/Keyboard/Gamepad, mulai pairing Bluetooth (iklan menyala).
2. HP B: tab BLE > Pindai (hanya HID) > Pasangkan > Inspeksi. Harapan: layanan 0x1812, Report Map "SAMA PERSIS" dengan deskriptor Byremote, notifikasi aktif.
3. Tekan tombol di HP A: baris NOTIFIKASI muncul di hasil inspeksi, dan (bila HP B memperlakukan HOGP sebagai input) event di tab Input.

## Batas yang jujur
- Aplikasi ini belum dijalankan di perangkat nyata oleh pembuatnya; yang teruji otomatis hanya logika murni (pembaca Report Map, nama UUID, nama sumber input).
- Apakah HP B meneruskan HID klasik atau LE sebagai perangkat input bergantung pada Bluetooth stack pabrikannya, sama seperti sisi perangkat.
  Bila tab Input kosong padahal tab BLE menunjukkan notifikasi, penerimaan HOGP di HP B yang tidak aktif, bukan pasti kesalahan HP A.
- Hasil di sini tidak menjamin TV menerima HP sebagai remote; TV bisa memilih lebih ketat (mis. memeriksa nama, VID/PID, atau layanan suara).
