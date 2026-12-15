# Riset remote AC inframerah (15 Des 2026)

Status: **riset saja, belum ada kode AC**. Semua butir di bawah dari pembacaan sumber publik; yang tidak ditemukan ditulis "tidak ditemukan".

## Temuan
- Remote AC bersifat *stateful*: tiap tombol mengirim seluruh keadaan (mode, suhu, kipas, swing, timer) dalam satu frame panjang dengan checksum; encoder satu merek umumnya tidak cocok untuk merek lain. Beda dengan TV yang satu kode per tombol.
- Protokol AC terdaftar di pustaka referensi IRremoteESP8266 (daftar: https://raw.githubusercontent.com/crankyoldgit/IRremoteESP8266/master/SupportedProtocols.md, dibuat 2 Jan 2026): Daikin (banyak varian), Panasonic_AC, LG/LG2, Samsung_AC, Sharp_AC, Gree, Midea, Toshiba_AC, Mitsubishi (beberapa), Hitachi (beberapa), Haier, Sanyo, TCL, Carrier, Fujitsu, Electra, Coolix (dipakai juga merek Midea/Beko). Total protokol AC tidak tertulis di halaman itu.
- **Polytron: protokol/OEM tidak ditemukan** di IRremoteESP8266, Flipper-IRDB (tidak ada folder Polytron), maupun SmartIR (halaman utama). Tidak ada dugaan yang terverifikasi.
- **Lisensi:** IRremoteESP8266 = LGPL-2.1 → tidak boleh disalin ke proyek Apache-2.0 ini; encoder harus ditulis ulang dari spesifikasi/rekaman sendiri. Flipper-IRDB (Lucaslhm) menyatakan CC0-1.0 di README (kontribusi sebelum commit 2319685 tidak tercakup); impor TV kita memakai flipperdevices/IRDB (MIT). SmartIR = MIT (nama "SmartIR" tak boleh dipakai).
- Frame yang berhasil dibaca hanya sebagian Coolix (24 bit: mode 2 bit, suhu 4 bit, kipas 3 bit, sensor 5 bit); timing dan checksum tidak terbaca. Tidak ada vektor uji heksa untuk merek lain.

## Syarat sebelum menulis encoder
1. Model remote/AC Polytron + HP dengan pemancar IR (belum diperiksa).
2. Rekaman raw remote asli (atau foto label model) untuk memastikan protokol; tanpa AC fisik sinyal tidak dapat dibuktikan benar.
3. Per merek: spesifikasi publik atau rekaman sendiri + vektor uji (frame heksa ↔ pengaturan).

## Rencana
- Fase 1: layar cek pemancar IR + impor kode AC mentah dari Flipper-IRDB ACs (parser `.ir` sudah ada), tombol per-keadaan.
- Fase 2: encoder terstruktur (suhu/mode/kipas) per merek, mulai dari yang tervalidasi dengan rekaman/vektor uji.

## Pembaruan 16 Des (build 92)
- Foto remote AC Polytron: tombol SMART, MODE, SUPER, FAN SPEED, iFEEL, SLEEP, swing, CLOCK, TIMER ON/OFF, QUIET, DIMMER, ECONOMY. Protokolnya tetap tidak terbukti dari foto.
- Uji nyata: 13 kode Flipper-IRDB (CC0) dikirim ke AC (log: `ir_send result=Sent`), tidak ada respons.
- Pendekatan baru: kode AC dari SmartIR (MIT, 396 model) diuji otomatis satu per satu. Bila tidak ada yang cocok, jalan pasti tetap merekam sinyal remote asli (butuh penerima IR; IR blaster HP hanya pemancar).
