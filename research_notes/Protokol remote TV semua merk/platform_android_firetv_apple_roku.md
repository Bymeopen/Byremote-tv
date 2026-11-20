# Protokol kontrol jaringan: Android TV/Google TV, Fire TV, Apple TV, Roku (untuk Byremote TV)

Status per 2026-11-20. Label: [V] = terverifikasi dari sumber primer yang dibaca; [K] = komunitas/rekayasa balik; [TV] = tidak terverifikasi.

## Android TV / Google TV Remote Protocol v2 (dan merk turunan: Xiaomi, Sony, TCL, Hisense, Philips, Sharp, Polytron)

### Takeaway
Port yang benar: pairing = TCP 6467, remote/perintah = TCP 6466 (kebalikan dari asumsi di brief; premis "6466 pairing, 6467 remote" salah). Protokol = TLS dengan sertifikat klien self-signed + protobuf; pairing dengan kode 6 karakter hex. Pustaka referensi Apache-2.0/MIT, tanpa dokumentasi resmi Google untuk v2 (hanya sumber Java pairing "Polo" resmi). Port 6465 untuk wake: tidak terverifikasi.

### Cited Findings
- Default pustaka: `api_port=6466` (perintah), `pair_port=6467` (pairing), `enable_ime=True` — [androidtv_remote.py, androidtvremote2](https://github.com/tronikos/androidtvremote2/blob/main/src/androidtvremote2/androidtv_remote.py) [V, dibaca langsung dari kode]
- Pairing 6467, perintah 6466 juga dinyatakan di wiki rekayasa balik dan README louis49 (pairing_port 6467, remote_port 6466) — [Aymkdn wiki v2](https://github.com/Aymkdn/assistant-freebox-cloud/wiki/Google-TV-(aka-Android-TV)-Remote-Control-(v2)); [louis49/androidtv-remote](https://github.com/louis49/androidtv-remote) [K]
- Alur pairing [K]: buat sertifikat RSA self-signed (CN atvremote, ~10 tahun) -> TLS ke 6467 tanpa verifikasi peer -> pesan Pairing (protokol v2) -> Option (hex, role input) -> Configuration -> TV menampilkan kode 6 karakter -> klien kirim secret = SHA-256 atas modulus+eksponen klien, modulus+eksponen server, dan 4 karakter terakhir kode (didekode hex); TV membalas secret-nya untuk verifikasi — [Aymkdn wiki](https://github.com/Aymkdn/assistant-freebox-cloud/wiki/Google-TV-(aka-Android-TV)-Remote-Control-(v2)). Kode pairing.py mengambil modulus/eksponen sertifikat klien dan server dari TLS (`getpeercert`) dan memakai hashlib — [pairing.py](https://sources.debian.org/data/main/p/python-androidtvremote2/0.1.1-2/src/androidtvremote2/pairing.py) [V]
- Pesan protobuf dibungkus `OuterMessage` (polo.proto) untuk pairing; remote memakai remotemessage.proto — [README androidtvremote2](https://github.com/tronikos/androidtvremote2) [V]
- Sesi remote: TV kirim info perangkat, klien balas konfigurasi fitur; ping server dibalas klien, tiga ping tak terjawab = koneksi ditutup; key inject = dua pesan (press/release, KeyEvent Android); channel up/down satu pesan — [Aymkdn wiki](https://github.com/Aymkdn/assistant-freebox-cloud/wiki/Google-TV-(aka-Android-TV)-Remote-Control-(v2)) [K]
- Fitur: kirim tombol (daftar TvKeys.txt), deep link URL ke aplikasi, suara sebagai PCM 16-bit mono 8 kHz; tidak perlu ADB/developer mode; butuh "Android TV Remote Service" (praterpasang di kebanyakan perangkat) — [README](https://github.com/tronikos/androidtvremote2) [V]
- Fitur diverifikasi saat konfigurasi: pustaka memeriksa Feature.KEY dan Feature.APP_LINK dari TV dan mencatat error jika tidak didukung — [remote.py](https://github.com/tronikos/androidtvremote2/blob/main/src/androidtvremote2/remote.py) [V]
- Teks/IME: lewat pesan IME batch edit (insert); di Home Assistant perintah `text:` mengirim ke field fokus, perlu "Enable IME"; matikan jika TV menampilkan "Use keyboard on mobile device screen"; bentrok dengan beberapa keyboard TV (saran: Gboard) — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- App launch: deep link paling andal (`https://www.youtube.com`, `netflix://`, `plex://`); Netflix judul spesifik perlu `?source=30`; launch via application ID sering gagal akibat perubahan Play Store — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- Batasan: perintah tidak bekerja di Netflix (juga dari app Google TV/Home); beberapa tombol (GUIDE/MENU) tidak berefek; status playback tidak dilaporkan; sebagian perangkat putus tiap ~15 dtk (reboot TV setelah setup biasanya memperbaiki) — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- Power-on/wake: Xiaomi menjadi tak tersedia setelah dimatikan dan tak bisa dinyalakan lewat integrasi ini; TCL perlu "Screenless service" (Settings > System > Power and energy); Nvidia Shield mungkin perlu opsi simplified wake dimatikan; Fire TV tidak punya layanan ini dan sideload tidak berhasil — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- Pairing macet: force-stop lalu clear storage "Android TV Remote Service" di TV (Settings > Apps > Show system apps) — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- Penemuan mDNS: manifest Home Assistant memakai `_androidtvremote2._tcp.local.` — [manifest.json HA core](https://github.com/home-assistant/core/blob/dev/homeassistant/components/androidtv_remote/manifest.json) [V]. Daftar TP-Link menyebut `_androidtvremote._tcp.local` tanpa "2" (kemungkinan nama lama) — [TP-Link KB](https://community.tp-link.com/en/business/forum/topic/632856) [TV]
- Sebab mDNS gagal (anekdot): jaringan Docker, AP/switch memblokir multicast atau IGMP snooping; periksa via Zeroconf Browser; fallback IP manual — [MikroTik forum](https://forum.mikrotik.com/t/android-tv-remote-problems/152799); [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [K]
- Lisensi: androidtvremote2 Apache-2.0 [V, halaman repo]; versi 0.3.3 diunggah ke PyPI 2026-11-08 dan dipakai HA (kualitas "platinum") — [PyPI](https://pypi.org/project/androidtvremote2), [manifest](https://github.com/home-assistant/core/blob/dev/homeassistant/components/androidtv_remote/manifest.json) [V]. louis49/androidtv-remote: MIT (Copyright 2021 louis49) [V].
- Sumber resmi pairing: implementasi Java Google "google-tv-pairing-protocol" di AOSP — [android.googlesource.com](https://android.googlesource.com/platform/external/google-tv-pairing-protocol/+/refs/heads/master) (dirujuk README androidtvremote2) [V sebagai rujukan; isi tidak dibaca]

### Inferences
- Aplikasi Byremote perlu menyimpan sertifikat klien per TV (identitas pairing) dan menangani "clear storage" di TV yang membatalkan pairing.
- Karena fitur TV bervariasi (Netflix, Xiaomi wake), UI perlu fallback/pesan jujur per merk; merk di brief (Sony, Hisense, Philips, Sharp, Polytron) tidak punya sumber primer spesifik di sini.
- Wake: kombinasi WoL/tombol wake tidak terdukung oleh bukti di sini; HA mendokumentasikan wake tidak tersedia pada Xiaomi.

### Gaps
- Port 6465 untuk wake: tidak ditemukan di sumber apa pun yang dibaca. [TV]
- Perubahan di Android 12-15 / Google TV Streamer terhadap protokol v2: tidak ditemukan bukti. [TV]
- Dokumentasi resmi Google untuk protokol v2 (selain Polo Java): tidak ada yang ditemukan; protokol v1 lama tidak diteliti.
- Detail per merk (Sony/Hisense/Philips/Sharp/Polytron) selain catatan HA untuk Xiaomi/TCL/Shield: tidak diteliti.
- Risiko ToS/hukum Google: tidak ada pernyataan resmi ditemukan; status rekayasa balik, tak berdokumen.

## Fire TV

### Takeaway
Jalur terdokumentasi resmi hanya ADB over network (port 5555-5585, perlu ADB Debugging + prompt otorisasi). Ada jalur PIN tanpa ADB yang dipakai app pihak ketiga (Firehose Remote) tetapi port/protokolnya tidak terverifikasi; tidak ada dokumen Amazon untuk API remote itu.

### Cited Findings
- ADB: aktifkan ADB Debugging dan Apps from Unknown Sources di Developer Options; `adb connect <ip>:<port>`, port boleh 5555-5585 (contoh 5555); prompt "Allow USB debugging?" saat koneksi pertama; dokumen tidak membahas API remote — [Amazon: Connect ADB](https://developer.amazon.com/docs/fire-tv/connecting-adb-to-device.html) [V]
- Fire TV tidak punya Android TV Remote Service; integrasi androidtv_remote tidak bisa dipakai — [HA docs](https://www.home-assistant.io/integrations/androidtv_remote/) [V]
- Firehose Remote (MIT, v0.1.3, ditambahkan 2026-10-27): kontrol langsung via LAN tanpa ADB, pairing dengan PIN di TV, D-pad/media/volume/Sleep, membangunkan TV idle sebelum mencoba ulang; TV memakai sertifikat self-signed dan app mematikan verifikasi sertifikat — [F-Droid](https://f-droid.org/packages/io.github.austriancanvassociety.firehoseremote/) [K]. Sumber: https://github.com/AustrianCanvasSociety/firehose-remote (tidak dibaca)
- Fire TV idle berhenti menjawab API kontrol meski terlihat di jaringan; menyalakan lalu coba ulang — hasil pencarian komunitas ([rs.ltd](https://rs.ltd/tv/connect/firetv/)) [K, sumber komersial]

### Inferences
- Opsi paling aman untuk Byremote: ADB over network (dokumen resmi) sebagai mode lanjutan; jalur PIN perlu rekayasa balik dari sumber Firehose (MIT) sebelum diandalkan.

### Gaps
- Port 8009/8080 untuk Fire TV: tidak terverifikasi (tidak ada sumber). [TV]
- Alexa/Amazon cloud API untuk kontrol Fire TV: tidak diteliti.
- Lisensi/ToS Amazon untuk app remote pihak ketiga: tidak ditemukan.

## Apple TV

### Takeaway
Tidak ada API resmi. pyatv (MIT) merekayasa balik Companion (Apple TV 4/4K+, PIN HAP), MRP (tvOS <=14), AirPlay, DMAP, RAOP. Untuk Android: tidak ada pustaka Android siap pakai yang diverifikasi; harus porting protokol (OPACK, HAP) — berat dan "tahap awal".

### Cited Findings
- Protokol per perangkat: Companion untuk Apple TV 4 dan lebih baru; MRP untuk tvOS 14 ke bawah; DMAP Apple TV 2/3; AirPlay/RAOP — [pyatv supported features](https://pyatv.dev/documentation/supported_features/) [V]
- Companion: pairing PIN, daftar/launch app, power on/off, tombol, gestur sentuh; "early-stage development" — [pyatv](https://pyatv.dev/documentation/supported_features/) [V]
- Disarankan setup Companion dan MRP bersama karena power MRP lemah — [pyatv](https://pyatv.dev/documentation/supported_features/) [V]
- mDNS: MRP `_mediaremotetv._tcp.local.` (port sekitar 49152, dinamis); Companion `_companion-link._tcp.local.`; DMAP HTTP 3689 — [pyatv protocols](https://raw.githubusercontent.com/postlund/pyatv/master/docs/documentation/protocols.md) [K]
- Companion: frame 1 byte tipe + 3 byte panjang, payload OPACK; pair-setup HAP M1-M6, pair-verify M1-M4, enkripsi ChaCha20-Poly1305; pesan `_launchApp`, `_hidC`, `_hidT`; protokol dinyatakan hanya sebagian dipahami — [pyatv protocols](https://raw.githubusercontent.com/postlund/pyatv/master/docs/documentation/protocols.md) [K]
- pyatv: lisensi MIT; mendukung "tvOS 15 and later" per README — [GitHub pyatv](https://github.com/postlund/pyatv) [V]

### Inferences
- Kelayakan Android: mungkin tetapi biaya implementasi tinggi (OPACK + HAP + crypto); lebih realistis memakai pyatv sebagai referensi, bukan dependensi langsung (Python).

### Gaps
- Kompatibilitas tvOS 18/26 (2025-2026): tidak terverifikasi.
- Port Companion: tidak diberikan dokumen (dinamis via mDNS). [TV]
- Pustaka Android/Kotlin untuk Companion: tidak ditemukan.

## Roku (ECP)

### Takeaway
ECP = HTTP port 8060, penemuan SSDP, matang dan terdokumentasi, tetapi dokumen resmi Roku menyatakan ECP tidak boleh dikirim dari platform pihak ketiga (mis. aplikasi mobile) dan sejak Roku OS 14.1 ada setelan "Control by mobile apps" yang membatasi. Status hukum/kebijakan: area abu-abu.

### Cited Findings
- Port 8060; SSDP M-SEARCH ke 239.255.255.250:1900 dengan `ST: roku:ecp`; header Location = base URL ECP — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md) [V]
- Perintah: keypress/keydown/keyup (POST tanpa body), launch/[id] dengan contentID & MediaType, query/device-info, query/media-player, query/app-state/<id>, input; `search` dihapus di Roku OS 12.0 — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md) [V]
- Teks: hanya saat keyboard layar aktif; `Lit_<char>` (UTF-8 di-URL-encode), Enter/Backspace/Search — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md) [V]
- Roku TV: PowerOff, VolumeUp/Down/Mute, ChannelUp/Down, InputHDMI1; Roku OS 15.0 menambah `supports-tv-power-control` dan `supports-audio-volume-control` di device-info; query/audio-device (OS 15.3+). Dokumen tidak menjelaskan power-on atau WoL — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md) [V]
- Sejak OS 14.1 "Control by mobile apps" harus "Enabled" untuk keypress/keydown/keyup dan beberapa query — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md) [V]
- Kutipan resmi: "ECP commands may not be sent from 3rd-party platforms (for example, mobile applications)" — [Roku ECP docs](https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md); dibahas di [forum dev Roku](https://forum.developer.roku.com/t/is-the-ecp-being-discontinued-completely/10972) (balasan komunitas: ECP tidak akan hilang dalam waktu dekat; tafsir tidak resmi) [V untuk kutipan; tafsir K]
- Opsi Network access (laporan komunitas, bukan dokumen resmi): Default membatasi ke alamat privat; Permissive menerima koneksi lebih luas; dalam Limited, keypress ditolak sementara launch bisa; 403 sering karena IP bukan privat/subnet beda/header Host — [Roku community](https://community.roku.com/discussions/tv-and-players/no-more-ecp-or-how-to-loses-customers-in-a-single-update/1033350); [Roku community 403](https://forum.developer.roku.com/t/ecp-returning-403-forbidden-from-aws-requests/10853) [K]
- python-roku: BSD-3-Clause, SSDP discovery, ECP 8060, keydown/keyup, launch, teks via literal() — [python-roku](https://github.com/jcarbaugh/python-roku) [V]

### Inferences
- Byremote harus menampilkan petunjuk "aktifkan Control by mobile apps / Network access" dan menangani 403/401 secara eksplisit.
- Risiko ToS: kalimat dokumen resmi bisa dibaca melarang app pihak ketiga; praktik pasar luas (banyak app) tetapi legalitas tidak terverifikasi — butuh pertimbangan hukum.

### Gaps
- Artikel dukungan resmi Roku tentang opsi Default/Permissive/Limited/Enabled: tidak ditemukan; hanya forum. [TV]
- Power-on Roku (WoL / ECP) : tidak ada dokumen resmi.
- Alasan 401 pada keypress (thread Juli 2025): isi tidak dibaca.

## Ringkasan kematangan, risiko, lisensi

- Android TV v2: matang (HA platinum, rilis 2026-11); rekayasa balik; Apache-2.0 / MIT; dokumentasi Google v2 tidak ada.
- Fire TV: ADB resmi; jalur PIN baru dan tidak berdokumen (MIT).
- Apple TV: rekayasa balik, "early-stage" untuk Companion; MIT.
- Roku: dokumentasi resmi tersedia, namun ada klausul larangan pihak ketiga; BSD-3 (python-roku).
- Merk TV (Xiaomi, Sony, TCL, Hisense, Philips, Sharp, Polytron): tidak diriset per merk kecuali catatan HA di atas; Roku TV/TCL Roku mengikuti ECP, TCL Google TV mengikuti Android TV Remote. Tidak ada klaim lain yang bisa diverifikasi.
