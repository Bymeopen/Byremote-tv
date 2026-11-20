# Basis data kode IR remote TV dan protokol IR (status 2026-11-20)

Catatan: riset dibatasi ~15 panggilan. Akses GitHub API ditolak oleh sesi (403, repo tidak di-attach), jadi hitungan merk/perangkat per repo TIDAK terverifikasi. Tidak ada kode heksa merk yang dicantumkan (sengaja, tidak diverifikasi).

## Protokol mana yang mencakup >=80% merk TV; parameter tepat tiap protokol

### Takeaway
Parameter primer terverifikasi untuk NEC/NEC-ext, Sony SIRC, RC5/RC5X, RC6 mode 0 (SB-Projects) dan Samsung32 (sekunder). Klaim ">=80% merk TV" TIDAK punya sumber primer; secara praktis NEC-family (Samsung32, LG, banyak TV Asia/OEM), SIRC, RC5/RC6, Panasonic/Kaseikyo dan Sharp adalah kandidat utama, tetapi persentase tidak terverifikasi.

### Cited Findings
- NEC: carrier 38 kHz, duty 1/4 atau 1/3; burst 560 us; bit 1 = 2,25 ms total, bit 0 = 1,125 ms; LSB dulu; header 9 ms burst + 4,5 ms space; 8-bit alamat, 8-bit perintah, lalu keduanya dibalik (inverted); 1 burst 560 us penutup; repeat tiap 110 ms berupa 9 ms burst + 2,25 ms space + 560 us burst — [SB-Projects NEC](https://www.sbprojects.net/knowledge/ir/nec.php)
- NEC extended: alamat 16 bit (tanpa redundansi), perintah 8 bit tetap dengan inversi (256 perintah/alamat); alamat yang byte rendahnya = invers byte tingginya dianggap NEC standar — [SB-Projects NEC](https://www.sbprojects.net/knowledge/ir/nec.php)
- Sony SIRC: carrier 40 kHz; bit 1 = burst 1,2 ms, bit 0 = burst 0,6 ms, tiap burst diikuti space 0,6 ms; header 2,4 ms burst + 0,6 ms space; LSB dulu; 12-bit = 7 command + 5 address; 15-bit = 7 command + 8 address; 20-bit = 7 command + 5 address + 8 extended; repeat tiap 45 ms (start ke start). Penulis menyatakan data berasal dari pengukurannya dan belum diverifikasi semua situasi — [SB-Projects SIRC](https://www.sbprojects.net/knowledge/ir/sirc.php)
- RC5: carrier 36 kHz; bit 1,778 ms (64 siklus); Manchester (0 = burst di paruh pertama, 1 = burst di paruh kedua); 14 bit: S1=1, S2=1, toggle, 5 alamat, 6 perintah (MSB dulu); repeat 114 ms; RC5X: S2 dipakai sebagai bit perintah ke-7 (terbalik) — [SB-Projects RC5](https://www.sbprojects.net/knowledge/ir/rc5.php)
- RC6 mode 0: carrier 36 kHz, duty 25-50%; unit t = 16 periode = 444 us; leader 6t mark + 2t space (2,666 ms + 0,889 ms); start bit 1; mode bit 000; trailer/toggle bit lebar 2t+2t; Manchester kebalikan RC5 (1 = mark lalu space); 8-bit address + 8-bit command MSB dulu; signal-free 6t — [SB-Projects RC6](https://www.sbprojects.net/knowledge/ir/rc6.php)
- Samsung32 (sumber sekunder, port Perl yang mengutip IRremoteESP8266): header 4480 us mark + 4480 us space (8x560), bit mark 560 us, space 560 (0) / 1680 (1), stop mark 560; frame = alamat, komplemen alamat, perintah, komplemen perintah; carrier ~38 kHz (forum) — hasil [pencarian web](https://metacpan.org/pod/Protocol::IR::Proto::SAMSUNG); belum dicek ke sumber primer ir_Samsung.h
- IRremoteESP8266 mendekode flag protokol TV/AV antara lain NEC, RC5, RC6, SONY, PANASONIC, JVC, SAMSUNG, SAMSUNG36, LG, SANYO, MITSUBISHI, SHARP, DENON, PIONEER, DISH, WHYNTER (daftar tampak bisa tidak lengkap) — [IRremoteESP8266.h](https://github.com/crankyoldgit/IRremoteESP8266/blob/master/src/IRremoteESP8266.h)

### Inferences
- Jumlah protokol yang perlu didukung untuk cakupan TV luas kecil (NEC/ext, Samsung32, Sony SIRC 12/15/20, RC5/RC6, Panasonic/Kaseikyo, Sharp, JVC, Toshiba/LG varian NEC). Pola mentah (raw) menutup sisanya tanpa perlu decoder.
- Karena ConsumerIrManager menerima pola mentah, encoder protokol hanyalah konversi (protokol, alamat, perintah) -> array mikrodetik.

### Gaps
- Persentase merk dunia per protokol: tidak ada sumber; tidak terverifikasi.
- Parameter primer Panasonic/Kaseikyo, Sharp, JVC, RCA, Toshiba, LG, Pioneer, Samsung32 (primer): tidak sempat diambil. Varian Hisense/TCL: tidak terverifikasi (kemungkinan NEC, belum dibuktikan).

## Basis data terbuka dan komersial: lisensi, ukuran, cakupan, kualitas, cara memuat

### Takeaway
Flipper-IRDB (CC0-1.0) adalah yang paling aman dibundel. irdb (probonopd) punya lisensi khusus bersyarat (notifikasi, atribusi, kopi produk) sehingga bundling butuh kepatuhan. LIRC remotes: lisensi database tidak terverifikasi, terakhir update 2014 menurut halaman.

### Cited Findings
- Flipper-IRDB: lisensi CC0-1.0; kontribusi baru otomatis CC0; commit sebelum 2319685 tidak tercakup; ~4.864 commit, ~4,5k bintang, 1,4k fork; ada folder `TVs` dan `Universal_TV_Remotes`; format teks `.ir` (Filetype: IR signals file, Version: 1, `name:` per tombol); struktur Device Type > Brand > Series; nama tombol standar (Power, Vol_up, Ch_next) — [Lucaslhm/Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB) (URL Lucaslevin yang diberikan memberi 404; repo yang berhasil dibuka adalah Lucaslhm)
- irdb (probonopd): notasi ringkas protokol/device/subdevice/function; file `codes/<merk>/<tipe>/<device>,<subdevice>.csv` (contoh `codes/Samsung/TV/7,7.csv`); dapat dikonversi ke raw/Pronto via IrScrutinizer/MakeHex; README menyarankan akses lewat CDN (jsDelivr) saat runtime; 293 commit, 1,4k bintang — [probonopd/irdb](https://github.com/probonopd/irdb)
- Lisensi irdb: boleh disertakan/diakses dari produk komersial/non-komersial dengan syarat: (1) buka issue di irdb sebelum memakai, (2) tampilkan atribusi "Contains/accesses irdb by Simon Peter and contributors, used under permission", (3) sediakan sampai tiga salinan/unit produk gratis ke tim irdb; pelanggaran mencabut izin; tanpa garansi — [LICENSE.md](https://github.com/probonopd/irdb/blob/master/LICENSE.md)
- IRremoteESP8266: LGPL-2.1, rilis 2.9.0, 1.197 commit, aktif (tidak ditandai arsip) — [crankyoldgit/IRremoteESP8266](https://github.com/crankyoldgit/IRremoteESP8266)
- LIRC remotes: proyek SourceForge "lirc remotes"; lisensi database tidak ditemukan eksplisit; LIRC perangkat lunaknya GPL (0.9.1: GPLv2 + MIT); halaman database menyebut update terakhir 2014 — [pencarian](https://sourceforge.net/projects/lirc-remotes/), [lirc-remotes.sourceforge.net](https://lirc-remotes.sourceforge.net/)

### Inferences
- Fakta kode (alamat/perintah) umumnya sulit dilindungi hak cipta, tetapi susunan/kompilasi dan lisensi kontrak (irdb) bisa mengikat; Flipper CC0 menghilangkan risiko. Ini penalaran, bukan nasihat hukum.
- Strategi aman: bundel subset dari Flipper-IRDB (CC0) dalam format sendiri (protokol+alamat+perintah, bukan raw), tambah kontribusi sendiri.

### Gaps
- Jumlah merk/perangkat TV di Flipper-IRDB, irdb, LIRC: tidak terverifikasi (GitHub API diblokir sesi).
- Global Cache, UEI/Logitech Harmony, Broadlink database, Tasmota/ESPHome: tidak diriset; umumnya komersial/proprietary (tidak terverifikasi) sehingga tidak boleh diasumsikan bisa dibundel.

## Android ConsumerIrManager dan HP ber-IR blaster

### Takeaway
API publik sederhana: transmit(carrierHz, pola us on/off) sinkron, pola harus <2 detik. Xiaomi/Redmi/Poco masih menjual model dengan IR blaster di 2026 (sumber agregator).

### Cited Findings
- ConsumerIrManager sejak API 19; butuh fitur `FEATURE_CONSUMER_IR`; `hasIrEmitter()`, `getCarrierFrequencies()` (array CarrierFrequencyRange, null jika error), `transmit(int carrierFrequency, int[] pattern)` sinkron, "Only patterns shorter than 2 seconds will be transmitted", pola = on/off bergantian dalam mikrodetik — [developer.android.com](https://developer.android.com/reference/android/hardware/ConsumerIrManager)
- Poco X8 Pro/Pro Max dan Redmi Note 15 / Note 15 Pro tercantum ber-IR blaster di daftar harga (per 1 Apr 2026); Poco M7 Pro disebut murah ber-IR; sumber agregator/afiliasi, bukan spesifikasi resmi — [Smartprix](https://smartprix.com/mobiles/with-ir_blaster), [91mobiles](https://www.91mobiles.com/list-of-phones/phones-with-ir-blaster), [gadgetspecs.my](https://gadgetspecs.my/best-phones-with-ir-blaster-for-remote-control-di-malaysia-2025/); sumber tidak konsisten (Redmi Note 17, Poco M8 Power tidak terkonfirmasi) dan varian regional bisa tanpa IR

### Inferences
- Izin TRANSMIT_IR perlu di manifest (pengetahuan umum, tidak diverifikasi di halaman yang diambil).
- Apakah HP mendukung pola panjang/frekuensi di luar 36-40 kHz: tergantung perangkat; harus dicek runtime via getCarrierFrequencies.

### Gaps
- Batas jumlah elemen pola dan toleransi timing per vendor: tidak ditemukan.

## Cakupan merk Indonesia/Asia Tenggara di basis data terbuka

### Takeaway
Tidak terverifikasi: akses ke daftar direktori repo gagal. Tidak ada angka atau klaim ketersediaan Polytron, Changhong, Coocaa, Aqua, Sanken, Akari, Denpoo, Coolita, dll.

### Cited Findings
- Struktur direktori mengikuti merk/tipe sehingga dapat dicek dengan `gh api` setelah repo di-attach — [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB), [irdb](https://github.com/probonopd/irdb)

### Gaps
- Seluruh daftar merk; cek manual diperlukan (langkah berikut: `add_repo` lalu list `TVs/` dan `codes/*/TV`).

## Strategi wizard kode, learning, receiver eksternal

### Takeaway
Tidak diriset (anggaran habis); tidak ada sumber.

### Gaps
- Strategi wizard aplikasi lain (uji satu per satu, biner, prioritas): tidak terverifikasi. Pendapat: urutkan kandidat menurut popularitas merk lalu fingerprint protokol; belum didukung sumber.
- IR learning di Android: ConsumerIrManager hanya memancarkan (dari halaman API di atas tidak ada metode menerima), sehingga belajar kode butuh receiver eksternal (mis. modul IR + ESP/Flipper) — inferensi dari API, alternatif tidak diriset.
