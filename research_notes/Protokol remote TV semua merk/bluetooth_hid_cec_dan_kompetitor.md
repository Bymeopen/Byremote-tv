# Saluran kendali non-jaringan/non-IR untuk TV (Bluetooth HID, CEC, dll) dan aplikasi remote kompetitor (per 2026-11-20)

Catatan: riset terbatas (~14 panggilan alat). Banyak hasil pencarian berupa ringkasan; klaim yang tidak punya sumber primer ditandai "tidak terverifikasi". Tidak ada angka unduhan/rating yang berhasil diverifikasi (Play Store/Reddit tidak terambil).

## 1. Merk/OS TV mana yang menerima Bluetooth HID dari HP, dan batasan teknis HID (Power/Input/Home)?

### Takeaway
API BluetoothHidDevice (Android 9/API 28+) resmi memungkinkan HP berperan sebagai keyboard/mouse/remote HID, tetapi hanya satu aplikasi terdaftar dan otomatis dilepas bila tidak foreground. Penerimaan di sisi TV terbukti hanya untuk Android TV/Google TV dan Fire OS (via aplikasi HID pihak ketiga); untuk Samsung, LG, Sony, Roku, Apple TV tidak ada konfirmasi bahwa TV menerima HID dari HP (hanya bahwa TV menerima keyboard/mouse BT fisik pada model tertentu).

