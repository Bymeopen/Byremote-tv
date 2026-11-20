# Protokol kontrol jaringan TV Samsung, LG, Sony, Panasonic, Sharp, Toshiba (untuk Byremote TV)

Catatan: tanggal riset 2026-11-20. Banyak halaman primer (Samsung/LG developer) tidak berhasil diambil; item tanpa sumber ditulis di Gaps / "tidak terverifikasi".

## Samsung (Tizen, Orsay, legacy)

### Takeaway
Tizen 2016+ dikendalikan lewat WebSocket remote (library samsungtvws, LGPL-3.0) dengan prompt izin di TV; H/J-series memakai protokol terenkripsi dengan PIN; pra-2014 (C/D/E/F) memakai protokol legacy port 55000. Port 8001/8002 dan format URL TIDAK terkonfirmasi dari README yang diambil; hanya ada laporan forum.

### Cited Findings
- samsungtvws mendukung Tizen 2016+, Orsay H-series (2014) dan sebagian J (2015) lewat API v1 terenkripsi, serta C/D/E/F lewat protokol legacy port 55000; lisensi LGPL-3.0 — [samsung-tv-ws-api](https://github.com/xchwarze/samsung-tv-ws-api)
- Koneksi pertama menampilkan prompt izin di TV; ditolak/dibatalkan memunculkan UnauthorizedError — [samsung-tv-ws-api](https://github.com/xchwarze/samsung-tv-ws-api)
- Contoh tombol: KEY_VOLUP; CLI mendukung wol dan app-run <app id> (daftar tombol di COMMANDS.md, aplikasi di APPLICATIONS.md) — [samsung-tv-ws-api](https://github.com/xchwarze/samsung-tv-ws-api)
- TV tidak menerima WebSocket lintas subnet/VLAN — [samsung-tv-ws-api](https://github.com/xchwarze/samsung-tv-ws-api); [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- TV baru bisa meminta izin tiap koneksi; solusi: Device connection manager > Access notification > "First time only", bersihkan entri lama di Device list — [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- PIN hanya perlu untuk sebagian seri H dan J (protokol terenkripsi); lainnya cukup menerima popup — [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- Power-on via Wake-on-LAN (perlu MAC dan WoL aktif di TV); polling status tiap 10 detik; UPnP untuk volume/mute — [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- Beberapa kode tombol berbeda di 2016+: KEY_POWEROFF menjadi KEY_POWER — [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- Penemuan: HA memakai auto-discovery (mekanisme SSDP/zeroconf tidak disebut di halaman) — [HA Samsung TV](https://www.home-assistant.io/integrations/samsungtv/)
- Laporan forum (anekdot, bukan resmi): 8001 tidak lagi didukung pada firmware tertentu sehingga perlu 8002 dengan token; pada QN85C firmware terbaru tombol via WebSocket masih jalan tetapi peluncuran aplikasi gagal — [HA community](https://community.home-assistant.io/t/samsung-tv-integration-we-need-to-talk/225905?page=3); [Samsung forum](https://forum.developer.samsung.com/t/remote-control-launch-tv-apps-via-websocket-interface/36812)
- Laporan forum: token dari handshake seharusnya bertahan antar reboot; jika tidak, TV minta konfirmasi lagi — [Samsung forum](https://forum.developer.samsung.com/t/sending-control-remote-commands-to-tv-using-websocket-and-smartviewsdk/37328)

### Inferences
- Untuk Tizen, simpan token per TV di penyimpanan aman aplikasi dan sediakan alur "izin ulang" bila token ditolak. (Perkiraan.)
- Tidak ada bukti ketat bahwa 2024+ memperketat izin; hanya ada tanda-tanda (peluncuran app gagal di QN85C).

### Gaps
- Port 8001 (ws) vs 8002 (wss), format `/api/v2/channels/samsung.remote.control?name=<base64>&token=`, dan alur token: tidak terverifikasi dari sumber primer di sesi ini.
- Dokumentasi resmi Samsung untuk remote WebSocket (tampaknya tidak ada); SmartThings (cloud, butuh akun/PAT) tidak diteliti.
- Perilaku 2024-2026 dan perubahan WOL: tidak ditemukan sumber andal.
- SSDP/mDNS spesifik Samsung: tidak terverifikasi.

## LG (webOS dan NetCast)

### Takeaway
webOS memakai SSAP via WebSocket dengan client-key yang didapat setelah prompt pairing di TV; harus mengaktifkan "LG Connect Apps". Library: aiowebostv (Apache-2.0).

### Cited Findings
- aiowebostv (Apache-2.0, Python 3.12+, berbasis aiopylgtv/bscpylgtv): pairing pertama dengan key=None, lalu simpan client_key — [aiowebostv](https://github.com/home-assistant-libs/aiowebostv)
- HA: aktifkan "LG Connect Apps" di Network; mendukung webOS 2.0+; jika beda jaringan buka TCP 3000 dan 3001 — [HA webOS](https://www.home-assistant.io/integrations/webostv/)
- WoL: webOS 3.0+ perlu Ethernet kabel + LG Connect Apps; model lama "Mobile App"; 2017+: Settings > General > Mobile TV On > Turn On Via WiFi; 2025+: Settings > Support > IP control settings > Wake on LAN; hanya satu jaringan; TV tampak "unavailable" saat mati — [HA webOS](https://www.home-assistant.io/integrations/webostv/)
- Penemuan lewat SSDP — [HA webOS](https://www.home-assistant.io/integrations/webostv/)
- Firmware baru mengabaikan parameter icon pada notifikasi; pada beberapa versi icon menggagalkan notifikasi — [HA webOS](https://www.home-assistant.io/integrations/webostv/)
- Port 3001 (wss) disarankan untuk webOS 4.x+, 3000 (ws) untuk 2014-2017 yang tak mendukung aman; sertifikat self-signed (klien harus melewati verifikasi) — hasil pencarian: [rticontrol driver](https://driverstore.rticontrol.com/driver/david-bowdler-lg-webos-tv); [go-webos](https://pkg.go.dev/github.com/blambo10/go-webos) (sumber sekunder)
- Register dengan manifest izin; client-key dikembalikan di respons; client-key dibekukan ke izin manifest awal, perlu pairing ulang bila manifest berubah — [lgtvremote-cli](https://gh.r-mj.com/griches/lgtvremote-cli); [aiowebostv client](https://sources.debian.org/data/main/p/python-aiowebostv/0.4.2-3/aiowebostv/webos_client.py)
- Permintaan berformat id + uri, contoh ssap://com.webos.service.ime/sendEnterKey — [LG forum](https://forum.webostv.developer.lge.com/t/sending-remote-press-via-the-command-line/19147)

### Inferences
- Tombol navigasi (UP/DOWN/ENTER/BACK/HOME) di webOS lewat socket pointer terpisah; tidak diverifikasi di sesi ini.

### Gaps
- Daftar URI ssap minimum (system/turnOff, audio/setVolume, launcher/launch, dll.) dan nama tombol: tidak terverifikasi.
- NetCast (HTTP port 8080, pairing PIN): tidak diteliti, tidak terverifikasi.
- Dokumentasi resmi LG dan ToS: tidak diperoleh.

## Sony Bravia

### Takeaway
Sony punya dokumentasi resmi: REST (JSON-RPC via HTTP /sony/<service>) dan IRCC-IP (SOAP, /sony/ircc), dengan autentikasi PSK lewat header X-Auth-PSK. HA juga mendukung PIN.

### Cited Findings
- URL: http://<IP>/sony/<service>; POST JSON {method, params, id, version}; layanan: guide, appControl, audio, avContent, encryption, system, videoScreen; PSK di header X-Auth-PSK; ditujukan untuk jaringan lokal tepercaya — [Sony REST structure](https://pro-bravia.sony.net/remote-display-control/rest-api/structure/)
- IRCC-IP: POST http://<IP>/sony/ircc, SOAPACTION "urn:schemas-sony-com:service:IRCC:1#X_SendIRCC", Content-Type text/xml, X-Auth-PSK; kode Base64: Power AAAAAQAAAAEAAAAVAw==, Input AAAAAQAAAAEAAAAlAw==, Num1 AAAAAQAAAAEAAAAAAw==, VolumeUp AAAAAQAAAAEAAAASAw==, Home AAAAAQAAAAEAAABgAw==; daftar lengkap lewat getRemoteControllerInfo — [Sony IRCC-IP](https://pro-bravia.sony.net/remote-display-control/ircc-ip/)
- Pada mode Normal, setelah power on perlu setPowerStatus untuk beralih ke mode tampilan; contoh setPowerStatus/getPowerStatus di /sony/system — [Sony guide via pencarian](https://pro-bravia.sony.net/remote-display-control/rest-api/guide/); [HA forum](https://community.home-assistant.io/t/ip-control-of-sony-tv-with-ha/36216/25)
- HA: PSK (Settings > Network > Home Network Setup > IP Control > Authentication "Normal and Pre-Shared Key"/"Pre-Shared Key") lebih stabil; PIN muncul di TV tanpa pengaturan lain; wajib aktifkan "Control remotely"; hampir semua Bravia 2013+; REST tidak memberi info app; polling menaikkan standby ke ~15 W; WebApiCore bisa macet ~30 detik — [HA Bravia](https://www.home-assistant.io/integrations/braviatv/)
- Antarmuka lain (Simple IP Control TCP, serial) untuk Pro Display — [Sony overview](https://pro-bravia.sony.net/develop/integrate/rest-api/overview/index.html)

### Inferences
- Untuk Google TV Sony, Android TV Remote v2 (lihat bagian Sharp/Toshiba) adalah cadangan; REST/IRCC tetap ada selama IP Control aktif (tidak diverifikasi untuk model 2024+).

### Gaps
- Alur PIN (/sony/accessControl, cookie auth), Wake-on-LAN Sony, dan SSDP ST/USN: tidak terverifikasi (halaman struktur tidak menyebut PIN).
- Library bravia-tv beserta lisensi: tidak diperiksa.

## Panasonic Viera

### Takeaway
Port 55000; model ~2019+ (FZ) terenkripsi AES-CBC-128 + HMAC-SHA-256 dengan PIN pairing menghasilkan app_id dan enc_key. Library panasonic_viera berlisensi MIT.

### Cited Findings
- Port default 55000; PIN via request_pin_code() lalu authorize_pin_code(); app_id dan enc_key disimpan; enkripsi AES-CBC-128 + HMAC-SHA-256; dukungan enkripsi baru "belum diuji menyeluruh" — [panasonic-viera](https://github.com/florianholzapfel/panasonic-viera)
- HA: aktifkan "Powered On By Apps" di Network > TV Remote App Settings; tanpa turn_on_action dikirim tombol power (bisa gagal); alternatif WoL; ada daftar model yang tidak bisa dinyalakan (mis. TC-P60ST50, TX-L42EW6); 44 model terdaftar — [HA Panasonic Viera](https://www.home-assistant.io/integrations/panasonic_viera/)

### Gaps
- Daftar kode tombol NRC_*, endpoint SOAP, model baru Panasonic (Fire TV / Titan OS / Google TV 2023+): tidak terverifikasi.

## Sharp, Toshiba, Hitachi/Aiwa, dan Android TV generik

### Takeaway
Tidak ada protokol resmi yang berhasil diverifikasi untuk Sharp/Toshiba; jalur praktis adalah Android TV Remote (Google TV/Android TV) atau ADB (Fire TV).

### Cited Findings
- HA Android TV Remote: mayoritas perangkat memiliki Android TV Remote Service, Fire TV tidak didukung; Xiaomi tak bisa dinyalakan, TCL perlu "Screenless service", sebagian TV putus tiap 15 detik, perintah tidak berfungsi di Netflix, konflik IME keyboard — [HA Android TV Remote](https://www.home-assistant.io/integrations/androidtv_remote/)
- Fire TV: ADB jaringan default port 5555, perlu aktifkan ADB debugging; port kustom di Fire OS baru — [Amazon docs](https://developer.amazon.com/docs/fire-tv/developer-tools.html)

### Gaps
- Port 6466/6467, pairing kode, protobuf Remote v2: umum diketahui tetapi tidak diverifikasi di sesi ini.
- Sharp Aquos (IP control legacy, port 10002), Toshiba Regza/Fire TV, Hitachi/Aiwa: tidak ditemukan sumber.

## Risiko ToS/hukum, penemuan, dan batasan umum

### Takeaway
Semua protokol di atas (kecuali Sony) tidak berdokumen resmi; risiko ToS tidak dapat dinilai dari sumber yang ada.

### Cited Findings
- Sony menyatakan API untuk jaringan lokal tepercaya — [Sony REST structure](https://pro-bravia.sony.net/remote-display-control/rest-api/structure/)
- Lisensi: samsungtvws LGPL-3.0 (berimplikasi pada tautan statis di APK), aiowebostv Apache-2.0, panasonic_viera MIT — tautan di atas.

### Gaps
- ToS Samsung/LG, cek lisensi bravia-tv dan lainnya, serta penemuan SSDP/mDNS per merk: tidak diteliti/terverifikasi.
