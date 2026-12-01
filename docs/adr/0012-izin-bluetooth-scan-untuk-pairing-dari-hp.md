# ADR 0012: Izin BLUETOOTH_SCAN untuk memasangkan TV dari HP

Status: diterima (2026-12-01). Menjawab Q-18.

## Konteks
Alur lama hanya menunggu TV memulai pairing ke HP (HP dijadikan terlihat, TV memilihnya). Pada uji nyata, TV Android 14 pemilik
tidak berhasil lewat alur itu, sedangkan aplikasi remote Bluetooth lain berhasil karena HP yang **mencari** TV, memasangkannya
(dialog kode sistem), lalu menyambung sebagai perangkat HID. Mencari perangkat di Android 12+ butuh izin runtime `BLUETOOTH_SCAN`.

## Keputusan
- Tambah `BLUETOOTH_SCAN` dengan `android:usesPermissionFlags="neverForLocation"`: pencarian tidak dipakai untuk menurunkan lokasi,
  jadi tidak butuh izin lokasi.
- Izin diminta saat pengguna mengetuk **Cari perangkat Bluetooth**, bukan saat awal.
- Daftar perangkat yang sudah dipasangkan hanya memakai `BLUETOOTH_CONNECT` (sudah ada).
- Di API 30 ke bawah pencarian tidak ditawarkan (akan butuh izin lokasi); hanya perangkat yang sudah dipasangkan dan MAC manual.
- `BLUETOOTH_ADVERTISE` tidak ditambahkan: HP dijadikan terlihat lewat `ACTION_REQUEST_DISCOVERABLE` (dialog sistem).

## Konsekuensi
- Daftar izin APK (scripts/allowed-permissions.txt) bertambah satu. Kebijakan privasi dan formulir keamanan data perlu menyebut pencarian
  perangkat Bluetooth sekitar; hasil pencarian tidak disimpan dan tidak dikirim ke luar HP.
- Perilaku `neverForLocation` pada Xiaomi/HyperOS belum diuji; uji di Xiaomi 17.