### Cited Findings
- BluetoothHidDevice ditambahkan di API level 28; diperoleh lewat `BluetoothAdapter.getProfileProxy(..., HID_DEVICE)`; konstanta subclass mencakup KEYBOARD, MOUSE, COMBO, dan REMOTE_CONTROL; metode: registerApp, sendReport, connect, unregisterApp — [Android Developers](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
- Dokumentasi resmi: "Only one application can be registered at one time", saat terdaftar layanan HID Host dinonaktifkan, dan "The app will be automatically unregistered if it is not foreground"; registerApp/connect butuh BLUETOOTH_CONNECT (target Android 12+) — [Android Developers](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
- Koneksi hanya terjadi ke host yang sudah dipasangkan (paired); connect gagal jika app belum terdaftar; sendReport menerima Report ID sesuai deskriptor (boleh 0 bila deskriptor tanpa Report ID) — [Android Developers](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
- Kode AOSP: commit "HID Device: Unregister inactive app" (bug 72168126) membuktikan app lama di-unregister saat app lain mendaftar dan app lama tak terlihat — [AOSP commit](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/7437885bd1%5E%21/)
- Dukungan HP bervariasi: developer melaporkan registrasi HID gagal di Fairphone 6 (profil tidak terekspos) padahal jalan di Samsung Galaxy S21 — [Forum Fairphone](https://forum.fairphone.com/t/bluetoothhiddevice-profile-not-exposed-on-fairphone-6/132462)
- Panduan kompatibilitas JoyCon-Droid menyebut OnePlus, Motorola, Huawei, LG, Sony, Xiaomi sebagai merk yang kadang tak punya profil HID Device bawaan, dan Galaxy A50/A51 punya masalah koneksi (anekdotal, bukan daftar resmi) — [JoyCon Droid](https://joycon.gitbook.io/joycondroid/compatibility)
- Aplikasi open source BT Remote (GPLv3) mengklaim mengubah Android jadi keyboard/mouse/trackpad Bluetooth Classic HID dan mendaftar Android TV, Google TV, Fire OS sebagai platform yang didukung (klaim pengembang, dari ringkasan pencarian) — [IzzyOnDroid](https://apt.izzysoft.de/fdroid/index/apk/com.atharok.btremote?repo=main), [GitLab](https://gitlab.com/Atharok/BtRemote)
- Samsung: TV mendukung keyboard/mouse Bluetooth fisik, tetapi tidak semua model; jalur menu bergantung tahun model — [Samsung US](https://www.samsung.com/us/support/answer/ANS00085243), [Samsung AU](https://www.samsung.com/au/support/tv-audio-video/connect-keyboard-mouse/)
- LG webOS 6.0+: Settings > General > External Devices > Connect Bluetooth Controller; ada daftar perangkat teruji (Logitech M535, MX Master 2S, K480, Apple Magic Keyboard/Mouse); "some TV models do not support Bluetooth"; sebagian app tidak bisa dipakai — [LG US](https://www.lg.com/us/support/help-library/supported-keyboard-mouse-peripherals--20154860325830)
- Fire TV: keyboard/mouse BT bisa dipasangkan lewat Settings > Controllers and Bluetooth Devices > Other Bluetooth Devices, hingga 7 aksesori (sumber pihak ketiga, sebagian lama) — [Support.com](https://www.techsolutions.support.com/how-to/pair-bluetooth-keyboard-and-mouse-to-a-fire-tv-stick-11317), [AFTVnews](https://www.aftvnews.com/?p=16315)
- Roku: remote app resmi menyediakan keyboard virtual; thread komunitas menunjukkan permintaan fitur keyboard BT (menandakan tidak native; tidak ada dokumen resmi yang ditemukan) — [Roku Community](https://community.roku.com/t5/Suggest-a-Feature/Feature-Request-Any-Plans-for-a-Roku-Bluetooth-Keyboard/m-p/574951)
- Kode HID Consumer Page (0x0C): Volume Increment 0xE9, Volume Decrement 0xEA, AC Back 0x224 (terkonfirmasi lewat dokumen Microsoft ACPI button); Power 0x30 dan Menu 0x40 muncul di deskriptor contoh forum Nordic; AC Home 0x223 hanya ditemukan tidak langsung (WWW Home di deskriptor Nordic) — [Microsoft Learn](https://learn.microsoft.com/en-in/windows-hardware/drivers/hid/acpi-button-device), [Nordic DevZone](https://devzone.nordicsemi.com/f/nordic-q-a/56997/hid-finger-swipe-functionality-iphone/231986). Rujukan otoritatif: HID Usage Tables USB-IF (belum dibuka langsung).

### Inferences
- Karena Android hanya mengizinkan satu app terdaftar dan wajib foreground, saluran HID tidak bisa jadi "latar belakang" andal; app perlu layar/foreground service yang terlihat (perlu uji, tidak terverifikasi bahwa foreground service cukup).
- Pada Samsung/LG, penerimaan HID dari HP kemungkinan bergantung model; TV memperlakukan perangkat BT sebagai keyboard/mouse generik, tetapi Consumer Control (Volume/Home) belum terbukti dihargai. Jadikan "dukungan HID" sebagai fitur opsional per-TV dengan uji pairing dalam app.
- Pasangan HID dengan Android TV/Fire OS paling realistis karena keduanya berbasis Android (input subsistem Linux/Android memetakan Consumer usage ke KEYCODE_*), ini inferensi.

### Gaps
- Tidak ada dokumentasi resmi atau laporan terverifikasi tentang Sony (Google TV), Apple TV (tvOS) dan Roku menerima HID dari HP; Power/Input/Home per OS TV tidak terverifikasi. Power via HID (0x30/0x81) umumnya tidak bisa membangunkan TV yang mati total (belum dikonfirmasi; tidak ada sumber).
- Daftar HP yang tidak mendukung tidak lengkap; hanya laporan anekdotal.
- Teks lengkap spesifikasi HUT 1.x belum dibaca; verifikasi semua usage ID sebelum dipakai di deskriptor.

## 2. HDMI-CEC dan saluran lain (Wi-Fi Direct, Miracast, Matter, cloud, Alexa) beserta kelayakan

### Takeaway
HDMI-CEC dari HP tidak realistis tanpa perangkat keras tambahan (adaptor USB CEC seperti Pulse-Eight + OTG + libcec); adaptor USB-C ke HDMI biasa hanya membawa video. Matter Casting (Keypad Input cluster) adalah saluran standar menjanjikan tetapi baru ada di Fire TV/Echo dan sedikit TV. Cloud (SmartThings) bisa jadi cadangan namun dilaporkan tidak andal untuk tombol navigasi.

### Cited Findings
- Dokumen CTS Android memuat adaptor CEC eksternal Pulse-Eight yang diatur dari komputer via `cec-client`; tidak ditemukan aplikasi Android yang memakainya atau adaptor USB-C HDMI yang meneruskan CEC dari HP — [AOSP CTS](https://android.googlesource.com/platform/cts/+/17751d69acca5d53b6aeaaf8818872dcd4a991f5/hostsidetests/hdmicec/cec_adapter.md); layanan HDMI-CEC Android ditujukan untuk perangkat TV/playback — [Android Source](https://source.android.com/docs/devices/tv/hdmi-cec)
- Output video USB-C memerlukan DP Alt Mode di HP — [Anker](https://www.anker.com/blogs/hubs-and-docks/how-to-use-usb-c-to-hdmi-android)
- Matter Casting: Keypad Input cluster (UP/DOWN/SELECT dll) dan Media Playback; peran player/client/content app; dukungan Amazon saat ini Matter 1.3 (upgrade ke 1.4 diharapkan) — [Amazon Developer](https://developer.amazon.com/docs/fire-tv/overview-of-matter-casting.html), [Matter Alpha](https://www.matteralpha.com/news/amazon-to-update-matter-casting-to-1-4-spec)
- SmartThings API untuk Samsung TV: butuh TV login akun Samsung dan token; menambah pemilihan input yang tak ada di API lokal; bergantung internet; laporan keypadInput/sendKey dan navigasi tidak berfungsi, status aktif kadang salah, koneksi bisa terlepas — [Homebridge Samsung Tizen](https://tavicu.github.io/homebridge-samsung-tizen/configuration/smartthings-api.html), [SmartThings Community](https://community.smartthings.com/t/keypadinput-sendkey-command-is-not-working-via-the-smartthings-api-for-samsung-smart-tv/295203), [ha-samsungtv-smart](https://github.com/ollo69/ha-samsungtv-smart/blob/master/docs/Smartthings.md)
- Protokol Android TV Remote v2 (dipakai app Google TV) hasil reverse-engineering: pairing TLS port 6467, kontrol port 6466 (satu postingan forum; verifikasi), butuh Android TV Remote Service v5+, tanpa ADB; Home Assistant mendukung resmi dan melaporkan masalah pairing — [Home Assistant](https://www.home-assistant.io/integrations/androidtv_remote), [androidtvremote2](https://github.com/tronikos/androidtvremote2), [SmartThings Community driver](https://community.smartthings.com/t/edge-generic-google-tv-android-tv-driver-control-any-google-tv-via-smartthings/310455)
- Google Home: dilaporkan tidak mengontrol input/volume TV pada kebanyakan model (satu blog) — [bestforandroid](https://bestforandroid.com/remote-control-apps/)

### Inferences
- CEC lewat dongle: layak hanya sebagai fitur lanjutan niche; tidak direkomendasikan untuk MVP.
- Wi-Fi Direct/Miracast: tidak ada sumber yang ditemukan bahwa keduanya membawa kontrol remote (Miracast adalah mirroring; UIBC jarang); anggap tidak layak.
- Matter: layak dipantau; belum jadi saluran umum.

### Gaps
- Tidak ada hasil untuk LG ThinQ API, Google Home/Assistant API dan Alexa untuk kontrol TV; Wi-Fi Direct/Miracast control; CEC phone-native (tidak terverifikasi).

## 3. Aplikasi remote kompetitor: fitur, model bisnis, keluhan, celah

### Takeaway
Aplikasi vendor (Google TV, SmartThings, LG ThinQ, Roku) gratis dan dianggap cukup untuk merk masing-masing; aplikasi universal (Peel, SURE, AnyMote) dikritik karena iklan/paywall. Data kuantitatif (unduhan, rating) tidak terverifikasi.

### Cited Findings
- Google TV app dinilai pilihan terbaik untuk Android/Google TV; SURE Universal dan Peel versi gratis punya iklan mengganggu (roundup April 2025); aplikasi vendor (SmartThings, LG ThinQ, Roku, Google Home) menangani kasus utama (tes Mei 2026) — [Eltima](https://mac.eltima.com/google-tv-remote-app/), [AirBeam](https://www.airbeam.tv/what-is-the-best-universal-tv-remote-app-in-2026/) (sumber vendor/afiliasi; bias mungkin)
- Daftar ringkas: SmartThings dan LG ThinQ gratis, suara dan guide, wajib satu jaringan; Roku dipuji suara dan keyboard cepat; AnyMote gratis berikon iklan, Premium $4,99/tahun, database IR besar; Mi Remote gratis tapi perlu IR blaster — [bestforandroid](https://bestforandroid.com/remote-control-apps/) (agregator; harga tidak diverifikasi di toko)
- Keluhan umum: terlalu banyak iklan, fitur dasar berbayar, paywall agresif (analisis ulasan satu app remote lain, bukan spesifik) — [AirDroid](https://www.airdroid.com/remote-control/tv-remote-app-for-android/), [Smart Remote Labs](https://smartremotelabs.github.io/blog/best-free-roku-remote-apps.html) (blog vendor; isi tidak terambil, 404 saat fetch)
- TV pra-2018 tanpa Wi-Fi tidak bisa pakai app jaringan — [bestforandroid](https://bestforandroid.com/remote-control-apps/)
- Roku Remote app disebut bersih tanpa iklan di tab remote — [Smart Remote Labs](https://smartremotelabs.github.io/blog/best-free-roku-remote-apps.html) (tidak terverifikasi)

### Inferences
- Celah: satu app gratis tanpa iklan yang menggabungkan jaringan (Android TV Remote v2, Roku ECP, Samsung/LG lokal), HID, dan IR, dengan transparansi izin dan tanpa akun.
- Peluang pembeda: fallback otomatis antar saluran, pairing yang andal, dan privasi (tanpa cloud).

### Gaps
- Jumlah unduhan, rating, ulasan Play Store/Reddit, kebijakan izin/privasi tiap app, dan fitur Peel/SURE/Mi Remote tidak terverifikasi (Play Store/Reddit tidak terambil).

## 4. Praktik terbaik UX remote dan fitur yang diminta

### Takeaway
Hampir tidak ada sumber primer yang ditemukan tentang UX best practice; yang terdokumentasi hanya fitur yang dipuji pada app vendor.

### Cited Findings
- Fitur yang disebut pada app vendor: suara/Bixby, panduan kanal, peluncur app, keyboard cepat — [bestforandroid](https://bestforandroid.com/remote-control-apps/)
- Fire TV/Android TV: app resmi menyediakan keyboard HP — [techpp ringkasan pencarian](https://techpp.com/2026/02/13/bluetooth-remote-app-smart-tv/) (halaman 403 saat fetch; hanya dari cuplikan)

### Inferences
- Fitur yang layak dipertimbangkan (belum diverifikasi permintaannya dari ulasan): touchpad, keyboard, suara, pintasan app, scene/makro, widget, Quick Settings tile, haptic.

### Gaps
- Tidak ada data permintaan pengguna (Reddit/ulasan) untuk widget, Quick Settings tile, scene/makro; perlu riset lanjutan.
