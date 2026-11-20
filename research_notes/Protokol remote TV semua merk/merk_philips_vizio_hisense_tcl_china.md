# Protokol kontrol jaringan TV: Philips, Vizio, Hisense, TCL, merek China (Xiaomi, Skyworth/Coocaa, dll.) dan OS pihak ketiga

Catatan: ~15 pemanggilan alat. Hanya klaim yang tertaut sumber dimasukkan; sisanya di Gaps. Status firmware 2024-2026 sebagian besar TIDAK terverifikasi.

## 1. Philips JointSpace (v1/v5/v6, 1925/1926, digest auth, pairing)

### Takeaway
Philips punya API HTTP(S) JointSpace; v6 (Android/Saphi) memakai HTTPS 1926, digest auth, dan pairing PIN. Dokumentasi resmi tidak ditemukan; yang ada hanya komunitas (HA, pylips, philips_android_tv). Port bervariasi per model/firmware.

### Cited Findings
- HA: API v6 butuh autentikasi dengan PIN di layar TV; uji dengan `http://IP:1925/system` atau `https://IP:1926/system`; tabel fitur mencakup API v1, v5, v6 (Android dan Saphi); sebagian TV pra-2011 tidak punya JSON interface di 1925 — [HA philips_js](https://www.home-assistant.io/integrations/philips_js/)
- HA: menyalakan TV via API tidak selalu didukung; mungkin perlu IR blaster atau Wake on LAN; Ambilight gaya non-expert tidak bisa dikontrol; Browse URL tidak didukung di semua versi — [HA philips_js](https://www.home-assistant.io/integrations/philips_js/)
- philips_android_tv: HTTPS port 1926, path `/6/` (bukan `/1/`), semua panggilan wajib digest auth, perlu pairing awal untuk username/password; metode Channel dan Source tidak tersedia; lisensi GPL-2.0 — [suborb/philips_android_tv](https://github.com/suborb/philips_android_tv)
- Pylips: target v6 (referensi JointSpace 6.2), v5 (TV 2015) sebagian besar jalan; pairing Android TV memakai tanda tangan HMAC dengan kunci hardcoded; endpoint contoh `system`, `menuitems/settings/current`, `menuitems/settings/update`; nama tombol mis. Standby, VolumeUp, ChannelStepUp, CursorUp, Digit0, RedColour (56 perintah); lisensi MIT — [eslavnov/pylips](https://github.com/eslavnov/pylips)
- Komunitas Homey: TV Android 2016 ada yang hanya menerima 1925; ada yang hanya 1926 (v6); 403 pada API v2-5 tanpa digest auth; app Homey menambah fallback otomatis HTTP/1925 ↔ HTTPS/1926 agar pulih bila firmware mengubah endpoint — [Homey thread](https://community.homey.app/t/app-pro-philips-tv-jointspace/14064?page=2)
- Pencarian tidak menemukan sumber yang menyatakan firmware menonaktifkan 1926 secara umum — [Homey thread](https://community.homey.app/t/app-pro-philips-tv-testing/14064?page=10)

### Inferences
- Aplikasi pihak ketiga sebaiknya probing kedua port dan versi, bukan mengasumsikan satu port.
- Philips Android/Google TV (TV non-Saphi) juga bisa dikontrol lewat protokol Android TV Remote (lihat bagian 6).

### Gaps
- Dokumentasi resmi Philips/TP Vision untuk JointSpace tidak ditemukan. Nilai HMAC secret persis tidak dicatat (hanya dikonfirmasi ada hardcoded).
- Status firmware 2024-2026 dan Philips di Indonesia/SEA: tidak terverifikasi.

## 2. Vizio SmartCast

### Takeaway
Vizio punya API lokal tak resmi (pairing PIN, token); pustaka pyvizio (MIT) kini maintenance mode, penerusnya vizaio. Walmart membeli Vizio dan akun Walmart dipersyaratkan pada sebagian TV baru; dampak ke API lokal tidak terverifikasi.

### Cited Findings
- pyvizio: perangkat `tv` dan `speaker`; pairing `pair` lalu `pair-finish` dengan PIN di layar + challenge token; speaker memakai PIN 0000 setelah tekan Volume Up; discovery `discover`; lisensi MIT; maintenance mode, merujuk penerus "vizaio"; TV kadang lupa PIN bila mati saat pairing — [vkorn/pyvizio](https://github.com/vkorn/pyvizio)
- HA: host berbentuk `IP:port` (contoh `192.168.1.10:7345`); butuh access token via PIN; Zeroconf discovery; nyalakan TV gagal di Eco Mode (setel Quick Start); tombol angka ditolak model tanpa tuner; butuh IP statis bila Zeroconf mati — [HA vizio](https://www.home-assistant.io/integrations/vizio/)
- Walmart mengakuisisi Vizio ($2,3 miliar); kebijakan privasi Vizio (Maret 2026) menyatakan akun Walmart dibutuhkan untuk fitur smart TV pada sebagian produk VIZIO OS baru — hasil pencarian ringkasan: [Privacy Guides](https://www.privacyguides.org/news/2026/03/27/vizio-tvs-will-now-require-a-walmart-account.md), [Vizio privacy](https://www.vizio.com/en/terms/privacy-policy/combine-VIZIO-OS-data-with-your-walmart-account-data)

### Inferences
- Port 7345 dikonfirmasi lewat contoh HA; 9000 tidak muncul di sumber yang dibaca.

### Gaps
- Port 9000 (HTTP vs HTTPS), header auth (`AUTH`), endpoint spesifik: tidak terverifikasi (repo danielpowell4 404).
- Vizio hampir tidak dijual di Indonesia/SEA (pasar AS); tidak diverifikasi.

## 3. Hisense (VIDAA MQTT, Hisense Google TV/Roku)

### Takeaway
VIDAA dikendalikan lewat broker MQTT internal TV (TLS, port 36669 menurut komunitas) dengan pairing kode 4 digit di sebagian model. Tidak ada dokumentasi resmi; repo hisensetv sudah tidak dirawat.

### Cited Findings
- hisensetv (newAM): README menyatakan tidak lagi dirawat (archived); kontrol lewat broker MQTT TV; sertifikat self-signed (validasi dilewati); sebagian model perlu `--no-ssl`; `--authorize` meminta kode 4 digit di TV, tidak dibutuhkan semua model; tombol back, down, exit, left, menu, power, right, up; get sources/volume; MIT; tidak thread-safe — [newAM/hisensetv](https://github.com/newAM/hisensetv)
- Komunitas HA: broker MQTT di port 36669, TLS, kredensial bersama (hisenseservice / multimqttservice), topik di bawah `/remoteapp/tv/`, contoh KEY_VOLUME_UP, client ID dari app RemoteNOW/VIDAA; satu laporan masalah handshake di firmware baru; satu pemilik U6 bertanya apakah kontrol read-only (tak terjawab) — [HA forum](https://community.home-assistant.io/t/hisense-tv-control/97638/227), [HA forum 2](https://community.home-assistant.io/t/hisense-tv-control/97638/208)
- Plugin Homebridge RemoteNOW: VIDAA U6 (2022) dan U7 (2023) punya AirPlay/HomeKit bawaan — [README](https://cdn.jsdelivr.net/npm/homebridge-hisense-tv-remotenow@4.0.1/README.md)
- Hisense Google TV: lihat bagian 6 (Android TV Remote).
- Roku TV: lihat bagian 5 (ECP).

### Inferences
- Port 36669 konsisten antar sumber komunitas, tetapi bukan fakta resmi.

### Gaps
- Dokumentasi resmi Hisense/VIDAA tidak ditemukan; "mqtt-hisensetv" tidak ditemukan sebagai proyek tersendiri.
- Daftar OS Hisense di Indonesia (VIDAA vs Google TV): hanya sumber umum bahwa Hisense dijual sebagai TV Android/Google TV di panduan belanja ([my-best.id](https://id.my-best.com/categories/6009)); pemetaan per seri tidak terverifikasi. Risiko firmware VIDAA U6/U7: tidak terverifikasi.

## 4. Coolita OS (Coocaa/Skyworth) dan merek China lain

### Takeaway
Coolita OS adalah OS ringan milik Coocaa untuk Asia Tenggara; tidak ada API jaringan terdokumentasi yang ditemukan. Merek China lain mayoritas Android/Google TV.

### Cited Findings
- Coolita OS diluncurkan September 2021, "lite web OS" berbasis Linux kernel, awalnya Asia Tenggara (India, Indonesia, Thailand, Vietnam); TV pertama coocaa S3U 32" (±Rp2 juta di Indonesia); dipakai juga pada Skyworth dan METZ (2021), serta dilaporkan dipakai Skyworth, Coocaa, Transsion, Realme (CES 2024) — [Digital TV Europe](https://digitaltveurope.com/2021/09/02/coocaa-launches-lite-smart-tv-operating-system-for-southeast-asian-market), [Detik](https://inet.detik.com/consumer/d-5705981/coocaa-s3u-hadir-di-indonesia-tv-pintar-rp-2-juta-pakai-coolita-os), [Gizmologi](https://gizmologi.id/review/coocaa-s3u/), [PR Newswire](https://www.prnewswire.com/in/news-releases/coocaa-transforms-the-global-smart-tv-market-with-introduction-of-new-coolita-os-873030215.html)
- Skyworth Indonesia beroperasi sejak 2011 (pabrik eks-Toshiba); lini Android TV, Coolita OS, QLED, Mini LED; coocaa Q66 QLED Google TV — [Detik](https://inet.detik.com/cyberlife/d-8179232/coocaa-bawa-smart-tv-q66-di-indonesia-usung-panel-qled-dan-google-tv)
- Panduan belanja Indonesia: Coolita hanya YouTube dan aplikasi ringan, tanpa Netflix; Polytron, TCL, Xiaomi, Sharp, Hisense umum menjual TV Android/Google TV; TCL A18 Indonesia memakai Google TV — [my-best.id](https://id.my-best.com/139424), [Liputan6](https://www.liputan6.com/tekno/read/4980421/smart-tv-tcl-a18-siap-meluncur-di-indonesia-berapa-harganya)
- Fitur "CC Cast" (proprietary) ada di Coolita; protokolnya tidak dijelaskan; ada app "CooLink" yang kaitannya tidak diverifikasi — pencarian di [Matterhorn](https://matterhorncommunications.com/?p=2437)
- Xiaomi/TCL via HA androidtv_remote: Xiaomi bisa unavailable setelah mati dan tidak bisa dinyalakan; TCL bisa unavailable setelah mati kecuali layanan Screenless aktif — [HA androidtv_remote](https://www.home-assistant.io/integrations/androidtv_remote/)

### Inferences
- Karena tidak ada API publik ditemukan, Coolita (dan kemungkinan Skyworth/Coocaa non-Android, Changhong, Haier, Konka, Aqua/Sanken) berisiko hanya IR/BT atau app proprietari. Ini perkiraan, bukan fakta.

### Gaps
- Protokol Coolita, TCL Android lama, Mi Remote, Changhong, Haier, Konka, Polytron, Sanken/Aqua/Toshiba-Indonesia, Realme, OnePlus, Panasonic Android: tidak diteliti hingga tuntas / tidak ada sumber ditemukan.
- Titan OS: ada di daftar platform Wikipedia (Titan Operating System, S.L.); tidak ada konfirmasi penjualan di Indonesia ([daftar](https://wiki.riteme.site/wiki/List_of_notable_Smart_TV_platforms_and_middleware_software)). Whale OS, Tizen, webOS, Fire TV: tidak diteliti.
- Pemetaan Sharp/Panasonic/LG/Samsung/Sony di Indonesia: tidak diverifikasi (di luar cakupan sumber).

## 5. Roku OS (TCL Roku TV, Hisense Roku) — ECP

### Takeaway
ECP adalah API REST terbuka resmi di port 8060 tanpa autentikasi; sejak Roku OS 14.1 pengaturan "Control by mobile apps" harus diaktifkan.

### Cited Findings
- ECP HTTP port 8060; `POST /keypress/<KEY>` (Home, Rev, Fwd, Play, Select, arah, Back, InstantReplay, Info, Backspace, Enter, `Lit_x`; TV: VolumeUp, InputHDMI1 dll.); perintah search dihapus di Roku OS 12.0; keydown/keyup ada — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md)
- Discovery SSDP: M-SEARCH ke 239.255.255.250:1900, `ST: roku:ecp`; jawaban berisi `Location` dan `USN` (serial) — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md)
- Mulai Roku OS 14.1: Settings > System > Advanced system settings > Control by mobile apps harus "Enabled" — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md)
- Dokumen tidak menjelaskan autentikasi ECP — sama.
- python-roku: URL GitHub yang dicoba 404; lisensi tidak terverifikasi.

### Gaps
- Apakah TCL Roku TV dijual di Indonesia: tidak terverifikasi (TCL Indonesia tampak Google TV).

## 6. Android TV / Google TV (Philips, TCL, Hisense Google TV, Xiaomi, Polytron, Sharp dll.)

### Takeaway
Untuk TV Android/Google TV, Android TV Remote Service dipakai pustaka HA; pairing kode di layar. Ini kandidat protokol utama untuk sebagian besar merek China di Indonesia.

### Cited Findings
- Butuh Android TV Remote Service (pra-instal di sebagian besar; Fire TV tidak punya); perintah hanya yang jalan di app Google TV/Google Home; peluncuran app via ID sering gagal, deep link disarankan; sebagian perangkat putus tiap 15 detik; keyboard IME pabrikan bisa konflik — [HA androidtv_remote](https://www.home-assistant.io/integrations/androidtv_remote/)

### Gaps
- Port 6466/6467 dan detail pairing TIDAK tertulis di halaman HA yang dibaca; tidak terverifikasi di sini. Lisensi pustaka (androidtvremote2): tidak diperiksa.

## 7. Merek yang hanya IR/Bluetooth

### Takeaway
Tidak terverifikasi untuk merek mana pun. Tidak ada sumber yang ditemukan menyatakan suatu merek tanpa API jaringan sama sekali.

### Gaps
- Kandidat (Coolita dan merek lokal tanpa Android) hanya perkiraan; perlu riset lanjutan.

## 8. Status 2024-2026 dan risiko firmware

### Cited Findings
- hisensetv archived; pyvizio maintenance mode (penerus vizaio); Roku menambah toggle "Control by mobile apps" di OS 14.1 dan menghapus search di OS 12.0; Philips: port bisa bergeser antar firmware (app Homey menambah fallback); Vizio: akun Walmart (Maret 2026). Sumber di atas.

### Gaps
- Bukti insiden firmware yang memutus kendali pihak ketiga Hisense VIDAA/Xiaomi/TCL pada 2024-2026: tidak ditemukan/tidak terverifikasi.
