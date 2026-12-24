# PRD Byremote TV — Remote TV Universal Android (v1, open source)

Byremote TV v1 sebaiknya dibangun sebagai satu aplikasi Kotlin/Compose dengan tiga saluran yang jujur, yaitu Android TV Remote v2 (jaringan), Bluetooth HID, dan IR. "Berfungsi penuh" didefinisikan per profil TV lewat matriks dukungan, bukan sebagai klaim universal. Rilis v1 baru dibuka setelah fase 0 membuktikan stabilitas HID dan Remote v2 di TV nyata.

**TL;DR**
- **Keputusan inti:** Remote v2 menjadi saluran utama untuk Google TV/Android TV, jalur yang menjangkau banyak merek di Indonesia selain Samsung/LG [Opini]. IR menjadi jalur pasti untuk TV non-smart dan Coolita. Bluetooth HID menjadi fallback lintas merek yang dijaga oleh state machine dan foreground service `connectedDevice`. Samsung/LG ditunda ke v1.1, Play Store ditunda ke fase berikutnya.
- **Fakta yang sudah diverifikasi ulang (November 2026):** androidtvremote2 v0.3.3 (Apache-2.0) memperbaiki bug counter IME. Dokumentasi `BluetoothHidDevice` menyatakan hanya satu aplikasi yang bisa terdaftar dan aplikasi otomatis di-unregister bila tidak di foreground. Pola IR dibatasi di bawah 2 detik. Roku sejak OS 14.1 mewajibkan "Control by mobile apps = Enabled", dan halaman ECP resminya menyatakan perintah ECP "may not be sent from 3rd-party platforms (for example, mobile applications)". Xiaomi 17 resmi memiliki IR blaster. Shizuku berlisensi Apache-2.0 dengan pengecualian merek, sedangkan dadb dan Kadb berlisensi Apache-2.0. TvRemoteApp **tidak berlisensi** sehingga kodenya tidak boleh disalin.
- **Lima langkah pertama pemilik:** isi daftar TV uji; jalankan spike HID di Xiaomi 17 terhadap satu Google TV; jalankan spike Remote v2 (pairing, IME, wake 6465); uji IR dengan kode Flipper-IRDB untuk merek lokal; ukur APK dan stabilitas sebagai baseline.

---

Konvensi label: **[Fakta]** = dokumentasi resmi atau kode publik; **[Komunitas]**/[K] = reverse engineering atau laporan pengguna; **[Perkiraan]**; **[Opini]**; **[Asumsi]**; **[Belum diverifikasi]**. Semua angka target adalah **hipotesis** (H-xx) yang wajib divalidasi di fase 0.

## 1. Ringkasan eksekutif

| Aspek | Isi |
|---|---|
| Masalah | Aplikasi remote universal di Play Store didominasi iklan agresif, langganan, dan koneksi yang sering putus [Komunitas, basis riset]. Pengguna Indonesia memegang campuran TV: Google TV (Sharp, TCL, Xiaomi, Polytron seri utama, Coocaa Y/Q/Z), Tizen/webOS, dan TV LED murah non-smart atau Coolita [Fakta tingkat kepercayaan sedang, halaman produk/ritel]. |
| Solusi | Satu aplikasi Android gratis tanpa iklan dan tanpa pelacak. Tiga saluran (Remote v2, Bluetooth HID, IR) dengan fallback otomatis, keyboard bottom sheet yang bisa disembunyikan, voice (audio Remote v2 atau STT ke teks), layar Kesehatan Koneksi, dan status dukungan jujur per TV. |
| Pengguna | Pemilik Google TV, pemilik Samsung/LG (HID dasar di v1, jaringan di v1.1), pemilik TV non-smart/Coolita (IR), dan pengguna teknis. |
| Tujuan v1 | (a) Remote v2 andal untuk Android TV 12–14; (b) HID stabil di HP yang profilnya tersedia; (c) IR offline dengan wizard kode merek lokal; (d) APK kecil dan izin minimal. |
| Ukuran keberhasilan (hipotesis) | H-01 tingkat keberhasilan pairing Remote v2 ≥95% di TV uji; H-02 reconnect HID otomatis ≤10 detik pada ≥90% percobaan; H-03 latensi tombol p95 ≤150 ms (jaringan) dan ≤100 ms (HID); H-04 nol crash pada soak test 2 jam; H-05 ukuran APK ≤8 MB [Perkiraan, lihat NFR-SIZE]. |
| Distribusi | GitHub (Apache-2.0, rilis APK bertanda tangan). Play Store hanya ada di Lampiran A (§13). |

---

## 2. Latar belakang dan masalah

**2.1 Keluhan umum** (dari basis riset):
- Aplikasi "Universal TV Remote" generik: iklan tetap muncul setelah berlangganan, sering putus, trial berbayar tanpa sengaja [Komunitas].
- Menurut AppBrain, AnyMote dihapus dari Google Play pada 2021. Peel Smart Remote dihapus dari Google Play menurut lab Pradeo (Juni 2019) setelah dilaporkan membocorkan foto pengguna, dan Mi Remote tertutup dengan database di cloud [Komunitas].
- Bluetooth remote sering "putus", tetapi penyebab nyatanya kerap proses aplikasi yang dibunuh OEM. Xiaomi, Samsung, OnePlus, dan Huawei mendapat skor maksimum 5 di dontkillmyapp.com, artinya foreground service dibunuh secara default dan pengguna tidak bisa mengubahnya [Komunitas].
- Untuk Coolita hanya ada aplikasi resmi CooLink. Aplikasi pihak ketiga menyatakan tidak mendukung Coolita [Komunitas].

**2.2 Pasar Indonesia**
- Data pangsa OS smart TV Indonesia dan data penjualan GfK/IDC/Canalys yang terbuka **tidak tersedia**, sehingga PRD ini tidak memakai angka pangsa pasar.
- Top Brand Index 2026 subkategori Smart TV (survei merek oleh Frontier Research, **bukan penjualan**): LG 19,0; Samsung 18,2; Sharp 12,7; Polytron 8,3; Panasonic 7,2 [Fakta, halaman Komparasi Brand topbrand-award.com; angka Panasonic belum dicek ulang]. Klaim Polytron 16% TV LED (peringkat kedua, data GfK Juni 2025) dilaporkan SINDOnews Tekno, sedangkan investor.id mengutip data GfK November 2025 yang menempatkan Polytron di peringkat ketiga televisi [Komunitas; konflik antar-laporan]. Metrik ini berbeda, jadi tidak boleh dibandingkan langsung. Klaim "No.1" Coocaa berasal dari siaran pers tanpa data.
- Implikasi [Opini]: satu implementasi Remote v2 yang kuat menjangkau banyak merek, sedangkan IR bernilai tinggi untuk TV murah dan Coolita.

---

## 3. Tujuan dan non-tujuan

| ID | Tujuan terukur (v1) | Metrik/metode |
|---|---|---|
| G-1 | Kontrol lengkap Google TV/Android TV 12–14 lewat Remote v2 | Checklist fitur matriks §6 lulus di ≥3 TV uji (H) |
| G-2 | HID stabil | H-02, H-04, skenario S-05 sampai S-09 |
| G-3 | IR offline | ≥1 set kode lulus untuk setiap merek uji milik pemilik |
| G-4 | Privasi | Nol SDK analitik/iklan (audit dependensi) dan nol koneksi ke luar LAN (S-20) |
| G-5 | Kejujuran status | 100% fitur di UI punya status didukung/terbatas/tidak didukung per TV |

**Non-tujuan v1:** Samsung/LG lewat jaringan (v1.1); Roku, Vidaa, Fire TV khusus, Apple TV, ESP32 (ditunda); host app TV dan Shizuku (fase 2); HOGP BLE (eksperimen); mouse absolut; makro D-pad untuk mengetik; cloud sync; akun; Play Store; AccessibilityService di HP; sertifikat Vidaa atau manifest LG bertanda tangan.

---

## 4. Persona dan skenario

| Persona | Profil | Skenario |
|---|---|---|
| P1 Rina, pemilik Google TV (Sharp/TCL, Android TV 12–14) | Remote fisik hilang atau ingin mengetik cepat | 1) Buka app; TV muncul via mDNS. 2) TV menampilkan kode hex 6 karakter; Rina mengetiknya di keypad hex. [github](https://github.com/mahmedraza1/TvRemoteApp) 3) Tekan Keyboard: panel Expanded dan teks masuk ke kolom pencarian TV. 4) Push-to-talk: suara diteruskan ke asisten TV. 5) TV standby: tombol Power membangunkannya (cek status dulu; jalur 6465 bila Low Power Standby). |
| P2 Budi, pemilik Samsung/LG | v1: hanya HID dan IR | 1) Onboarding mendeteksi tidak ada Remote v2 dan menawarkan HID. 2) Pairing Bluetooth dari menu TV. 3) D-pad, volume, dan media berjalan; tombol khusus berstatus "terbatas". 4) Jaringan Tizen/webOS diberi label "segera di v1.1". |
| P3 Siti, TV LED non-smart/Coolita (Polytron Smart TV Lite, Coocaa S3U) | HP Redmi dengan IR | 1) Pilih "TV tanpa jaringan/IR". 2) Pilih merek, lalu wizard "coba kode 1, 2, 3" menguji Power/Vol. 3) Simpan. 4) Panel keyboard menampilkan "mode IR: angka saja". |
| P4 Andi, pengembang | Debug dan kontribusi kode IR | 1) Membuka Kesehatan Koneksi, menyalakan log verbose, ekspor ZIP. 2) Menangkap HCI snoop. 3) Mengirim PR berkas IR (CC0). 4) Fase 2: mengaktifkan modul Shizuku/ADB eksperimental. |

