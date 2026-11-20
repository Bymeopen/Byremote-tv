# Lanjutan: protokol Samsung Tizen dan LG webOS dari sumber primer (kode/README GitHub)

Tanggal riset 2026-11-20. Label: [V] terverifikasi dari kode/README primer yang diambil; [K] komunitas; [TV] tidak terverifikasi. Pelengkap (tidak mengulang) catatan merk_samsung_lg_sony_panasonic_sharp.md. Catatan: WebFetch meringkas file lewat model kecil; kutipan di bawah adalah potongan yang dikembalikan, bukan salinan penuh file.

## Samsung Tizen: URL WebSocket, token, format perintah

### Takeaway
Dari kode samsungtvws (LGPL-3.0): URL `ws://IP:8001/api/v2/channels/samsung.remote.control?name=<base64>`; port 8002 otomatis `wss` (verifikasi sertifikat dimatikan) dan baru di sana token dikirim di query `token=`. Token dibaca dari `data.token` pada event `ms.channel.connect`. Tombol dikirim sebagai `ms.remote.control` dengan Cmd Click + DataOfCmd KEY_*.

### Cited Findings
- [V] Skema ws/wss ditentukan port: `scheme="wss" if ssl else "ws"`; port default 8001; path `f"/api/v2/channels/{app}"`; query `name`; token hanya ditambahkan `if ssl and token is not None`; SSL hanya bila `self.port == 8002`; saat SSL `{"cert_reqs": ssl.CERT_NONE}` (sertifikat tidak diverifikasi) — [connection.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/connection.py)
- [V] `name` = base64 dari string: `base64.b64encode(string).decode("utf-8")` — [helper.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/helper.py)
- [V] Endpoint remote: `REMOTE_ENDPOINT = "samsung.remote.control"` — [remote.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/remote.py)
- [V] Format tombol: method `"ms.remote.control"`, params `"Cmd": cmd` (default `"Click"`), `"DataOfCmd": key`, `"Option": "false"`, `"TypeOfRemote": "SendRemoteKey"` (amplop luar dibangun di command.py, tidak diambil) — [remote.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/remote.py)
- [V] Alur token: setelah handshake, event pertama harus `ms.channel.connect`; selain itu socket ditutup dan ConnectionFailure; token diambil `response.get("data", {}).get("token")`, disimpan ke token_file (satu baris) atau memori; event unauthorized menimbulkan UnauthorizedError; `ms.error` "unrecognized method value : ms.remote.control" berarti TV mungkin tak mendukung API v2 — [connection.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/connection.py)
- [V] Nama event: ms.channel.connect, ms.channel.clientConnect, ms.channel.clientDisconnect, ms.channel.ready, ms.channel.unauthorized, ms.error, ms.remote.imeStart/imeEnd, ms.remote.touchEnable/touchDisable, ed.installedApp.get, ed.apps.launch, ed.edenTV.update, d2d_service_message. `ms.channel.timeOut` tidak ada di kode — [event.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/event.py)
- [V] Peringatan keamanan: pustaka mencatat token di log INFO ("New token %s") — [connection.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/connection.py)
- [V] Daftar KEY_* (bukan resmi, "tidak semua jalan di tiap model/firmware"): KEY_POWER; KEY_MENU, KEY_HOME, KEY_TOOLS, KEY_TOPMENU, KEY_GUIDE; KEY_RETURN; KEY_UP/DOWN/LEFT/RIGHT; KEY_ENTER; KEY_0..KEY_9 (+KEY_11, KEY_12); KEY_SOURCE, KEY_HDMI, KEY_TV, KEY_DTV; KEY_CHUP, KEY_CHDOWN, KEY_PRECH, KEY_FAVCH, KEY_CH_LIST; KEY_VOLUP, KEY_VOLDOWN, KEY_MUTE; media KEY_PLAY/PAUSE/FF/REWIND/STOP; KEY_INFO, KEY_RED/GREEN/YELLOW; KEY_EXT1..41. KEY_FACTORY berisiko (menu servis, bisa merusak) — jangan diekspos — [COMMANDS.md](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/COMMANDS.md)
- [V] Pustaka mendukung "semua Samsung Smart TV Tizen (2016+)", H (2014) dan sebagian J (2015) via protokol lama, C/D/E/F via port 55000; lisensi LGPL-3.0 (teks LICENSE: GNU LGPL v3, 29 Juni 2007) — [README](https://github.com/xchwarze/samsung-tv-ws-api/blob/master/README.md); [LICENSE](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/LICENSE)
- [V] Home Assistant (konstanta): LEGACY_PORT 55000, ENCRYPTED_WEBSOCKET_PORT 8000, WEBSOCKET_NO_SSL_PORT 8001, WEBSOCKET_SSL_PORT 8002; urutan probing `(8002, 8001)` (SSL dulu); TIMEOUT_WEBSOCKET 5, TIMEOUT_REQUEST 31 — [const.py](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/const.py)
- [V] HA: pilih bridge legacy/encrypted/websocket berdasar port/metode; model "perlu enkripsi" bila karakter ke-5 nama model "H" atau "J", "mungkin" bila "K" (fallback setelah pairing websocket gagal); device info dibaca dari REST (`modelName`, `wifiMac`, `PowerState`, `FrameTVSupport`); token disimpan di config entry dan diperbarui bila TV mengeluarkan token baru — [bridge.py](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/bridge.py)
- [V] Perilaku power: TV Frame (FrameTVSupport "true") dimatikan dengan 40x KEY_POWER tiap 0,1 dtk lalu release (tekan-tahan); TV websocket lain satu klik KEY_POWER; setelah power off, status dianggap mati setelah scan interval + 5 dtk — [bridge.py](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/bridge.py)
- [V] Dependensi HA: samsungtvws[async,encrypted]==3.0.7, async-upnp-client==0.49.0 — [manifest.json](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/manifest.json)

### Inferences
- Klien Byremote sebaiknya mencoba 8002 (wss, trust-all untuk host LAN, token) dulu lalu 8001, meniru HA. Perlu sertifikat self-signed: pada Android atur TrustManager khusus hanya untuk IP TV.
- Karena token hanya dikirim di wss, 8001 tanpa token bergantung prompt izin tiap koneksi (kesimpulan dari kode, bukan dokumentasi).

### Gaps
- Amplop JSON lengkap (`{"method":"ms.remote.control","params":{...}}`) dan atribut `data.clients`/`attributes.name`: command.py tidak diambil; bentuk umum diketahui tetapi [TV].
- Perilaku Tizen 2024-2026 (mis. QN85C, peluncuran app gagal): hanya [K] (lihat catatan sebelumnya); tidak ada sumber primer.
- Dokumen developer.samsung.com untuk remote WebSocket tidak diambil; tidak ditemukan dokumentasi resmi.

## Samsung: peluncuran aplikasi dan penemuan

### Takeaway
Ada dua jalur peluncuran: REST `POST /api/v2/applications/<id>` (port 8001) dan event WebSocket `ed.apps.launch` (DEEP_LINK/NATIVE_LAUNCH). ID aplikasi bervariasi per tahun TV. Penemuan di HA: SSDP + DHCP + zeroconf AirPlay.

### Cited Findings
- [V] REST (default port 8001): GET device info (path dasar), GET/POST/DELETE/PUT `applications/<app_id>` (status/run/close/install), POST `remoteControl/imeInput/<encoded>` dengan query token; awalan penuh `/api/v2/` dibangun di `_format_rest_url` (tidak ditampilkan) — [rest.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/rest.py)
- [V] WebSocket: `ed.apps.launch` dan `ed.installedApp.get`, `"to": "host"`; `action_type` DEEP_LINK (default) atau NATIVE_LAUNCH; `open_browser` = run_app("org.tizen.browser", "NATIVE_LAUNCH", url) — [remote.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/remote.py)
- [V] ID contoh: Netflix `11101200001` / `3201907018807`, YouTube `111299001912`; TV 2020+ coba ID paling kanan dulu; ID tidak dijamin; CLI: `samsungtv --host IP app-run 3201606009684` — [APPLICATIONS.md](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/APPLICATIONS.md); [README](https://github.com/xchwarze/samsung-tv-ws-api/blob/master/README.md)
- [V] Penemuan HA: SSDP ST `urn:samsung.com:device:RemoteControlReceiver:1`, `urn:samsung.com:service:MainTVAgent2:1`, RenderingControl:1 dengan manufacturer "Samsung"/"Samsung Electronics"; zeroconf `_airplay._tcp.local.` (manufacturer samsung*); DHCP hostname `tizen*` dan prefiks MAC 4844F7, 606BBD, 641CB0, 8CC8CD, 8CEA48, F47B5E — [manifest.json](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/manifest.json)
- [V] UPnP: RenderingControl dan MainTVAgent2 dipakai untuk volume/mute — [const.py](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/samsungtv/const.py)

### Inferences
- `GET http://IP:8001/api/v2/` kemungkinan besar endpoint device info (rest.py: path dasar), cocok dengan HA membaca `modelName`/`wifiMac` untuk deteksi dan WoL. Namun string path persisnya [TV] dari file yang diambil.

### Gaps
- Daftar app ID resmi dan jaminan di firmware terbaru: tidak ada.
- Port 9197 / WoL Samsung spesifik: tidak diverifikasi.

## LG webOS: URL, registrasi, URI SSAP, tombol

### Takeaway
aiowebostv (Apache-2.0): `ws://IP:3000` dan `wss://IP:3001` (cert self-signed, validasi dimatikan). Register `type:"register"` dengan manifest + client-key; URI SSAP diawali `ssap://`. Tombol dikirim lewat socket pointer terpisah dengan teks `type:button\nname:<NAMA>\n\n`.

### Cited Findings
- [V] `wss_uri = f"wss://{self.host}:{WSS_PORT}"`, `ws_uri = f"ws://{self.host}:{WS_PORT}"`, WSS_PORT 3001, WS_PORT 3000; komentar "webOS uses self-signed certificates, disable SSL certificate validation", `ssl=False` — [webos_client.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/webos_client.py)
- [V] Pesan register: `"type": "register"`, `"id": "register_0"`, payload dengan `forcePairing: False`, `pairingType: "PROMPT"`, `manifest` (appVersion "1.1", manifestVersion 1, 28 permissions mis. LAUNCH, LAUNCH_WEBAPP, APP_TO_APP, CONTROL_POWER, READ_RUNNING_APPS, READ_SETTINGS; blok `signed` appId "com.lge.test", vendorId "com.lge", created "20140509", 16 permissions mulai TEST_SECURE, plus signature) — [handshake.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/handshake.py). Catatan: manifest bertanda tangan memakai appId milik LG (com.lge.test) hasil salinan komunitas; keabsahan hukumnya tidak dibahas sumber.
- [V] Client key: `handshake["payload"]["client-key"] = self.client_key`; respons `pairingType == "PROMPT"` menunggu respons berikutnya; saat `type == "registered"` client-key diambil dari `payload["client-key"]` (kunci lama dipertahankan bila TV tak mengirim baru) — [webos_client.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/webos_client.py); README: "For first time pairing set key to None", simpan key — [README](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/README.md)
- [V] Format permintaan: `"uri": f"ssap://{uri}"` — [webos_client.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/webos_client.py)
- [V] Endpoint (tambah `ssap://`): audio/volumeUp, audio/volumeDown, audio/setVolume, audio/setMute, audio/getVolume, audio/getStatus; system.launcher/launch; com.webos.applicationManager/launch, listLaunchPoints, listApps, getForegroundAppInfo; com.webos.service.ime/sendEnterKey, insertText, deleteCharacters; com.webos.service.networkinput/getPointerInputSocket; system/turnOff; system/turnOn (ada di daftar); com.webos.service.tvpower/power/turnOffScreen, turnOnScreen, getPowerState; tv/channelUp, channelDown, getChannelList, openChannel, getExternalInputList, switchInput; media.controls/play, pause, stop, rewind, fastForward; system.notifications/createToast; system/getSystemInfo; com.webos.service.update/getCurrentSWInformation — [endpoints.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/endpoints.py)
- [V] Socket tombol: `request(ep.INPUT_SOCKET)` mengembalikan `socketPath`, lalu klien membuka WebSocket kedua ke path itu; pesan `f"type:button\nname:{name}\n\n"` (juga `move`, `click`, `scroll` lewat socket yang sama) — [webos_client.py](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/aiowebostv/webos_client.py)
- [V] Nama tombol (bscpylgtv buttons.py): LEFT, RIGHT, UP, DOWN, RED, GREEN, YELLOW, BLUE, CHANNELUP, CHANNELDOWN, VOLUMEUP, VOLUMEDOWN, PLAY, PAUSE, STOP, REWIND, FASTFORWARD, ASTERISK, BACK, EXIT, ENTER, AMAZON, NETFLIX, 3D_MODE, AD, ADVANCE_SETTING, ALEXA, ASPECT_RATIO, CC, DASH, EMANUAL, EZPIC, EZ_ADJUST, EYE_Q, GUIDE, HCEC, HOME, INFO, IN_START, INPUT_HUB, IVI, LIST, LIVE_ZOOM, MAGNIFIER_ZOOM, MENU, MUTE, MYAPPS, PROGRAM, QMENU, RECENT, RECLIST, RECORD, SAP, SCREEN_REMOTE, SEARCH, SOCCER, TELETEXT, TEXTOPTION, TIMER, TV, TWIN, UPDOWN, USP, YANDEX, POWER, 0-9 — [buttons.py](https://raw.githubusercontent.com/chros73/bscpylgtv/master/bscpylgtv/buttons.py). Ini fork komunitas, bukan daftar resmi LG; ketersediaan per model/firmware [K].
- [V] Penemuan HA: SSDP ST `urn:lge-com:service:webos-second-screen:1`; tanpa DHCP; dependensi aiowebostv==1.1.0 — [webostv manifest.json](https://raw.githubusercontent.com/home-assistant/core/dev/homeassistant/components/webostv/manifest.json)
- [K] Laporan: webOS 5.x+ (kira-kira 2020+) memblokir port 3000, hanya 3001 — hasil pencarian merujuk README komunitas ([hobbyquaker/lgtv2](https://github.com/hobbyquaker/lgtv2)), tidak diverifikasi di sumber primer.

### Inferences
- Klien: coba 3001 dulu (wss, trust-all), fallback 3000; simpan client-key per TV; tombol navigasi lewat socket pointer, bukan SSAP biasa.
- sendEnterKey (IME) berbeda dari tombol ENTER pointer; gunakan ENTER pointer untuk navigasi.

### Gaps
- Daftar permissions manifest minimum yang diperlukan (bila manifest dipersingkat) dan apakah tanpa signature berfungsi: aiowebostv memuat jalur "unsigned-manifest" (`manifest["permissions"] = sorted(...)`) tetapi isinya tidak terlihat.
- WoL magic packet/penemuan MAC LG: hanya catatan HA sebelumnya; kode tidak diambil.
- webOS developer docs untuk SSAP: halaman Magic Remote tidak menyebut kontrol pihak ketiga; tidak ditemukan dokumentasi SSAP resmi.

## Lisensi pustaka dan sikap pabrikan

### Takeaway
samsungtvws LGPL-3.0 (hati-hati penautan statis); aiowebostv Apache-2.0; bscpylgtv tidak menyatakan lisensi di README. Tidak ada pernyataan resmi Samsung/LG tentang aplikasi kendali pihak ketiga yang berhasil diambil.

### Cited Findings
- [V] samsungtvws: LGPL-3.0, hak cipta kode "Copyright (C) 2019 DSR! <xchwarze>" — [LICENSE](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/LICENSE); [remote.py](https://raw.githubusercontent.com/xchwarze/samsung-tv-ws-api/master/samsungtvws/remote.py)
- [V] aiowebostv: `license = "Apache-2.0"` — [pyproject.toml](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/pyproject.toml); LICENSE Apache 2.0 — [LICENSE](https://raw.githubusercontent.com/home-assistant-libs/aiowebostv/main/LICENSE). README tidak memuat disclaimer afiliasi LG.
- [V] bscpylgtv: README tidak menyatakan lisensi, hanya ucapan terima kasih — [README](https://raw.githubusercontent.com/chros73/bscpylgtv/master/README.md)
- [K] Connect SDK (LG) mengintegrasikan SSAP, webOS second screen, dll.; dokumen PDF tertanggal Feb 2023 — [connectsdk docs](https://connectsdk.readthedocs.io/_/downloads/en/latest/pdf/); halaman bantuan LG mengutip Connect SDK untuk mirroring pada webOS 22+ — [LG support](https://www.lg.com/ca_en/support/product-support/troubleshoot/help-library/cs-CT20098005-1437136043382/) (hasil pencarian, isi tidak dibuka).

### Inferences
- Implementasi sendiri (protokol ditulis ulang, bukan menautkan samsungtvws) menghindari kewajiban LGPL; protokol sendiri bukan hak cipta pustaka, tetapi kepatuhan perlu penilaian hukum.
- Fakta bahwa kedua protokol dipakai Home Assistant (platinum untuk Samsung) menunjukkan penggunaan luas, bukan izin resmi.

### Gaps
- Sikap/ToS resmi Samsung dan LG terhadap aplikasi remote pihak ketiga: tidak ditemukan sumber primer; jangan klaim "diizinkan" atau "dilarang".
- Lisensi/ketentuan data manifest bertanda tangan LG (com.lge.test): tidak diteliti.
- Kutipan di sini berasal dari ringkasan WebFetch atas file mentah; potongan penting (envelope JSON Samsung, isi manifest LG) sebaiknya diverifikasi ulang langsung di repo bila dipakai untuk kode.
