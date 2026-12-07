# Pusat Input

Byremote bisa menjadi perangkat input Bluetooth HID untuk laptop, TV, dan HP Android: keyboard penuh, mouse/touchpad, gamepad, dan tombol media. Buka dari layar Remote (ikon keyboard di baris bawah).

## Jenis perangkat HID

| Jenis | Isi deskriptor | Pusat Input |
|---|---|---|
| Semua (PC, laptop, HP) | keyboard + media + mouse + gamepad | semua tab |
| Remote, Kombo | keyboard + media + mouse | Mouse, Keyboard, Media |
| Gamepad | gamepad + media | Gamepad, Media |
| Mouse/touchpad | mouse saja | Mouse |

Untuk gamepad pilih **Semua** atau **Gamepad**, lalu pasangkan ulang (deskriptor berubah, jadi penerima perlu memuat ulang).

## Isi

- **Mouse**: satu jari = gerak; ketuk = klik kiri; ketuk dua jari = klik kanan; tiga jari = klik tengah; dua jari geser = gulir vertikal dan horizontal; ketuk lalu geser = seret. Tombol Kiri/Tengah/Kanan/Mundur/Maju, Tahan (kunci seret), dan panah gulir. Report mouse: 5 tombol, X, Y, roda, AC Pan.
- **Keyboard**: kolom ketik langsung terkirim (hapus = Backspace); pengubah Ctrl/Alt/Shift/Win berlaku untuk tombol berikutnya; Esc, Tab, Enter, Bksp, Del, Home, End, PgUp, PgDn, Ins, panah, F1-F12; pintasan Salin, Tempel, Potong, Pilih semua, Urungkan, Ulangi, Cari, Alt+Tab, Win+D, Win, PrtSc, Alt+F4. Report keyboard 6KRO.
- **Gamepad**: D-pad (hat 8 arah), A/B/X/Y, L1/R1/L2/R2, Select/Start, dua stik analog (-127..127). Penomoran tombol mengikuti BTN_GAMEPAD Linux.
- **Media**: putar/jeda, sebelumnya/berikutnya, berhenti, mundur/maju cepat, volume, bisu, terang/redup, daya, beranda, kembali, menu, peramban, cari, segarkan, kalkulator.

## Yang belum terbukti

Di log nyata (laptop, LE) hanya tombol panah dan teks yang teruji. Mouse, gulir, seret, gamepad, dan tombol media lewat Pusat Input belum diuji di perangkat penerima nyata. Perilaku tiap sistem (Windows, macOS, Linux, Android, TV) bisa berbeda; ujilah satu per satu dan kirim log Byremote serta log penerima.

## Lanskap dan Wi-Fi

- Tab Keyboard memakai dua kolom saat layar lanskap dan satu kolom bergulir saat potret.
- Lewat Wi-Fi (Remote v2) hanya tab Keyboard yang aktif. Tombol dikirim sebagai tombol Android satu per satu (`AtvHidKeys`: F1-F12, Esc, Tab, Backspace, Delete, Home, End, PgUp, PgDn, Insert, panah, Enter). Pengubah Ctrl/Alt/Shift/Win tidak dibawa protokol Remote v2; gunakan Bluetooth HID untuk pintasan seperti Ctrl+C. Teks lewat Wi-Fi dikirim huruf demi huruf (huruf besar menjadi kecil, karakter di luar daftar dibuang).
- Belum diuji di perangkat nyata.
