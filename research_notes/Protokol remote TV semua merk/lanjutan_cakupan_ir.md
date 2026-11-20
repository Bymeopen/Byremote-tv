# Lanjutan cakupan basis data kode IR TV (status 2026-11-20)

Legenda: [V] terverifikasi dari halaman/berkas primer yang diambil sesi ini; [K] kesimpulan saya dari [V]; [TV] tidak terverifikasi. Catatan: alat fetch meringkas halaman lewat model kecil, jadi daftar yang dikutip adalah keluaran ringkasan, bukan salinan mentah. Tidak ada kode heksa selain kutipan berkas contoh. Riset ini tidak mengulang ir_database_dan_protokol.md.

## 1. Cakupan merk TV di Flipper-IRDB (CC0)

### Takeaway
Halaman TVs/ hanya menampilkan 100 folder pertama (urut abjad, sampai "Telecontrole"), terpotong oleh "View all files"; jumlah total merk TIDAK diketahui [TV]. Dari 100 yang terlihat, Samsung, LG, Sony, Panasonic, Sharp, TCL, Hisense, Philips, Haier, Hitachi, Sanyo, Insignia, Roku ada [V]; merk Indonesia/China (Polytron, Changhong, Coocaa, Aqua, Sanken, Akari, Denpoo, Skyworth, Konka, Coolita) tidak ada di rentang yang terlihat [V/K]. Toshiba, Vizio, Xiaomi tidak bisa dinilai (setelah "Telecontrole").

