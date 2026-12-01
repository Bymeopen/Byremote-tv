# ADR 0017: Percobaan transport Bluetooth LE (HID over GATT)

Status: diterima sebagai PERCOBAAN (default mati). Tanggal: 2026-12-01.

## Konteks
Bluetooth HID klasik (`BluetoothHidDevice`) berhasil dipasangkan tetapi TV Polytron/HKC (Android TV 14, MediaTek) memutus sambungan 28-311 ms
setelah tersambung, dengan jenis perangkat REMOTE maupun tak terkategori; tidak ada satu pun permintaan GET/SET report dari TV (log nyata).
Registrasi `registerApp` tidak mengubah kelas perangkat (CoD) HP dan tidak ada jalur non-root untuk mengubahnya (riset: btif_hd.cc,
bta_hd_act.cc; API `setBluetoothClass` tersembunyi). Remote bawaan Polytron memakai Bluetooth LE.

## Keputusan
Tambah transport kedua `BleHidPlatform`: HP menjadi periferal LE (GATT server) dengan layanan HID 0x1812 (HID Information, Report Map, Control
Point, Protocol Mode, tiga karakteristik Report dengan Report Reference dan CCCD), Baterai 0x180F, dan Info Perangkat 0x180A, serta mengiklankan
UUID 0x1812. TV (central) yang memasangkan dan menyambung. `SwitchableHidPlatform` memilih transport saat bind; pengaturan `btTransport`
(CLASSIC bawaan, BLE percobaan). Mesin keadaan `BtHidManager` dipakai ulang tanpa perubahan.

Izin: `BLUETOOTH_ADVERTISE` ditambahkan ke manifest dan daftar putih. Alasan: tanpa izin ini GATT server tidak bisa mengiklankan di API 31+.
Izin hanya diminta saat pengguna memilih transport LE (alur izin yang sama dengan BLUETOOTH_CONNECT). Fitur `bluetooth_le` tidak wajib.

## Konsekuensi
- Menambah satu izin (13 izin). Pengguna yang tidak memilih LE tidak pernah melihat permintaan izin itu.
- Appearance GAP tidak bisa diatur dari aplikasi; host mengenali lewat UUID 0x1812. Alamat iklan bisa berubah setelah pasang ulang, sehingga pairing perlu diulang.
- Log baru: `ble_bind`, `ble_service_added`, `ble_adv_started/failed`, `ble_conn`, `ble_read`, `ble_cccd`, `ble_notify_*`.

## BELUM terbukti
- Bahwa Android TV (khususnya Polytron/HKC) memindai, memasangkan, dan memakai HP sebagai perangkat LE HID. Tidak ada sumber yang menyatakannya;
  perkiraan agen riset: peluang sisi HP sekitar 65-70%, sisi TV sekitar 35-40%.
- Bahwa Android tidak menolak layanan 0x1812 pada GATT server aplikasi di semua vendor (proyek komunitas mengklaim berfungsi, belum diuji di sini).
- Kode belum diuji di perangkat; hanya kompilasi, lint, dan tes unit pemilih transport.
