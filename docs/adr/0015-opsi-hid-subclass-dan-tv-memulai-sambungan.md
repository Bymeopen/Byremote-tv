# ADR 0015: Opsi HID (subclass, kompatibel, TV yang memulai sambungan) sebagai percobaan A/B

Status: diterima sebagai percobaan; tidak ada opsi yang terbukti memperbaiki.

## Konteks
Pada uji nyata dengan TV Polytron, TV memutus sambungan HID sesaat setelah Connected: 28-311 ms pada sambungan yang dimulai HP, dan 8-46 ms setelah
Connected pada konfigurasi COMBO (angka dari log yang dibawa pemilik; berkas log tidak ada di repo). Penyebabnya tidak diketahui. Satu-satunya petunjuk
adalah perbandingan dengan pembacaan kode aplikasi remote Bluetooth lain yang disebut berhasil: subclass tak terkategori, QoS best-effort, dan tidak membalas
GET/SET report. Perbedaan itu belum terbukti sebagai sebabnya. Kelas perangkat (CoD) HP tidak bisa diubah tanpa akses sistem.

## Keputusan
Tiga pengaturan HID di `SettingsModel` (disimpan di `SettingsStore`, UI di `Secondary.kt`, dicatat di log snapshot pengaturan), diterapkan ke `HidPlatformAdapter`:
- `btSubclass`: `REMOTE` (bawaan), `COMBO`, `KEYBOARD`, `UNCATEGORIZED`; hanya mengubah subclass di catatan SDP.
- `btCompat` (bawaan true): QoS best-effort, deskripsi SDP generik "Bluetooth HID Device", dan tanpa balasan callback GET/SET report. false = tanpa QoS, deskripsi lengkap, balasan diberikan.
  Subclass di SDP pada kode saat ini selalu mengikuti `btSubclass` (komentar di `SettingsModel` yang mengaitkan `btCompat` dengan subclass tak terkategori tidak sama dengan kode; yang berlaku adalah kode).
  Mengubah `btCompat` atau `btSubclass` saat HID dipakai memicu pendaftaran ulang profil (stop lalu start).
- `btHostConnect` (bawaan false): setelah pairing, HP tidak memulai sambungan, melainkan menunggu TV menyambung dari daftar perangkat terpasang (menunggu sampai `BT_WAIT_TV_MS` = 120 dtk, versus 20 dtk bila HP yang memulai).
- Log baru `hid_cb_app_status`, `hid_cb_connection`, `hid_cb_get_report`, `hid_cb_set_report`, `hid_cb_interrupt_data`, dan `hid_register_profile` supaya tiap kombinasi bisa dibandingkan.

Opsi dipertahankan sebagai percobaan A/B oleh pemilik, bukan ditetapkan satu konfigurasi benar.

## Konsekuensi
- Tidak ada izin baru. Permukaan pengaturan bertambah tiga (di luar `voicePhone`, lihat ADR 0014 dan PRD FR-VOI-004); pengguna awam sebaiknya tidak perlu menyentuhnya.
- Kombinasi opsi banyak; hasil uji tiap kombinasi harus dicatat pemilik (matriks hasil belum ada).
- ADR 0004 (reconnect HID, penerimaan koneksi yang dimulai TV) tetap berlaku; `btHostConnect` memakai jalur penerimaan itu.

## Belum terbukti
- Bahwa salah satu kombinasi membuat TV Polytron mempertahankan sambungan HID. Belum ada hasil A/B.
- Bahwa `btHostConnect` membuat TV menyambung andal; TV tidak selalu menampilkan HP di daftar perangkatnya.
- Bahwa subclass di SDP berpengaruh pada keputusan TV; CoD HP tetap tidak berubah.
- Perilaku di TV selain Polytron dan HP selain Xiaomi.