### Cited Findings
- [V] 100 folder merk terlihat di TVs/ (terpotong): AWA, Akai, Amazon, AmazonBasics, Android, Apex, BBK, BGH, Baird, Bauhn, Blaupunkt, Blitzwolf, Bolva, Bose, Boulanger, Brandt, Bush, CCE, Cadillac, ContinentalEdison, Cranker, Crown, DYON, Daewoo, Denver, Devant, Digihome, Dual, Dynex, EdenWood, Element, Elements, Elitelux, Emerson, Enseo, Erisson, EssentielB, FINLUX, Fetch, Ffalcon, Funai, Furrion, GPX, GVA, Gigabyte, Gogen, Grandin, Grundig, GuestTek, Haier, Hisense, Hitachi, Hotels, Insignia, JVC, Kendo, Kogan, Kraft, LG, LodgeNet, Loewe, Magnavox, Manta, Matsui, Medion, Mivar, NEC, Neo, Nevir, Oky, Onn, PDi, Panasonic, Philips, Pioneer, Platinum, PrismPlus, RCA, Roku, SEG, Samsung, Sankey, Sanyo, Sceptre, Seiki, Sencor, Sharp, Silver, SkyVue, Soniq, Sony, Strong, Sunbrite, Supra, Sweex, Symphonic, Syntax-Brillian, TCL, Technika, Telecontrole — [TVs/](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs)
- [V] TVs/Polytron memberi HTTP 404 (folder tidak ada) — [TVs/Polytron](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Polytron)
- [V] Jumlah berkas .ir per merk (halaman bisa terpotong "View all files", jadi angka = minimum yang terlihat): Samsung 57; LG 37; Sony 26; Panasonic 21; Hisense 14; TCL 12; Sharp 10 — [Samsung](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Samsung), [LG](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/LG), [Sony](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Sony), [Panasonic](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Panasonic), [Hisense](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Hisense), [TCL](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/TCL), [Sharp](https://github.com/Lucaslhm/Flipper-IRDB/tree/main/TVs/Sharp)
- [V] Nama berkas Samsung mencakup kode remote generik (mis. Samsung_BN59-01315B.ir, Samsung_AA59-00602A.ir, Samsung_TV_Full.ir) dan model; TCL ada beberapa varian Roku TV (TCL_Roku_TV.ir) — halaman di atas.

### Inferences
- [K] Merk yang absen dari rentang A-Te: Polytron (404 dan tak ada di antara Platinum dan PrismPlus), Changhong, Coocaa, Aqua, Sanken, Akari, Denpoo, Skyworth, Konka, Coolita. Caveat: bila pengurutan peka huruf besar/kecil, folder berawalan huruf kecil bisa berada di luar 100 teratas; tidak diverifikasi.
- [K] Implikasi: untuk pasar Indonesia, Polytron/Changhong/Coocaa/Sanken/Akari/Denpoo/Aqua kemungkinan harus dicakup lewat fallback protokol umum (NEC/NECext, pola raw dari kontribusi sendiri) atau "Universal_TV_Remotes"; belum dibuktikan kode apa yang mereka pakai.

### Gaps
- Total jumlah merk di TVs/ dan status Toshiba, Vizio, Xiaomi, dan semua merk setelah "Telecontrole": [TV] (halaman terpotong; API 403; tidak ada halaman 2 yang bisa diambil).
- Jumlah berkas pasti untuk Philips, Haier, Hitachi, Sanyo, Insignia, Roku: tidak diambil (batas ~15 panggilan terlampaui).

## 2. irdb (probonopd) dan format CSV

### Takeaway
Halaman codes/ juga terpotong di 100 folder merk (A hingga "COSMEL..."), jadi jumlah merk total dan jumlah di codes/*/TV tidak diketahui; protokol dominan tidak sempat dihitung.

### Cited Findings
- [V] 100 folder pertama codes/ bersifat urut abjad dan memuat banyak non-TV (audio, set-top); terlihat dari 2wire sampai COSMEL — [probonopd/irdb codes](https://github.com/probonopd/irdb/tree/master/codes)
- [V, dari riset sebelumnya] pola path `codes/<merk>/<tipe>/<device>,<subdevice>.csv`, contoh `codes/Samsung/TV/7,7.csv` — [probonopd/irdb](https://github.com/probonopd/irdb)

### Gaps
- Jumlah merk TV, protokol dominan, isi kolom CSV (header file): [TV], tidak sempat mengambil berkas CSV contoh.

## 3. Protokol per merk dari berkas contoh Flipper (satu per merk)

### Takeaway
Samsung = Samsung32, LG = NEC, Sony = SIRC, Panasonic = Kaseikyo (+ sebagian raw), TCL (contoh ini) = RCA, Hisense (contoh ini) = NECext, Sharp (contoh ini) = raw 38 kHz. Satu berkas per merk bukan bukti protokol dominan merk.

### Cited Findings
- [V] Samsung (Samsung_BN59-01315B.ir): `protocol: Samsung32`, `address: 07 00 00 00`, `command: E6 00 00 00` (Power) — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/Samsung/Samsung_BN59-01315B.ir)
- [V] LG (LG_32LN5406.ir): `protocol: NEC`, `address: 04 00 00 00`, `command: 08 00 00 00` — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/LG/LG_32LN5406.ir)
- [V] Sony (Sony_KD-55X80CK.ir): `protocol: SIRC`, `address: 01 00 00 00`, `command: 15 00 00 00` — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/Sony/Sony_KD-55X80CK.ir)
- [V] Panasonic (Panasonic_N2QAYB000926.ir): `protocol: Kaseikyo`, `address: 80 02 20 00`, `command: D0 03 00 00`; tombol lain di berkas sama berupa raw 38000 Hz duty 0,33 — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/Panasonic/Panasonic_N2QAYB000926.ir)
- [V] TCL (TCL_43S446.ir): `protocol: RCA`, `address: 0F 00 00 00`, `command: 54 00 00 00` — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/TCL/TCL_43S446.ir)
- [V] Hisense (Hisense_EN3AH39H.ir): `protocol: NECext`, `address: 00 BF 00 00`, `command: 0D F2 00 00` (tombol bernama "Powa") — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/Hisense/Hisense_EN3AH39H.ir)
- [V] Sharp (Sharp_LC-42LB261U.ir): `type: raw`, `frequency: 38000`, `duty_cycle: 0.330000`, data diawali `278 1811 277 788 246 794 250 764 ...` (tidak ada nama protokol; pola mirip pola Sharp: mark ~260-280, space ~780/1800 us) — [raw](https://raw.githubusercontent.com/Lucaslhm/Flipper-IRDB/main/TVs/Sharp/Sharp_LC-42LB261U.ir)
- Polytron: tidak ada contoh (folder tidak ada).

### Inferences
- [K] Kecocokan nilai ~260/780/1820 us di data Sharp dengan konstanta IRremoteESP8266 Sharp (260/780/1820) mendukung bahwa itu protokol Sharp, tetapi itu perbandingan pola, bukan label sumber.
- [K] TCL memakai RCA pada satu berkas; TCL Roku TV lain bisa NEC (Roku) — tidak diverifikasi.

### Gaps
- Philips, Toshiba, Xiaomi dan lainnya: tidak diambil contoh.

## 4. Format .ir Flipper dan konversi ke pola mikrodetik

### Takeaway
Berkas teks: header `Filetype: IR signals file`, `Version: 1`, blok tombol dipisah `#`. Parsed = protocol + address + command (hex, 4 byte, little-endian bila dilihat dari contoh); raw = frequency, duty_cycle, data (mikrodetik, maks 1024 nilai). Konversi ke ConsumerIrManager: raw dipakai langsung; parsed harus melalui encoder per protokol.

### Cited Findings
- [V] Field: name, type (parsed/raw), protocol, address, command (hex, 4 byte), frequency (Hz, biasanya 38000), duty_cycle (biasanya 0,33), data (timing mikrodetik antar perubahan level, maks 1024). Protokol parsed yang didukung: NEC, NECext, NEC42, NEC42ext, Samsung32, RC6, RC5, RC5X, SIRC, SIRC15, SIRC20, Kaseikyo, RCA — [Flipper docs](https://developer.flipper.net/flipperzero/doxygen/infrared_file_format.html) (dokumen tidak menyatakan urutan byte)
- [V] Android: `transmit(carrierHz, int[] pattern)`, pola on/off bergantian dalam mikrodetik, mulai dengan "on" (mark) — [ConsumerIrManager](https://developer.android.com/reference/android/hardware/ConsumerIrManager) (sebagian dari riset sebelumnya; "mulai dengan mark" adalah kebiasaan umum, [TV] untuk dokumen)

### Inferences
- [K] Raw: data Flipper bergantian mark, space, ... mulai mark, jadi `IntArray` dapat langsung diteruskan, carrier = frequency; pastikan jumlah elemen genap/berakhir dengan mark, total <2 s.
- [K] Parsed: little-endian dari contoh (`07 00 00 00` = alamat 0x07; Samsung32 alamat 0x07/perintah 0xE6; LG NEC 0x04/0x08; SIRC 0x01/0x15). Samsung32/NEC: kirim LSB dulu alamat, ~alamat, perintah, ~perintah. NECext Hisense `00 BF` kemungkinan alamat 16 bit 0xBF00 (urutan byte [TV]). Kaseikyo: address/command 4 byte dengan makna bit tidak terdokumentasi di sumber yang diambil [TV].

### Gaps
- Definisi pasti pemetaan byte address/command Flipper untuk NECext, Kaseikyo, RCA (perlu membaca firmware lib/infrared/encoder_decoder); tidak diambil.

## 5. Parameter protokol (IRremoteESP8266 src/)

### Takeaway
Samsung32, Kaseikyo (timing), Sharp, JVC kini terverifikasi dari sumber kode; RC5/RC6 sudah ada di catatan sebelumnya (SB-Projects), tidak diulang. Frekuensi Kaseikyo tidak terlihat di berkas yang diambil.

### Cited Findings
- [V] Samsung32: tick 560 us; header 4480 mark + 4480 space; bit mark 560; one space 1680; zero space 560; footer mark 560; 38 kHz, duty 33%; MSB first pada nilai yang sudah di-reverse oleh encoder; encoder: alamat 8 bit (bit dibalik), perintah 8 bit, dikirim sebagai alamat, alamat (ulang), perintah, ~perintah; min gap 26880 us; min panjang pesan 108080 us — [ir_Samsung.cpp](https://raw.githubusercontent.com/crankyoldgit/IRremoteESP8266/master/src/ir_Samsung.cpp). Catatan: ringkasan mengatakan encoder "mengirim perintah diikuti inversnya, lalu mengulang alamat kustom"; urutan akhir 4 byte (addr, addr, cmd, ~cmd) pada Samsung32 standar - detail perlu dicek langsung [TV].
- [V] Samsung36: header 4515/4438, bit mark 512, one 1468, zero 490, 38 kHz, dua blok dengan gap — sama file di atas.
- [V] Panasonic/Kaseikyo: header 3456 mark + 1728 space; bit mark 432; one space 1296; zero space 432; min gap 74736 us; kode produsen 16 bit sebagai parameter (contoh 0x4004 = Panasonic) — [ir_Panasonic.cpp](https://raw.githubusercontent.com/crankyoldgit/IRremoteESP8266/master/src/ir_Panasonic.cpp). Frekuensi (kPanasonicFreq) tidak ada di berkas .cpp yang diambil [TV] (umumnya 36-37 kHz; tidak terverifikasi).
- [V] Sharp: tanpa header; bit mark 260; one space 1820; zero space 780; gap 43602 us; 38 kHz, duty 33%; 15 bit = address 5 + command 8 + expansion 1 + check 1; frame dikirim dua kali, salinan kedua dengan semua bit selain 5 bit alamat di-invers (XOR kSharpToggleMask); spesifikasi LSB-first tetapi library mempertahankan MSB-first lama — [ir_Sharp.cpp](https://raw.githubusercontent.com/crankyoldgit/IRremoteESP8266/master/src/ir_Sharp.cpp)
- [V] JVC: header 8400 mark + 4200 space; bit mark 525; one space 1725; zero space 525; 38 kHz, duty 33%; periode ulang 60000 us (start ke start); header hanya pada frame pertama, data+footer diulang tanpa header; 16 bit — [ir_JVC.cpp](https://raw.githubusercontent.com/crankyoldgit/IRremoteESP8266/master/src/ir_JVC.cpp)

### Inferences
- [K] Nilai Samsung32 primer (kode) cocok dengan catatan sekunder sebelumnya (4480/560/1680), jadi status naik ke [V].
- [K] Alamat 5 bit Sharp + salinan kedua ber-XOR berarti encoder harus mengirim 2 frame berurutan per penekanan.

### Gaps
- Frekuensi Kaseikyo dan struktur 48 bit (16 produsen + 4 paritas + ... ) tidak terverifikasi; RC5/RC6 tidak diperbarui.