---

## 5. Lingkup per rilis

| Fitur | v1 | v1.1 | v2 | Ditunda | Alasan |
|---|---|---|---|---|---|
| Remote v2 (discovery, pairing, key, IME, deep link, status, voice, wake) | ✔ | | | | Jangkauan merek terluas di ID [Opini] |
| Bluetooth HID (keyboard, consumer, mouse relatif) | ✔ | | | | Fallback lintas merek |
| IR + wizard + Flipper-IRDB CC0 | ✔ | | | | TV non-smart/Coolita |
| Keyboard bottom sheet, STT ke teks | ✔ | | | | Persyaratan pemilik |
| Quick Settings tile + notifikasi; widget | ✔ | widget | | | Notifikasi wajib ada untuk FGS |
| Makro sederhana (urutan tombol) | Could | ✔ | | | Bukan inti |
| Samsung Tizen WebSocket, LG webOS SSAP, WoL | | ✔ | | | Perlu TV uji |
| Host app TV, Shizuku/ADB opsional | | | ✔ | | Risiko keamanan dan kompleksitas |
| HOGP BLE | | | eksperimen | | Android 13+, GATT manual [Perkiraan] |
| Roku ECP | | | | ✔ | Larangan di dokumentasi Roku (§13.4), relevansi rendah di ID [roku](https://developer.roku.com/dev/docs/external-control-api) |
| Vidaa, Fire TV khusus, Apple TV, ESP32 | | | | ✔ | Sertifikat/hukum/relevansi |

---

## 6. Matriks dukungan ("berfungsi penuh" per profil)

Legenda: **D** = didukung, **T** = terbatas, **X** = tidak didukung, **?** = tidak diketahui. Bukti: F = Fakta, K = Komunitas, P = Perkiraan.

**6.1 Per saluran**

| Fitur \ Saluran | Remote v2 (jaringan) | Bluetooth HID | IR |
|---|---|---|---|
| D-pad/OK/Back/Home | D (K) | D di Android TV (P); T di Tizen/webOS (P) | D bila kode cocok (P) |
| Volume/Mute | D (K) | D via Consumer Control (P) | D (P) |
| Power off | D (K) | T: Consumer 0x30, tergantung firmware (K) | D (P) |
| Power-on dari standby | D di AT 12–13 networked standby; T di AT 14 Low Power Standby lewat 6465 (K, diuji satu TV) [github](https://github.com/harimoradiya/androidtvremote/pull/7) | T, tidak dijanjikan (K) | D, satu-satunya cara universal (P) |
| Teks bebas | D via IME snapshot; T di YouTube (counter 0) (K) [github](https://github.com/amrakshay/android-tv-remote) | T: ASCII/US saja (F/Opini) | X, angka saja |
| Voice | D: PCM 16-bit mono 8 kHz ke asisten TV (F, README) [libraries](https://libraries.io/pypi/androidtvremote2/0.1.0) | X audio; T via STT di HP lalu teks | X |
| Peluncur aplikasi | D via deep link (F, README) [libraries](https://libraries.io/pypi/androidtvremote2/0.1.0) | X (kecuali Home/menu) | X |
| Touchpad | T: gesture ke D-pad, tanpa pointer (K) [github](https://github.com/onlinedata8888/TVRemoteApp) | D mouse relatif (P) | T: gesture ke D-pad |
| Status (power/volume/app aktif) | D (K) | X | X |

**6.2 Per merek/OS**

| Merek/OS | Jaringan v1 | HID | IR | Ringkasan "berfungsi penuh" |
|---|---|---|---|---|
| Google TV/Android TV 12–14 (Sharp, TCL, Xiaomi, Polytron utama, Coocaa Y/Q/Z, Changhong/CHiQ, Toshiba, Aqua, sebagian Panasonic/Hisense) | D | D (P) | D (P) | Semua fitur D kecuali touchpad-pointer (T) |
| Android TV tanpa Remote Service (box/STB murah, mis. ZTE B860H lama, HG680-P) | X (hanya ADB 5555, fase 2) [github](https://github.com/amrakshay/android-tv-remote) | ? | D (P) | IR untuk tombol; teks X |
| Samsung Tizen | X di v1 (v1.1) | T (K) | D (P) | Navigasi, volume, power via IR |
| LG webOS | X di v1 (v1.1) | T; setelah app restart perlu pairing ulang (K) | D (P) | Seperti Samsung |
| Coolita (Coocaa S3U, Polytron Smart TV Lite, Weyon) | X (tidak ada API publik) | ? | D bila kode ditemukan (P) | IR saja; status "terbatas" |
| TV non-smart | X | X | D (P) | Setara remote IR |
| Roku | X (ditunda) | X, Roku tidak mendukung keyboard BT (K) | ? | Tidak didukung v1 |
| Hisense Vidaa | X (butuh sertifikat Hisense) | ? | D (P) | IR saja |

---

## 7. Persyaratan fungsional

Format: **ID | Judul | Prioritas | Rilis**, lalu D (deskripsi), A (alasan), Dep, KT (kriteria terima Given/When/Then), Tepi (kasus tepi), Uji (skenario §14).

### 7.1 Penemuan dan pairing (FR-DISC)

**FR-DISC-001 | Discovery mDNS | Must | v1**
D: Menjelajah `_androidtvremote2._tcp` via `NsdManager` dengan multicast lock maksimal 30 detik, termasuk membaca TXT `wp` (wake port) bila ada [K]. [github](https://github.com/mahmedraza1/TvRemoteApp)
A: Remote Service mengiklankan layanan ini meski Chromecast built-in dimatikan [K]. [github](https://github.com/harimoradiya/androidtvremote/pull/7)
Dep: FR-SET-003.
KT: Given HP dan TV di subnet sama, When layar Tambah TV dibuka, Then TV muncul ≤5 detik (H-06) dengan nama dan IP. Given 30 detik berlalu, Then multicast lock dilepas.
Tepi: TV tampil ganda (paired dan ditemukan), jadi deduplikasi berdasarkan fingerprint sertifikat/ID; Wi-Fi tamu dengan isolasi klien; Android 17 targetSdk 37. [github](https://github.com/amrakshay/android-tv-remote/issues/3)
Uji: S-01.

**FR-DISC-002 | Tambah manual via IP | Must | v1**
D: Input IP; probe 6466, lalu 6467, lalu 6465.
KT: Given IP valid TV Remote v2, When disimpan, Then status "dapat dijangkau" atau "tidur (wake port)". Given hanya 5555 terbuka, Then tampil "TV ini tidak punya Remote Service; gunakan IR/HID (ADB di fase 2)". [github](https://github.com/amrakshay/android-tv-remote/releases/tag/v1.1.0)
Tepi: IP berubah (DHCP), ditangani FR-NET-006.

**FR-DISC-003 | Pairing Remote v2 dengan keypad heksadesimal | Must | v1**
D: TLS ke port pairing. TV menampilkan kode 6 karakter 0-9/A-F, dan keypad hanya menerima hex. Kode salah ditolak secara lokal bila checksum dapat dihitung [K, rilis amrakshay v1.0.0 menyebut checksum lokal]. [github](https://github.com/amrakshay/android-tv-remote/releases/tag/v1.0.0) [github](https://github.com/mahmedraza1/TvRemoteApp)
KT: Given TV menampilkan kode, When 6 karakter hex benar dimasukkan, Then pairing sukses dan sertifikat TV disimpan (TOFU). Karakter non-hex tidak tersedia di keypad. Given kode salah, Then muncul pesan "kode tidak cocok".
Tepi: timeout di TV; pengguna membatalkan.
Konflik port: library dan dua implementasi Kotlin menyatakan pairing 6467 dan kontrol 6466 [K], sedangkan satu paket PyPI pihak ketiga (gtv-remote) menulis sebaliknya. [github](https://github.com/RemyFV/atvremote_android) [github](https://github.com/mahmedraza1/TvRemoteApp) [pypi](https://pypi.org/project/gtv-remote/) [deepwiki](https://deepwiki.com/tronikos/androidtvremote2/3.1-androidtvremote-class) PRD mengikuti default library, dan nilai ini **wajib dikonfirmasi** di fase 0 (Q-10).

**FR-DISC-004 | Pairing Bluetooth HID terpandu | Must | v1**
D: Panduan "Pengaturan > Remote & Aksesori > Tambah" di TV; HP dibuat discoverable lewat intent sistem.
KT: Given profil HID tersedia, When pengguna mengikuti 3 langkah, Then TV tersimpan sebagai perangkat dengan MAC.
Tepi: TV hanya menerima koneksi yang diinisiasi dari TV (Google TV Streamer) [K].

### 7.2 Remote v2 (FR-NET)

**FR-NET-001 | Sesi kontrol persisten | Must | v1** — D: TLS mutual ke 6466; ping keepalive dibalas [K]. [github](https://github.com/amrakshay/android-tv-remote/releases/tag/v1.0.0) [github](https://github.com/mahmedraza1/TvRemoteApp) KT: Given TV paired, When app dibuka, Then terhubung ≤2 detik (H-07). Given idle 30 menit dengan FGS aktif, Then sesi tetap hidup atau tersambung ulang tanpa input. Tepi: TV berganti IP; sertifikat TV berubah (FR-SEC-002).

**FR-NET-002 | Key event termasuk tekan-tahan | Must | v1** — KT: satu event per tekan; ditahan 1 detik menghasilkan repeat sampai dilepas; keyup selalu dikirim di blok `finally`, termasuk saat coroutine dibatalkan. Tepi: sesi putus saat tombol ditahan, sehingga keyup dibuang dan status ditampilkan.

**FR-NET-003 | Status TV | Must | v1** — KT: Given volume diubah via remote fisik, Then slider di app berubah ≤1 detik; status power dan app aktif ditampilkan. [github](https://github.com/amrakshay/android-tv-remote)

**FR-NET-004 | Deep link peluncur aplikasi | Should | v1** — KT: When pintasan yang dapat disunting diketuk, Then aplikasi target terbuka di TV, atau muncul galat "aplikasi tidak terpasang/tidak menangani tautan".

**FR-NET-005 | Pencarian via deep link | Should | v1** — A: YouTube mengirim counter IME 0 [K]. [github](https://github.com/amrakshay/android-tv-remote) KT: Given app aktif YouTube dan kolom tidak terdeteksi, When pengguna mengetik lalu "Cari", Then hasil pencarian YouTube terbuka.

**FR-NET-007 | Jaringan, deteksi diam, dan uji koneksi (kode terbaru; efek di TV nyata belum terbukti)** — D: soket TV diikat ke jaringan Wi-Fi (`WifiBinding`, ADR 0014) dengan `TCP_NODELAY` dan keepalive 4/2/3 dtk; deteksi TV diam 10 dtk (ADR 0016, sebelumnya 16); `Reconnector` dengan `maxWaitMs` (4 dtk selama layar terlihat, `UI_MAX_WAIT_MS`) dan `nudge()` saat transport kembali ke Wi-Fi atau aplikasi dibuka; layar Kesehatan memiliki uji koneksi dengan kesimpulan HEALTHY, SLOW, INTERMITTENT, TV_SILENT, SERVICE_DOWN, TV_NOT_FOUND, DIFFERENT_SUBNET (log `conn_diag`). Log: `net_bind`, `net_tune`, `atv_target` (same_subnet, rssi_dbm, link_mbps, freq_mhz), errno pada `tls_failed`. KT: belum ada angka H-08 yang diukur di TV nyata; kesimpulan uji koneksi hanya melaporkan yang terukur dari HP, bukan penyebab pasti.

**FR-NET-006 | Reconnect berbasis perangkat tersimpan | Must | v1** — D: Identitas = fingerprint sertifikat + ID mDNS + MAC. Urutannya IP terakhir dulu, lalu discovery untuk memperbarui IP. Backoff 1, 2, 4, 8, 16, 30 detik dengan jitter ±20% [Opini]. KT: Given TV reboot, Then app tersambung ulang tanpa input ≤30 detik (H-08). Given IP berubah, Then discovery memperbarui IP. Tepi: dua TV dengan nama sama.

### 7.3 Bluetooth HID (FR-BT)

**FR-BT-001 | State machine HID | Must | v1**
D: Alur state IDLE → PROXY_BINDING → REGISTERING → REGISTERED → CONNECTING → CONNECTED → DISCONNECTING dengan timeout per state (§9.3). Status hanya dipercaya dari callback `onAppStatusChanged`/`onConnectionStateChanged`, karena dokumentasi resmi menyatakan status registrasi tidak terkait nilai kembalian `registerApp` [Fakta]. [android](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
KT: Given callback basi dari sesi lama, Then callback diabaikan berdasarkan token generasi. Given `connect()` tanpa callback terminal, Then state kembali ke REGISTERED setelah 15 detik.
Tepi: Bluetooth dimatikan saat CONNECTED. Uji: S-05.

**FR-BT-002 | Re-register otomatis | Must | v1** — D: `onAppStatusChanged(registered=false)` yang tidak diminta memicu re-register. Dokumentasi resmi menyatakan aplikasi otomatis di-unregister bila tidak di foreground [Fakta], sehingga FGS (FR-SVC-001) wajib aktif selama sesi HID. [android](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice) KT: Given Bluetooth dimatikan lalu dinyalakan, Then app kembali REGISTERED ≤5 detik (H-09) tanpa input.

**FR-BT-003 | Reconnect otomatis HID | Must | v1**
D: Bila koneksi ke TV tersimpan putus tanpa diminta, app menyambung ulang. A: Putus-sambung adalah keluhan utama [K].
KT: Given HID terhubung, When TV keluar jangkauan lalu kembali ≤60 detik, Then tersambung ulang tanpa tindakan pengguna ≤10 detik (H-02). Given 3 kali gagal berturut-turut, Then app berhenti mencoba agresif dan menampilkan "sambungkan dari menu Bluetooth TV".
Tepi: app lain memegang `registerApp`; TV tidur; Google TV Streamer hanya menerima koneksi yang diinisiasi TV [K]; Google TV me-restart aplikasi karena `Configuration.keyboard` berubah [K], sehingga backoff minimum 2 detik.
Dep: FR-BT-001, FR-SVC-001. Uji: S-07.

**FR-BT-009 | Opsi HID percobaan (kode terbaru; tidak ada yang terbukti memperbaiki)** — D: pengaturan `btSubclass` (REMOTE bawaan, COMBO, KEYBOARD, UNCATEGORIZED), `btCompat` (bawaan aktif: QoS best-effort, tanpa balasan GET/SET report) dan `btHostConnect` (setelah pairing, TV yang memulai sambungan; HP menunggu sampai 120 dtk), ADR 0015. Log `hid_cb_app_status`, `hid_cb_connection`, `hid_cb_get_report`, `hid_cb_set_report`, `hid_cb_interrupt_data`, `hid_register_profile`. Latar: pada uji TV Polytron, TV memutus HID 28-311 ms setelah sambungan yang dimulai HP. KT: belum ada; hasil A/B per kombinasi harus dicatat pemilik (S-05, S-07).

**FR-BT-004 | Deteksi konflik registerApp | Must | v1** — D: Hanya satu aplikasi bisa terdaftar sebagai HID Device [Fakta, dokumentasi resmi]. [android](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice) [github](https://github.com/yuchuangu85/Android-system-apps/blob/master/apps/Bluetooth/src/com/android/bluetooth/hid/HidDeviceService.java) KT: Given app lain sudah terdaftar, When callback tidak datang ≤5 detik atau registered=false, Then pesan "Aplikasi lain sedang memakai fitur Bluetooth HID. Tutup aplikasi remote Bluetooth lain lalu coba lagi."

**FR-BT-005 | Deteksi profil HID tidak tersedia | Must | v1** — D: `getProfileProxy(HID_DEVICE)` tanpa callback ≤5 detik berarti profil dinonaktifkan OEM [K]. KT: Then status "Profil HID tidak tersedia di HP ini", saluran HID disembunyikan, dan fallback ditawarkan. Tepi: callback datang terlambat, sehingga status dipulihkan.

**FR-BT-006 | Descriptor default | Must | v1** — D: Keyboard boot 8 byte (Report ID 1), Consumer Control (ID 2: volume, mute, play/pause, Home 0x223, Power 0x30), mouse relatif 4 byte (ID 3) [K]. Profil alternatif "Consumer-only" disediakan untuk TV yang me-restart aplikasi [Perkiraan]. KT: Given Android TV, When Home/Vol/Play ditekan, Then aksi terjadi di TV dan hasilnya dicatat per model.

**FR-BT-007 | Teks HID ASCII/US | Must | v1** — KT: karakter ASCII dikirim sebagai scancode US (dengan Shift bila perlu); karakter non-ASCII dibuang dengan peringatan "tidak didukung via Bluetooth".

**FR-BT-008 | HOGP BLE | Won't (v1) | eksperimen v2** — KT: hanya tersedia di balik feature flag eksperimental.

### 7.4 IR (FR-IR)

**FR-IR-001 | Deteksi emitter | Must | v1** — D: `hasIrEmitter()` dan `getCarrierFrequencies()`; manifest memuat `TRANSMIT_IR` dan `android.hardware.consumerir` dengan `required=false`. [android](https://developer.android.com/reference/android/hardware/ConsumerIrManager) KT: Given HP tanpa IR, Then saluran IR disembunyikan dan alasannya dijelaskan.

**FR-IR-002 | Transmit pola | Must | v1** — D: Pola dalam mikrodetik; dokumentasi menyatakan hanya pola <2 detik yang dikirim dan `transmit` bersifat sinkron [Fakta]. [pcc](https://spot.pcc.edu/~mgoodman/developer.android.com/reference/android/hardware/ConsumerIrManager.html) [android](https://developer.android.com/reference/android/hardware/ConsumerIrManager) KT: `transmit` dipanggil di thread latar sehingga UI tidak membeku; pola ≥2 detik ditolak saat impor; tekan-tahan menghasilkan transmit berulang.

**FR-IR-003 | Wizard "coba kode" per merek | Must | v1** — KT: Given merek dipilih, Then app menguji set kode berurutan (Power, lalu Vol+), dan set pertama yang dikonfirmasi berhasil disimpan. Tepi: bila tidak ada yang cocok, app mengarahkan ke "kirim kode via GitHub".

**FR-IR-004 | Database IR offline | Must | v1** — D: Hanya Flipper-IRDB (CC0, commit setelah 2319685) dan flipperdevices/IRDB (MIT), dengan provenance lisensi per berkas. [hysenlabs](https://hysenlabs.com/projects/lucaslhm-flipper-irdb) [github](https://github.com/Lucaslhm/Flipper-IRDB) KT: CI gagal bila ada berkas tanpa provenance.

**FR-IR-005 | Impor berkas .ir | Should | v1** — KT: berkas Flipper .ir yang valid terpetakan ke tombol; protokol tidak dikenal ditolak dengan pesan.

### 7.5 Keyboard (FR-KBD)

**FR-KBD-001 | Panel bottom sheet tiga posisi | Must | v1** — D: Hidden/Peek/Expanded, non-modal, `skipHiddenState=false`, drag hanya lewat handle. KT: swipe handle dari Peek menghasilkan Hidden; touchpad tidak menerima drag dari handle; TalkBack punya tombol "Tampilkan/Sembunyikan keyboard".

**FR-KBD-002 | TextInputDriver multi-mode | Must | v1** — D: SNAPSHOT (Remote v2), KEYS_ONLY (HID), NONE (IR). Antrean serial dengan debounce 80–150 ms [Perkiraan]. KT: Given mode SNAPSHOT, When "halo" diketik, Then TV menerima isi kolom utuh dengan `ime_counter`/`field_counter` terbaru dari TV. Catatan rilis androidtvremote2 v0.3.3 menyatakan perbaikan counter ini [Fakta]. [github](https://github.com/tronikos/androidtvremote2/releases/tag/v0.3.3)

**FR-KBD-003 | Panel otomatis | Should | v1** — KT: Given TV mengirim `RemoteImeShowRequest`, Then panel naik ke Peek ≤500 ms. Untuk HID dan IR, panel dibuka manual.

**FR-KBD-004 | Draft lokal dan "ganti isi kolom TV" | Should | v1** — KT: teks tetap tersimpan saat sesi putus dan dapat dikirim ulang; HID menampilkan status "terkirim (tidak terkonfirmasi)".

**FR-KBD-005 | Mode IR angka saja | Must | v1** — KT: saluran IR menampilkan numpad 0–9 berlabel "mode IR: angka saja".

### 7.6 Voice (FR-VOI)

**FR-VOI-001 | Voice Remote v2 | Should | v1** — D: Urutan KEYCODE_SEARCH, `remote_voice_begin`, PCM 16-bit mono 8 kHz, `remote_voice_end` [K/F README]; push-to-talk hanya saat app di foreground. [libraries](https://libraries.io/pypi/androidtvremote2/0.1.0) KT: When tombol mic ditahan lalu dilepas, Then asisten TV menampilkan transkrip. Tepi: hanya satu sesi voice dalam satu waktu [K, catatan rilis library v0.3.2]; asisten TV nonaktif. [github](https://github.com/bisman-automations/ha-tcl-android-tv-remote/pull/2)

**FR-VOI-002 | STT di HP lalu teks | Should | v1** — D: `SpeechRecognizer` sistem; hasilnya dikirim lewat TextInputDriver. KT: Given HID aktif, When diucapkan "film aksi", Then teks diketik di kolom TV. Tepi: STT tidak tersedia, sehingga muncul pesan jujur. [Asumsi: STT on-device tidak wajib di v1]

**FR-VOI-004 | Pembaruan suara (kode terbaru; belum terbukti di TV nyata)** — D: (a) pesan audio dikumpulkan 20 KiB per pesan (`VOICE_SEND_CHUNK`), karena pada kasus terlaporkan di pustaka lain pesan 8 KiB membuat akhir ucapan terdeteksi tetapi hasil kosong; (b) di akhir dikirim sisa ucapan, satu pesan hening 20 KiB, lalu jeda 1,5 dtk sebelum sesi ditutup (ekor hening); (c) perekaman berhenti otomatis 600 ms setelah TV mengirim sinyal `voice_payload` (`RemoteEvent.VoiceTvSignal`); (d) ketukan singkat (lepas sebelum 1,5 dtk, `MIC_LATCH_MS`) mengunci mikrofon sampai ketukan kedua atau 12 dtk (`MIC_LATCH_MAX_MS`); (e) pengaturan `voicePhone`: ucapan diubah menjadi teks oleh `SpeechRecognizer` di HP lalu diketik ke TV, tanpa audio ke asisten TV; (f) log `atv_voice_end` memuat bytes, chunks, failed, peak, serta `voice_chunk`, `voice_tv_done`, `stt_event`. KT: tidak ada KT baru yang terbukti; pada TV uji asisten terbuka tetapi tidak menghasilkan teks, sehingga FR-VOI-001 tetap berstatus belum terbukti di TV. Tepi: `SpeechRecognizer` bisa memproses audio di server penyedia layanan (lihat kebijakan privasi).

**FR-VOI-003 | Tanpa rekaman latar | Must | v1** — KT: perekaman berhenti ≤1 detik saat app ke latar; tidak ada FGS `microphone`.

### 7.7 Touchpad (FR-TP)

**FR-TP-001 | Gesture ke D-pad | Must | v1** — KT: swipe ≥24 dp menghasilkan satu arah; tap berarti OK; ambang dapat diatur.
**FR-TP-002 | Mode mouse HID | Should | v1** — KT: gerakan relatif dikirim per frame ≤16 ms; sensitivitas 3 tingkat.

### 7.8 Power-on (FR-PWR)

**FR-PWR-001 | Power cerdas | Must | v1** — D: Cek status power terlebih dulu; POWER hanya dikirim bila TV tidur. [github](https://github.com/jeremydthompson07-dot/tv-wake) KT: Given TV menyala, When "Nyalakan" ditekan, Then tidak ada aksi dan muncul pesan "TV sudah menyala".
**FR-PWR-002 | Wake port 6465 | Should | v1 (eksperimental)** — D: Bila 6466 tertutup dan `wp=6465` diiklankan, buka TLS ke 6465, tunggu 6466 terbuka (≈3 detik), sambung, lalu kirim POWER/WAKEUP [K: satu PR, diuji satu TV]. [github](https://github.com/harimoradiya/androidtvremote/pull/7) KT: Given Android TV 14 dalam Low Power Standby, Then layar menyala ≤8 detik (H-10). Tepi: 6466 tidak terbuka, sehingga fallback ke IR.
**FR-PWR-003 | Fallback IR untuk power | Must | v1** — KT: Given jaringan gagal ≤5 detik dan IR terkonfigurasi, Then kode power IR dikirim dengan label "dikirim via IR". [github](https://github.com/amrakshay/android-tv-remote)
**FR-PWR-004 | WoL | Could | v1.1** — Untuk Samsung/LG; dikirim ke MAC Wi-Fi dan LAN. [github](https://github.com/Legvan/tv-remote)

### 7.9 Multi-TV/Room (FR-ROOM)

**FR-ROOM-001 | Model Room > TV > Channels | Must | v1** — KT: berpindah TV mengganti saluran dan status ≤1 detik; setiap TV menyimpan saluran pilihannya.
**FR-ROOM-002 | TV default | Should | v1** — KT: app dibuka langsung ke TV terakhir yang dipakai.

### 7.10 Fallback otomatis (FR-FB)

**FR-FB-001 | Orkestrator prioritas | Must | v1** — D: Prioritas per fitur, misalnya teks: Remote v2 > HID; power-on: Remote v2/6465 > IR. Histeresis: saluran dianggap sehat setelah 2 sukses berturut-turut dan gagal setelah 2 timeout dalam 30 detik [Opini]. KT: Given Remote v2 putus, When volume ditekan, Then perintah dikirim via HID/IR dan indikator saluran berubah; pergantian saluran maksimal 1 kali per 10 detik.
**FR-FB-002 | Transparansi | Must | v1** — KT: setiap fallback ditandai ikon saluran dan dicatat di log.

### 7.11 Notifikasi/Quick Settings/widget (FR-QS)

**FR-QS-001 | Notifikasi FGS dengan kontrol | Must | v1** — KT: notifikasi berisi Vol+/Vol−/Play/Pause/Putuskan; "Putuskan" menghentikan FGS.
**FR-QS-002 | Tile Quick Settings | Should | v1** — KT: tile membuka remote TV default.
**FR-QS-003 | Widget | Could | v1.1** — KT: widget 4×1 mengirim tombol tanpa membuka app.

### 7.12 Makro (FR-MAC)

**FR-MAC-001 | Makro urutan tombol | Could | v1.1** — KT: maksimal 20 langkah dengan jeda 100–5000 ms; makro berhenti bila satu langkah gagal. Makro D-pad untuk mengetik huruf dilarang.

### 7.13 Kesehatan Koneksi (FR-HLT)

**FR-HLT-001 | Daftar periksa | Must | v1** — Memeriksa izin Nearby devices, notifikasi, battery optimization, Autostart (heuristik), profil HID, konflik `registerApp`, kesamaan subnet, discovery, dan IR emitter. KT: setiap butir ditampilkan hijau/kuning/merah dengan tombol perbaikan; deep link Autostart Xiaomi dibungkus try/catch dengan fallback ke App info.
**FR-HLT-002 | Uji koneksi satu ketuk | Should | v1** — KT: menghasilkan laporan latensi rata-rata/p95 dari 20 percobaan.

### 7.14 Pengaturan (FR-SET)

**FR-SET-001 | Tema, bahasa, getaran, ukuran tombol | Must | v1** — KT: perubahan berlaku tanpa restart.
**FR-SET-002 | Kill switch dan feature flag per driver | Must | v1** — KT: driver eksperimental mati secara default di build stabil.
**FR-SET-003 | Strategi izin jaringan lokal | Must | v1** — D: Android 17 menambah `ACCESS_LOCAL_NETWORK` (grup NEARBY_DEVICES), yang wajib bagi app dengan targetSdk 37+; picker sistem menjadi alternatif [Fakta]. [android](https://developer.android.com/privacy-and-security/local-network-permission) [android](https://developer.android.com/about/versions/17/behavior-changes-17) v1 menargetkan targetSdk 36 [Asumsi]. KT: sebelum targetSdk dinaikkan ke 37, alur izin/picker sudah ada dan lulus S-01 di Android 17.
**FR-SET-005 | Pengaturan jaringan, Bluetooth, dan suara (kode terbaru)** — D: `btCompat`, `btSubclass`, `btHostConnect`, `voicePhone` di `SettingsModel`, UI di `Secondary.kt`, disimpan oleh `SettingsStore`; perubahan `btCompat`/`btSubclass` mendaftar ulang profil HID bila HID sedang dipakai. KT: JVM/Robolectric; efek di TV nyata belum terbukti.

**FR-KBD-004 | Antrean tombol serial dan kisi PIN (kode terbaru; asumsi tata letak belum terbukti)** — D: semua tekan tombol masuk satu antrean berurutan (`AppViewModel.pressQueue`, kedalaman terbatas, yang terlama dibuang); tombol yang menunggu lebih dari 1,5 dtk (`PRESS_STALE_MS`) dibuang dengan log `key_stale`; `key_press` memuat `queued_ms` dan `total_ms`. `PinGrid` merencanakan urutan panah lalu OK untuk kisi angka 3x4 di layar TV (mis. PIN profil Netflix) dan dijalankan oleh `pressGrid`; asumsi bahwa fokus berhenti di tepi dan tetap di tombol setelah OK belum terbukti di semua aplikasi. Panel Angka tetap di tab Angka saat TV meminta papan ketik tiap angka (tidak loncat ke tab Ketik). KT: `PinGridTest` (perencanaan); perilaku di aplikasi TV nyata belum terbukti.

**FR-SET-004 | Lupakan TV | Must | v1** — KT: kunci klien dan pin sertifikat dihapus.

### 7.15 Onboarding (FR-ONB)

**FR-ONB-001 | Pemilih jenis TV | Must | v1** — KT: ≤3 layar sampai remote pertama bisa dipakai pada jalur Google TV (H-11).
**FR-ONB-002 | Izin tepat waktu | Must | v1** — KT: izin diminta saat fitur dipakai (BLUETOOTH_CONNECT saat memilih HID, RECORD_AUDIO saat pertama kali menekan mic).
**FR-ONB-003 | Penafian merek | Must | v1** — KT: teks "tidak berafiliasi dengan …" tampil di Tentang.

### 7.16 Layanan (FR-SVC)

**FR-SVC-001 | Foreground service connectedDevice | Must | v1** — D: Android 14+ mewajibkan tipe FGS di manifest, izin `FOREGROUND_SERVICE_CONNECTED_DEVICE`, dan prasyarat runtime berupa salah satu izin yang tercantum di dokumentasi, termasuk izin Bluetooth dan jaringan seperti `CHANGE_WIFI_MULTICAST_STATE` [Fakta]. [android](https://developer.android.com/develop/background-work/services/fgs/service-types) KT: Given izin Bluetooth ditolak tetapi jaringan/IR dipakai, Then FGS tetap dapat dimulai lewat prasyarat lain. Given prasyarat tidak terpenuhi, Then app menampilkan galat tanpa crash. [softices](https://softices.com/blogs/android-foreground-services-types-permissions-use-cases-limitations) FGS berhenti 5 menit setelah app keluar tanpa aktivitas [Opini].

---

## 8. Persyaratan non-fungsional

| ID | Kategori | Persyaratan (hipotesis) | Metode ukur |
|---|---|---|---|
| NFR-STB-01 | Stabilitas | Reconnect HID ≤10 detik pada ≥90% percobaan (H-02) | S-07, 50 percobaan, timestamp state di log |
| NFR-STB-02 | Stabilitas | Sesi ≥2 jam tanpa putus pada ≥4 dari 5 run (H-04) | Soak S-12, keypress tiap 30 detik |
| NFR-STB-03 | Crash | Crash-free ≥99,5% sesi uji (H) | Log lokal yang diekspor penguji |
| NFR-LAT-01 | Latensi | p95 ≤150 ms Remote v2, ≤100 ms HID (H-03) | Kamera 240 fps merekam HP dan TV, 50 tekan per saluran |
| NFR-SIZE-01 | Ukuran APK | **Keputusan pemilik (24 Des 2026):** batas keras 15 MB agar seluruh database AC SmartIR tetap ikut (hipotesis awal ≤8 MB per-ABI). Pembanding: README amrakshay/android-tv-remote mencantumkan 2,8 MB dan F-Droid mencantumkan APK Bluetooth Remote (Atharok) 4,7 MiB [Fakta] [f-droid](https://f-droid.org/packages/com.atharok.btremote/) [github](https://github.com/amrakshay/android-tv-remote) | `apkanalyzer` di CI; gagal bila naik >10% dari baseline |
| NFR-BAT-01 | Baterai | FGS idle ≤2%/jam (H) | `dumpsys batterystats` 1 jam di Xiaomi 17 |
| NFR-CMP-01 | Kompatibilitas | minSdk 28; Android 9 sampai 17; TV Android TV 12–14 | Matriks §14 |
| NFR-A11Y-01 | Aksesibilitas | Target sentuh ≥48 dp; `contentDescription` lengkap; kontras teks ≥4.5:1 | Accessibility Scanner, TalkBack |
| NFR-L10N-01 | Lokalisasi | ID dan EN; tanpa string keras | Lint, pseudo-locale |
| NFR-REL-01 | Keandalan | Tanpa ANR; I/O IR/BT/TLS di luar main thread | StrictMode di debug |
| NFR-OBS-01 | Observabilitas | Log lokal ≤5 MB, dapat diekspor | §15 |
| NFR-PRV-01 | Privasi | Nol SDK analitik/iklan; nol koneksi ke luar LAN kecuali STT sistem | Audit dependensi dan S-20 |

Catatan: dengan `minSdk 28`, HP Android 8 ke bawah tidak dapat memasang APK sama sekali. Ini bertentangan dengan rencana "HP di bawahnya hanya jaringan dan IR" dan dicatat sebagai Q-03.

---

## 9. Arsitektur tingkat tinggi

**9.1 Lapisan**
```
UI (Compose) ── ViewModel ── RemoteController (orkestrator)
                                   │ prioritas + histeresis + kill switch
        ┌──────────────┬───────────┼─────────────┬────────────────┐
  AtvRemoteV2Driver  BtHidDriver  IrDriver   [v1.1] TizenDriver  [v2] AdbDriver
        │              │            │            WebOsDriver       (Shizuku/host)
  TextInputDriver(SNAPSHOT) (KEYS_ONLY) (NONE)
        └──── ConnectionService (FGS connectedDevice) ── CredentialStore (Keystore)
                       └── DiagLog (lokal) ── Room DB (Room>TV>Channel)
```
Antarmuka (pseudocode):
```
interface TvDriver { id; capabilities: Set<Cap>; health: StateFlow<Health>
  suspend fun connect(); suspend fun send(cmd: Command): Result; suspend fun disconnect() }
interface TextInputDriver { mode: SNAPSHOT|DIFF_CHARS|KEYS_ONLY|NONE
  fun update(text); fun commit(); val confirmed: StateFlow<Boolean?> }
```

**9.2 Orkestrator:** tabel prioritas per `Cap`; driver dipilih bila `health ∈ {OK, DEGRADED}`; histeresis mengikuti FR-FB-001; kill switch per driver diatur dari Pengaturan dan konfigurasi rilis, tanpa server.

**9.3 State machine HID**

| State | Masuk | Keluar sukses | Timeout | Saat timeout |
|---|---|---|---|---|
| IDLE | start | PROXY_BINDING | — | — |
| PROXY_BINDING | `getProfileProxy` | proxy siap → REGISTERING | 5 detik | "profil HID tidak tersedia" |
| REGISTERING | `registerApp` | `onAppStatusChanged(true)` → REGISTERED | 5 detik | cek konflik (FR-BT-004) |
| REGISTERED | — | `connect()` → CONNECTING | — | — |
| CONNECTING | `connect(dev)` | `STATE_CONNECTED` → CONNECTED | 15 detik | kembali ke REGISTERED, lalu backoff |
| CONNECTED | — | putus → reconnect (FR-BT-003) | — | — |
| DISCONNECTING | user/stop | `STATE_DISCONNECTED` → REGISTERED/IDLE | 5 detik | paksa unregister |

Setiap transisi membawa token generasi; callback dengan token lama diabaikan.

**9.4 Model data:** `Room(id, nama)` > `Tv(id, nama, merek, os, ipTerakhir, macWifi, macLan, mdnsId, certFingerprint)` > `Channel(tipe, prioritas, health, lastOkAt, failCount, config)`.

**9.5 Kredensial:** kunci klien Remote v2 disimpan di Android Keystore bila memungkinkan; fallback ke kunci yang dienkripsi dengan kunci Keystore. Apakah stack TLS bisa memakai kunci non-exportable untuk client auth **[Belum diverifikasi]**. Kredensial dikecualikan dari backup (`dataExtractionRules`).

**9.6 Modul opsional (fase 2):** `:host-tv` (APK terpisah untuk Android TV) dan `:adb-shizuku` (flavor terpisah), agar build stabil tidak membawa kode ADB.

---

## 10. Spesifikasi UX dan UI

**10.1 Anti-slop (operasional, diuji lewat checklist review):** tanpa gradien dekoratif atau ilustrasi hiasan; animasi hanya untuk umpan balik state, ≤200 ms, dan tetap berfungsi saat animator scale 0; satu aksi utama per layar dengan maksimal 3 tingkat tipografi; kontras ≥4.5:1 untuk teks dan ≥3:1 untuk ikon; tanpa iklan, dialog rating, atau upsell.

**10.2 Peta layar:** Onboarding (Jenis TV → Penemuan → Pairing) → Remote utama ⇄ Pemilih TV/Room ⇄ Panel keyboard ⇄ Touchpad → Kesehatan Koneksi → Pengaturan → Tentang/Lisensi.

**10.3 Wireframe remote utama**
```
┌───────────────────────────────┐
│ ◀ Ruang Tamu · Sharp 50"  ● v2│  status saluran (v2/BT/IR)
│ ⏻   🔇   [Input]   ⋮          │
│        ┌───┐                  │
│     ◀  │ OK│  ▶   (D-pad 1/3) │
│        └───┘                  │
│ ↩ Back   ⌂ Home   ☰ Menu      │
│ Vol − ▮▮▮▮▯ +    ⏮ ⏯ ⏭        │
│ [YouTube][Netflix][+]          │
│ ─── ⌨ Keyboard · 🎤 · ✋ Pad ─ │
└───────────────────────────────┘
```
**Panel keyboard:** sheet persisten, bukan `ModalBottomSheet`. Posisinya Hidden, Peek (handle + TextField 1 baris), dan Expanded (TextField + Enter/Hapus/Ganti isi). Panel memakai `imePadding()` dan menyediakan tombol eksplisit untuk TalkBack.
**Touchpad:** opsi layar penuh; mode D-pad (gesture) atau mouse (HID).
**Mode satu tangan:** kontrol ditempatkan di 60% bawah layar; sisi kiri/kanan dapat ditukar. **Tema:** gelap/terang/ikuti sistem.
**Pesan galat wajib:** "Profil HID tidak tersedia di HP ini." · "Ponsel dan TV berada di jaringan berbeda (192.168.1.x vs 10.0.0.x)." · "Aplikasi lain sedang memakai Bluetooth HID." · "TV ini tidak menyediakan layanan remote jaringan; gunakan IR." · (Roku, ditunda) "Roku menolak perintah: ubah Control by mobile apps ke Enabled." [github](https://github.com/ItsAloof/Better-Roku-Remote)

---

## 11. Keamanan, privasi, dan izin

| Izin | Alasan | Kapan diminta | Risiko |
|---|---|---|---|
| `INTERNET` | Socket TLS ke LAN | Install (normal) | Rendah; diaudit S-20 |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | mDNS, cek subnet | Install (normal) | Rendah |
| `BLUETOOTH_CONNECT` (API 31+) | HID | Saat memilih HID | Sedang |
| `BLUETOOTH_SCAN` (`neverForLocation`, API 31+) | Mencari TV untuk dipasangkan dari HP (ADR 0012) | Saat mengetuk Cari | Sedang |
| `BLUETOOTH_ADVERTISE` | Hanya transport Bluetooth LE (percobaan, ADR 0017); diminta saat dinyalakan | Percobaan | Belum terbukti diterima TV |
| `BLUETOOTH`/`BLUETOOTH_ADMIN` (`maxSdkVersion=30`) | HID di API 28–30 | Install | Rendah |
| `TRANSMIT_IR` | IR | Install (normal) | Rendah |
| `RECORD_AUDIO` | Voice push-to-talk | Saat pertama menekan mic | Tinggi, jadi hanya foreground |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE` | Ketahanan sesi | Install | Sedang |
| `POST_NOTIFICATIONS` (33+) | Notifikasi FGS | Saat sesi pertama | Rendah |
| `ACCESS_LOCAL_NETWORK` | Hanya bila targetSdk 37 [isec7](https://blog.isec7.com/en/android-17-for-enterprise-policies-to-review-before-rollout) | Saat discovery | Sedang |
| Tidak dipakai | Lokasi, kontak, AccessibilityService, `QUERY_ALL_PACKAGES`, SMS | — | — |

**Model ancaman:** (1) penyerang di LAN meniru TV, dimitigasi pin sertifikat TOFU; (2) kunci bocor lewat backup, dimitigasi pengecualian backup dan Keystore; (3) ADB terbuka (fase 2), dimitigasi peringatan dan auto-off; (4) APK palsu, dimitigasi rilis bertanda tangan dan checksum.

**FR-SEC-001 | Tanpa pelacak | Must | v1** — KT: CI menolak dependensi dari daftar SDK analitik/iklan; log tidak pernah memuat kunci, token, kode pairing, teks ketikan, atau audio.
**FR-SEC-002 | TOFU | Must | v1** — KT: Given sertifikat TV berubah, Then koneksi ditolak dan muncul dialog "identitas TV berubah — pair ulang?"; tidak ada `TrustManager` permisif global.
**Agar tidak tampak berbahaya:** izin minimal, R8 tanpa obfuscation agresif atau packer, tanpa kode yang diunduh dinamis, notifikasi FGS yang jelas, dan kode sumber publik. Namun **tidak bisa dijamin** Play Protect atau antivirus tidak akan menandai app ini [Opini].

---

## 12. Ketahanan OEM

| OEM | Langkah wizard |
|---|---|
| Xiaomi HyperOS (Xiaomi 17) | Autostart ON; Battery saver "No restrictions"; kunci app di Recents. Intent Autostart bukan API resmi, jadi dibungkus try/catch dengan fallback App info [K] |
| Samsung One UI | Battery "Unrestricted"; keluarkan dari "Sleeping apps" [K] |
| OPPO/realme ColorOS, vivo, OnePlus | Auto-launch/aktivitas latar; battery optimization off [K] |

- FGS `connectedDevice` wajib selama sesi (FR-SVC-001), dan dokumentasi HID mensyaratkan foreground [Fakta]. [android](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
- **Eksperimen CDM (E-01):** asosiasi CompanionDeviceManager untuk mendapat hak latar dan callback presence. Apakah HyperOS menghormatinya **[Belum diverifikasi]**; diuji di Xiaomi 17 pada fase 0 dan hasilnya menentukan apakah fitur ini masuk v1.
- Deteksi konflik `registerApp` (FR-BT-004) dan deteksi profil (FR-BT-005).

---

## 13. Kepatuhan dan lisensi

**13.1 Audit lisensi** (dicek ulang November 2026 kecuali ditandai)

| Komponen | Lisensi | Keputusan |
|---|---|---|
| tronikos/androidtvremote2 (Python, v0.3.3) | Apache-2.0 [Fakta, PyPI] [zugaina](https://gpo.zugaina.org/dev-python/androidtvremote2) [pypi](https://pypi.org/project/androidtvremote2) | Rujukan protokol; tulis ulang clean-room di Kotlin; atribusi di NOTICE |
| amrakshay/android-tv-remote | MIT [Fakta, label GitHub; teks LICENSE belum dibaca] [github](https://github.com/amrakshay/android-tv-remote) | Boleh dipelajari; bila ada kode yang disalin, sertakan notice MIT |
| mahmedraza1/TvRemoteApp | **Tidak ada berkas LICENSE** [Fakta, repo dibuka] [github](https://github.com/mahmedraza1/TvRemoteApp) | **Jangan menyalin kode** |
| Atharok BtRemote dan turunannya | GPL-3.0-or-later [Fakta, F-Droid/GitLab] [github](https://github.com/bartoszp1992/BtRemote) [github](https://github.com/conch-6/BtRemote) [izzysoft](https://apt.izzysoft.de/fdroid/index/apk/com.atharok.btremote?repo=main) [f-droid](https://f-droid.org/packages/com.atharok.btremote/) [gitlab](https://gitlab.com/Atharok/BtRemote) [gitlab](https://atharok.gitlab.io/site/projects/bt-remote/) | Rujukan perilaku saja |
| Shizuku | Kode Apache-2.0 dengan pengecualian: ikon, nama "Shizuku", ID `moe.shizuku.privileged.api`, dan permission-nya dilarang dipakai [Fakta, README]. Satu revisi README lama juga melarang distribusi APK hasil kompilasi sendiri ke store [Fakta]. [github](https://github.com/RikkaApps/Shizuku/blob/377dd96f1bcbd0b6bce24e6830c906ae72d4dd12/README.md) [github](https://github.com/RikkaApps/Shizuku/blob/master/README.md) **Konflik antar-versi README**; ikuti versi terbaru dan konfirmasi | Fase 2: klien via Shizuku-API; jangan membundel atau mengganti nama server |
| Shizuku-API | MIT [Fakta] [github](https://github.com/RikkaApps/Shizuku-API) | Fase 2, OK |
| dadb (mobile.dev) | Apache-2.0 [Fakta] [github](https://github.com/mobile-dev-inc/dadb) [mvnrepository](https://mvnrepository.com/artifact/dev.mobile/dadb/1.2.5) | Fase 2, OK |
| Kadb (flyfishxu, 2.1.5, 15 Okt 2026) | Apache-2.0 [Fakta, klibs/Maven] [klibs](https://klibs.io/package/com.flyfishxu/kadb) | Fase 2, OK; mendukung pairing nirkabel [github](https://github.com/flyfishxu/Kadb) |
| Flipper-IRDB (Lucaslhm) | CC0-1.0; commit sebelum 2319685 tidak tercakup [Fakta, README]. [github](https://github.com/Lucaslhm/Flipper-IRDB/tree/9ccf1771c18247c5098978a2bd980c17b0fcb657) [hysenlabs](https://hysenlabs.com/projects/lucaslhm-flipper-irdb) Satu proyek pihak ketiga menyebut lisensi ditambahkan 2025-08-07 [K] [github](https://github.com/remote-ledger/remote-ledger.github.io/pull/109) [github](https://github.com/Lucaslhm/Flipper-IRDB) | Impor hanya berkas setelah commit itu, dengan provenance |
| flipperdevices/IRDB | MIT [basis riset; belum dicek ulang] | Audit LICENSE sebelum impor |
| aiowebostv (Apache-2.0), pyatv (MIT), samsungtvws ≥2.7.0 (LGPL-3.0), IRremoteESP8266 (LGPL-2.1) | [basis riset] | Rujukan saja; kode LGPL tidak disalin |
| vidaa-control | MIT tetapi membundel sertifikat [basis riset] | Jangan dipakai |

**13.2 Clean-room:** implementasi dibuat dari README/proto publik; menyalin hasil dekompilasi APK dilarang; setiap PR menyatakan sumber rujukannya; NOTICE mencantumkan androidtvremote2, Flipper-IRDB, dan dependensi.
**13.3 Merek:** nama merek hanya dipakai secara deskriptif ("kompatibel dengan Google TV"), tanpa logo resmi, dengan penafian "tidak berafiliasi". Sumber hukum reverse engineering untuk interoperabilitas di Indonesia **tidak ditemukan**; konsultasikan dengan konsultan HKI sebelum rilis komersial (bukan nasihat hukum).
**13.4 Roku (ditunda):** dokumentasi ECP resmi menyatakan bahwa sejak Roku OS 14.1 keypress/keydown/keyup membutuhkan "Control by mobile apps = Enabled", dan bahwa perintah ECP tidak boleh dikirim dari platform pihak ketiga seperti aplikasi mobile [Fakta]. [roku](https://developer.roku.com/dev/docs/external-control-api) Integrasi komunitas (Home Assistant, openHAB) tetap memakai ECP dan mendokumentasikan galat 403 "ECP command not allowed in Limited mode" [K]. [github](https://github.com/home-assistant/core/issues/131969) [github](https://github.com/home-assistant/home-assistant.io/issues/36240) [openhab](https://community.openhab.org/t/roku-firmware-update-requires-configuration-change/160938) **Konflik**: driver Roku tidak dibuat sebelum ada tinjauan hukum.

**Lampiran A — Fase Play Store (bukan v1)**

| Syarat | Status verifikasi |
|---|---|
| App baru dan update untuk ponsel wajib menargetkan Android 16 (API 36) sejak 31 Agustus 2026; app Android TV cukup API 34 [google](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en-GB_) . Perpanjangan tersedia hingga 1 November 2026 (sudah lewat) | [Fakta menurut cuplikan pencarian Play Console Help, halaman tidak dibuka; batas perpanjangan dari ringkasan pihak ketiga] |
| Akun personal yang dibuat setelah 13 November 2023: closed test dengan ≥12 tester yang opt-in selama 14 hari berturut-turut [google](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en) | [Fakta, Play Console Help] |
| Deklarasi tipe FGS `connectedDevice` di Play Console, dengan video sesuai kebijakan [google](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en) | [Fakta, Play Console Help] |
| Kebijakan privasi di app dan listing; formulir Data Safety | [Belum diverifikasi] |
| `ACCESS_LOCAL_NETWORK` bila targetSdk 37 [android](https://developer.android.com/privacy-and-security/local-network-permission) | [Fakta, Android Developers] |

---

## 14. Rencana pengujian

**14.1 Matriks perangkat** ("diisi pemilik")

| Perangkat | OS/versi | Peran/saluran |
|---|---|---|
| Xiaomi 17 (HyperOS; IR blaster [Fakta, spesifikasi resmi Xiaomi]) [mi](https://www.mi.com/in/product/xiaomi-17/specs/) [mi](https://www.mi.com/global/support/faq/details/KA-667475/) | diisi pemilik | HP utama |
| HP ke-2 tanpa IR (Samsung/Pixel) | diisi pemilik | OEM lain, non-IR |
| HP API 28–30 | diisi pemilik | Batas minSdk |
| Google TV (diisi pemilik) | Android TV 12/13/14 | v2, HID, IR, wake |
| Samsung/LG (diisi pemilik) | Tizen/webOS | HID, IR |
| Coolita (bila ada akses) | Coolita | IR, HID? |
| TV non-smart/STB IndiHome | — | IR |

**14.2 Skenario**

| ID | Skenario | Lulus bila |
|---|---|---|
| S-01 | Discovery dan pairing Remote v2 (10×) | H-01, H-06; port terkonfirmasi |
| S-02 | Kode pairing salah/timeout | pesan benar, tanpa crash |
| S-03 | IME snapshot di Settings, Play Store, YouTube | 2 dari 3 D; YouTube via deep link |
| S-04 | Voice Remote v2 | transkrip muncul |
| S-05 | HID: BT off/on, proses dibunuh, konflik app | sesuai §9.3 |
| S-06 | Profil HID dinonaktifkan | fallback tampil |
| S-07 | HID keluar jangkauan lalu kembali (50×) | H-02 |
| S-08 | Google TV: HID hubung-putus 20× sambil memutar video | restart app TV tercatat |
| S-09 | LG: restart app lalu tombol HID | kebutuhan pairing ulang terdokumentasi |
| S-10 | Reboot TV | reconnect ≤30 detik |
| S-11 | Standby AT 12/13/14 (Low Power Standby on/off) | H-10 atau fallback IR |
| S-12 | Soak 2 jam | H-04 |
| S-13 | Ganti Wi-Fi/subnet | pesan subnet berbeda |
| S-14 | Layar HP mati 30 menit di HyperOS | sesi pulih ≤10 detik |
| S-15 | Wizard IR per merek | set kode tersimpan |
| S-16 | TalkBack semua layar | semua kontrol terbaca |
| S-17 | Rotasi/tema/locale | state tidak hilang |
| S-18 | Latensi (kamera 240 fps) | H-03 |
| S-19 | Baterai 1 jam | NFR-BAT-01 |
| S-20 | Tangkap lalu lintas (router/PCAPdroid) | tidak ada koneksi keluar LAN |
| S-21 | CDM di HyperOS (E-01) | perilaku terdokumentasi |

**14.3 Alat:** HCI snoop (Developer options, diambil via bugreport) dianalisis di Wireshark; `adb logcat`; mock server Remote v2 (TLS + protobuf dari proto publik) untuk uji unit/CI; replay pola IR. **Emulator/VM ditunda sampai aplikasi ada**; emulator kemungkinan tidak menyediakan HID Device/IR nyata [Perkiraan].
**14.4 Regresi firmware:** setiap pembaruan firmware TV uji memicu S-01, S-03, S-07, dan S-11; hasilnya dicatat di `docs/compat/`.
**14.5 Definition of Done:** semua FR Must lulus KT; S-01 sampai S-20 lulus di ≥1 kombinasi HP×TV per saluran; nol bug P0/P1 terbuka; NOTICE lengkap; rilis bertanda tangan dengan checksum.

---

## 15. Telemetri dan diagnostik (lokal saja)

| Dicatat | Tidak pernah dicatat |
|---|---|
| Transisi state per driver dengan timestamp; kode galat; durasi connect; latensi; jumlah fallback; versi app/Android/model HP; model TV | Kunci, token, kode pairing, teks ketikan, audio, IP/MAC lengkap (disamarkan, mis. `192.168.1.x`) |

Ring buffer ≤5 MB; ekspor ZIP lewat share sheet atas tindakan pengguna; tombol "hapus log"; tanpa jaringan keluar.

---

## 16. Rilis dan distribusi

- **Repo:** `app/`, `core-protocol/` (Kotlin murni, testable di JVM), `driver-*`, `ir-db/` (berkas plus `PROVENANCE.json`), `docs/` (compat, ADR), `LICENSE` (Apache-2.0), `NOTICE`, `CONTRIBUTING.md` (aturan clean-room, CC0 untuk kontribusi IR, DCO), `SECURITY.md`, template issue (bug + log, laporan kompatibilitas TV, kode IR baru), `CHANGELOG.md` (SemVer).
- **Rilis:** APK per-ABI dan universal, ditandatangani kunci rilis di luar repo, disertai SHA-256 dan sidik jari sertifikat di README. Build reproducible (dependensi terkunci, `SOURCE_DATE_EPOCH`) lewat CI GitHub Actions.
- **Komunitas:** laporan kompatibilitas TV mengisi matriks §6; kontribusi IR via PR divalidasi skema dan lisensinya di CI.
- **Play Store:** lihat Lampiran A.

---

## 17. Roadmap

Estimasi ini [Perkiraan] dengan asumsi 1 pengembang paruh waktu (~15 jam/minggu) dan lingkup FR di atas; belum dikalibrasi.

| Fase | Isi | Kriteria masuk | Kriteria keluar | Estimasi |
|---|---|---|---|---|
| 0 Spike | HID (Xiaomi 17 × Google TV), Remote v2 (pairing, IME, voice, 6465), IR merek lokal, E-01, baseline APK | Daftar TV uji terisi | Go/no-go per saluran; port terkonfirmasi; H-xx diberi angka awal | 3–4 minggu |
| 1 MVP (v1) | §5 kolom v1 | Fase 0 go | DoD §14.5 | 10–14 minggu |
| 1.1 | Tizen, webOS, WoL, widget, makro | 1 TV Samsung dan 1 TV LG tersedia | S-01/S-03 versi Tizen/webOS lulus | 6–8 minggu |
| 2 | Host app TV, Shizuku/ADB (Kadb), HOGP eksperimen | v1 stabil selama 2 rilis | Review keamanan ADB lulus | 8–12 minggu |
| 3 | Play Store, lalu Roku/Vidaa bila aman secara hukum | Keputusan pemilik dan tinjauan hukum | Lolos review Play | — |

---

## 18. Risiko dan mitigasi

| # | Risiko | P | D | Mitigasi | Pemilik |
|---|---|---|---|---|---|
| R1 | Profil HID dinonaktifkan OEM | Sedang | Tinggi | FR-BT-005, fallback, daftar HP di compat | Dev |
| R2 | Firmware TV memutus protokol | Sedang | Tinggi | Regresi §14.4, kill switch | Dev |
| R3 | Proses dibunuh OEM | Tinggi | Tinggi | FGS, wizard OEM, E-01 | Dev |
| R4 | Remote v2 berubah tanpa pengumuman | Sedang | Tinggi | `core-protocol` terisolasi, mock server, pantau androidtvremote2 | Dev |
| R5 | Risiko hukum driver (Roku/Vidaa/manifest LG) | Sedang | Tinggi | Ditunda; tinjauan HKI | Pemilik |
| R6 | Perilaku Coolita tidak diketahui | Tinggi | Sedang | IR saja dengan status jujur; tangkap trafik CooLink bila ada TV | Pemilik |
| R7 | Ketergantungan pada satu pemelihara | Tinggi | Tinggi | ADR, CI, CONTRIBUTING; target ≥2 pemelihara di fase 2 | Pemilik |
| R8 | Reconnect HID memicu restart app di Google TV | Sedang | Sedang | Sesi tetap hidup, profil Consumer-only, S-08 | Dev |
| R9 | targetSdk 37 memblokir discovery | Pasti bila dinaikkan | Tinggi | FR-SET-003 sebelum menaikkan | Dev |
| R10 | Kode IR merek lokal tidak ada di DB CC0 | Tinggi | Sedang | Wizard dan kontribusi komunitas | Komunitas |

---

## 19. Asumsi dan pertanyaan terbuka

| ID | Butir | Jenis | Penjawab | Cara verifikasi |
|---|---|---|---|---|
| Q-01 | Daftar TV uji dan HP uji selain Xiaomi 17 | Data pemilik | Pemilik | Isi §14.1 |
| Q-02 | Akses TV Coolita untuk menangkap trafik CooLink | Data pemilik | Pemilik | Ya/tidak |
| Q-03 | minSdk 28 vs "HP di bawahnya hanya jaringan/IR" | Konflik asumsi | Pemilik | Pilih minSdk 28, atau minSdk lebih rendah dengan HID dinonaktifkan |
| Q-04 | Target final stabilitas/APK; referensi tampilan; tanggal akun Play | Data pemilik | Pemilik | Setelah baseline fase 0 / moodboard / Play Console |
| Q-05 | Lisensi Apache-2.0, monetisasi gratis, UI ID+EN, saluran v1, penundaan Tizen/webOS, Shizuku fase 2, STT on-device tidak wajib | Asumsi | Pemilik | Konfirmasi |
| Q-10 | Port pairing 6467 / kontrol 6466 (konflik dengan sumber sekunder) | Belum diverifikasi | Dev | S-01 + Wireshark |
| Q-11 | Wake 6465 di lebih dari satu TV | Komunitas | Dev | S-11 |
| Q-12 | Mouse absolut/digitizer di Android TV/Tizen/webOS | Belum diverifikasi | Dev | Spike opsional |
| Q-13 | Dukungan HID di Coolita | Tidak diketahui | Dev/Pemilik | Uji fisik |
| Q-14 | Protokol IR Polytron/Coocaa/TCL/Sharp/STB IndiHome (dugaan NEC) | Belum diverifikasi | Dev | Wizard; receiver eksternal pinjaman |
| Q-15 | HyperOS menghormati CDM | Belum diverifikasi | Dev | E-01 |
| Q-16 | Kunci TLS klien non-exportable di Keystore | Belum diverifikasi | Dev | Spike |
| Q-17 | Teks LICENSE amrakshay dan flipperdevices/IRDB | Belum diverifikasi | Dev | Buka berkas LICENSE |
| Q-18 | Kebutuhan `BLUETOOTH_ADVERTISE/SCAN` untuk alur HID | `SCAN` terbukti perlu (pencarian TV dari HP; ADR 0012). `ADVERTISE` tidak dipakai | Dev | Uji API 31+ di Xiaomi 17 |
| Q-19 | Konflik README Shizuku lama vs baru | Konflik | Dev | Baca README terbaru sebelum fase 2 |
| Q-20 | Larangan ECP Roku vs praktik komunitas | Konflik | Pemilik/HKI | Tinjauan hukum |
| Q-21 | Hukum reverse engineering di Indonesia | Tidak ditemukan | Konsultan HKI | Konsultasi |
| Q-22 | Kebijakan privasi/Data Safety Play | Belum diverifikasi | Pemilik | Fase 3 |

---

## 20. Glosarium dan catatan verifikasi

**Glosarium:** **HID**: profil Bluetooth Classic untuk keyboard/mouse. **HOGP**: HID over GATT (BLE). **Remote v2**: Android TV Remote Service protocol v2 (TLS + protobuf). **IME**: kolom input teks di TV. **SSAP**: protokol WebSocket LG webOS. **ECP**: External Control Protocol Roku (HTTP 8060). **WoL**: Wake-on-LAN. **FGS**: foreground service. **CDM**: CompanionDeviceManager. **TOFU**: Trust On First Use (pin sertifikat pada koneksi pertama). **mDNS/NSD**: discovery layanan lokal. **HCI snoop**: log paket Bluetooth host-controller. **CEC**: HDMI Consumer Electronics Control. **Clean-room**: implementasi ulang dari spesifikasi tanpa menyalin kode.

**Catatan verifikasi (November 2026):** butir berikut dicek ulang di fase ini: rilis dan lisensi androidtvremote2 v0.3.1–v0.3.3 (GitHub Releases, PyPI); README Shizuku/Shizuku-API; dadb; Kadb; repo TvRemoteApp (tanpa LICENSE) dan amrakshay (label MIT); referensi `BluetoothHidDevice` dan `ConsumerIrManager`; halaman Foreground service types; halaman ECP Roku; local network permission dan perubahan perilaku Android 17; target API level dan persyaratan pengujian akun personal di Play Console Help; README Flipper-IRDB; F-Droid/IzzyOnDroid untuk Bluetooth Remote Atharok; PR wake port 6465 (harimoradiya/androidtvremote #7); spesifikasi dan FAQ resmi Xiaomi 17 di mi.com. [xda-developers](https://www.xda-developers.com/android-13-adds-a-new-low-power-standby-mode-for-android-tv-devices/) Butir lain dari basis riset dipertahankan dengan label aslinya.

---

## Ringkasan 10 baris
1. Keputusan: Kotlin/Compose; Remote v2 + HID + IR di v1; "berfungsi penuh" berarti matriks per profil TV, tanpa klaim universal.
2. Keputusan: GitHub, Apache-2.0, clean-room; kode GPL/LGPL atau tanpa lisensi (TvRemoteApp) tidak disalin; Play Store, Roku, dan Vidaa ditunda.
3. Risiko 1: proses dibunuh OEM (HyperOS); mitigasi FGS `connectedDevice`, wizard, eksperimen CDM.
4. Risiko 2: profil HID dinonaktifkan OEM atau konflik `registerApp` (hanya satu app); mitigasi deteksi dan fallback.
5. Risiko 3: protokol Remote v2 tidak resmi bisa berubah; mitigasi `core-protocol` terisolasi dan mock server.
6. Risiko 4: perilaku Coolita dan kode IR merek lokal tidak diketahui; mitigasi wizard IR dan kontribusi komunitas.
7. Risiko 5: satu pemelihara, ditambah risiko hukum driver tertentu (Roku/Vidaa).
8. Langkah pemilik 1–2: isi daftar TV/HP uji; jalankan spike HID di Xiaomi 17 × Google TV (S-05, S-07, S-08).
9. Langkah pemilik 3–4: spike Remote v2 (pairing hex, IME, voice, wake 6465) dan konfirmasi port; uji IR Flipper-IRDB pada merek lokal.
10. Langkah pemilik 5: tetapkan target APK/stabilitas dari baseline fase 0 dan putuskan Q-03 (minSdk) serta lisensi final.