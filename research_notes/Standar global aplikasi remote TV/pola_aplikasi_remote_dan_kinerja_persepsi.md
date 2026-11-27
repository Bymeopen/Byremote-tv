# Pola aplikasi remote TV dan standar kinerja persepsi (per 27 November 2026)

Label: [V] terverifikasi dari halaman primer yang dibaca; [K] dilaporkan ringkasan hasil pencarian/komunitas/pihak ketiga (kurang kuat); [TV] tidak terverifikasi / tidak ditemukan; [Opini] inferensi peneliti. Tidak ada angka unduhan/rating yang dicantumkan.

## 1. Susunan layar dan hierarki kontrol

### Takeaway
Bukti primer yang berhasil dibaca tentang tata letak sangat terbatas: halaman bantuan resmi lebih banyak membahas pairing daripada tata letak tombol. Konvensi paling kuat yang terdukung adalah D-pad (atas/bawah/kiri/kanan/pilih) sebagai inti navigasi TV, ditambah suara, keyboard ponsel, dan touchpad sebagai pelengkap. Detail urutan baris tombol per aplikasi tidak terverifikasi.

### Cited Findings
- [V] Android TV/Google TV: TV mengandalkan D-pad (atas, bawah, kiri, kanan, pilih) dan UI harus memberi umpan balik "instan dan jelas" saat tombol ditekan — [Android Design for TV](https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv)
- [V] Jarak pandang rata-rata TV 3 m (10 ft); kontrol kompleks tidak cocok untuk pengalaman bersandar — [Android Design for TV](https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv)
- [V] TV adalah perangkat bersama (komunal) di rumah — [Android Design for TV](https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv)
- [K] Aplikasi Fire TV: bantuan Amazon menyebut D-pad untuk navigasi/memilih, pencarian teks atau suara dari aplikasi ponsel; halaman itu lama dan tidak ada artikel "swipe pad" khusus — [Amazon Fire TV app help](https://www.amazon.com/gp/help/customer/display.html?nodeId=TtFD0BwFHKhHZfPjTA)
- [K] Roku mobile app: remote penuh, keyboard ponsel untuk pencarian/sandi/Wi-Fi, touchpad layar, Private Listening via headphone ponsel (hingga 4 pendengar), voice search (EN di US/UK/CA, ES di MX/US) — [Roku mobile app](https://www.roku.com/mobile-app), [Roku voice](https://support.roku.com/en-ca/article/voice-search-control-instructions-for-streaming-devices)
- [V] Apple TV Remote (Control Center): ditambahkan lewat Control Center > Add a Control > Remote (iOS 17 ke bawah: Settings > Control Center) — [Apple Support 108778](https://support.apple.com/en-us/108778)
- [V] Tombol volume fisik iPhone/iPad hanya mengontrol volume Apple TV bila Apple TV disetel dengan HomePod/soundbar/speaker AirPlay; selain itu pakai remote TV — [Apple Support 108778](https://support.apple.com/en-us/108778)
- [V] Keycode standar Android: KEYCODE_DPAD_UP/CENTER, BACK, HOME, MENU, VOLUME_UP, VOLUME_MUTE, MUTE, MEDIA_PLAY_PAUSE, MEDIA_REWIND, MEDIA_FAST_FORWARD, TV_POWER, CHANNEL_UP, TV_INPUT, KEYCODE_0..9 (nilai 7..16) — [KeyEvent reference](https://developer.android.com/reference/android/view/KeyEvent)

### Inferences
- [Opini] Konvensi yang aman diikuti: D-pad cincin + OK di tengah, Back/Home/Menu tepat di bawahnya, volume/mute dan Power terpisah; ini sejajar dengan remote fisik dan keycode standar, sehingga tidak ada pembelajaran ulang. Posisi tepat Power/Input per aplikasi tidak bisa dipastikan dari sumber yang dibaca.

### Gaps
- Tata letak baris tombol persis (urutan, posisi Power/Mute/Input) di Google TV, Apple, Roku, SmartThings, ThinQ, Mi Remote: tidak ditemukan sumber primer; perlu pengamatan langsung aplikasi/tangkapan layar toko.
- Halaman Google "Use your phone as the remote" yang dibaca tidak membahas swipe/touchpad, suara, atau tombol volume ponsel — [Google Help 6122465](https://support.google.com/androidtv/answer/6122465).
- Xiaomi Mi Remote, Amazon swipe pad, LG ThinQ remote layout: tidak tertelusuri.

## 2. Pairing, penemuan perangkat, dan penanganan gagal

### Takeaway
Pola umum: ponsel dan TV harus di jaringan Wi-Fi yang sama; kode/PIN ditampilkan di TV lalu dimasukkan di ponsel; jalan keluar standar adalah cek jaringan, restart TV, dan (Roku) sambung manual lewat IP. Pesan galat spesifik jarang didokumentasikan resmi.

### Cited Findings
- [V] Google TV app: Connect TV (kanan bawah) > pilih perangkat > masukkan kode di layar TV > Pair; ponsel harus di Wi-Fi sama — [Google Help 6122465](https://support.google.com/androidtv/answer/6122465)
- [V] Jalan keluar Google: bandingkan SSID di TV (Settings > Network & Accessories > Network > Advanced > Network status) dengan ponsel; cabut daya TV 10 detik lalu setel ulang remote virtual — [Google Help 6122465](https://support.google.com/androidtv/answer/6122465)
- [K] Tips pihak ketiga: TV tidur mungkin tidak menampilkan kode; jaringan tamu/terisolasi menghalangi penemuan; iPhone perlu izin Local Network — [rs.ltd (pihak ketiga)](https://rs.ltd/apps/remote-control-tv/troubleshooting/android-tv-pairing-code-not-appearing/), hasil pencarian Google/TCL: [TCL support](https://support.tcl.com/us-androidtv-troubleshooting/unable-to-connect-the-android-tv-remote-control-app-to-your-tv-120)
- [K] Roku (komunitas/FAQ): pastikan jaringan sama (juga band 2.4/5 GHz dilaporkan), "Connect manually" dengan IP dari Settings > Network > About, izin Local Network iOS 14+, restart Roku/ponsel/router tunggu 3 menit, hindari subnet ganda/jaringan tamu — [Roku FAQ](https://wwwimg.roku.com/mobile/faq.html), [Roku community](https://community.roku.com/t5/Roku-Mobile-App/IP-Address-issues/m-p/534600)
- [K] Samsung SmartThings: Wi-Fi sama + akun Samsung sama; PIN tampil di TV; kegagalan registrasi bila router sudah 10 perangkat; perbarui aplikasi/firmware; cek TV didukung — [Samsung support](https://www.samsung.com/uk/support/apps-services/what-to-do-when-the-smartthings-app-fails-to-add-my-tv/)
- [K] LG ThinQ: dukungan router 2.4 GHz saja (halaman untuk peralatan rumah tangga, tidak khusus TV) — [LG support](https://lg.com/us/support/help-library/lg-thinq-appliance-connection-troubleshooting--20152216855767)
- [V] Apple: TV pintar harus ditambahkan ke aplikasi Home dan diberi ruangan; versi regional artikel berbeda soal Apple TV generasi 3 — [Apple Support 108778](https://support.apple.com/en-us/108778)
- [K] Thread komunitas Apple melaporkan kegagalan berulang di iOS 18/iOS 26; tidak ada perbaikan resmi — [Apple Discussions](https://discussions.apple.com/thread/255874571)

### Inferences
- [Opini] Pola layar gagal temu yang selaras industri: (1) cek Wi-Fi sama, (2) TV hidup/tidak standby, (3) izin jaringan lokal, (4) input IP manual, (5) restart. Kode 6 karakter di Byremote sejalan dengan model "kode di layar TV".

### Gaps
- Teks galat harfiah di aplikasi Google/Apple/Roku/Samsung/LG tidak ditemukan; hanya langkah bantuan.
- Panduan resmi Roku dibaca via ringkasan pencarian, bukan halaman penuh.

## 3. Volume, haptik, umpan balik

### Takeaway
Dokumen resmi memberi dasar untuk haptik tombol (klik jelas, tekan lebih kuat dari lepas, hemat). Perilaku tombol volume fisik ponsel hanya terdokumentasi untuk Apple (bersyarat).

### Cited Findings
- [K] Android: haptik "less is more"; efek "clear" untuk peristiwa diskret seperti tombol, meniru klik fisik; pakai HapticFeedbackConstants — [Haptics design principles](https://developer.android.com/develop/ui/views/haptics/haptics-principles)
- [K] AOSP: klik = tekan lalu lepas; energi tekan harus lebih tinggi dari lepas — [AOSP haptics UX](https://source.android.com/docs/core/interaction/haptics/haptics-ux-design)
- [V] Volume fisik iPhone mengontrol Apple TV hanya dengan speaker AirPlay — [Apple Support 108778](https://support.apple.com/en-us/108778)
- [V] Android TV: umpan balik tombol harus instan dan jelas — [Android Design for TV](https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv)

### Inferences
- [Opini] Mengambil alih tombol volume fisik ponsel di aplikasi remote adalah fitur nilai tinggi untuk eyes-free, tetapi sumber resmi yang dibaca tidak mengonfirmasi bahwa Google/Roku/Samsung menyediakannya.

### Gaps
- Pola haptik spesifik aplikasi remote, kontrol dari layar kunci, tekstur tombol: tidak ditemukan sumber (halaman Roku: tidak ada konfirmasi widget layar kunci).

## 4. Fitur lanjutan (makro, widget, tile, notifikasi, multi-TV)

### Takeaway
Hanya Apple (Control Center) yang terkonfirmasi sebagai titik masuk cepat; fitur lain tidak terverifikasi dari sumber primer.

### Cited Findings
- [V] Apple TV Remote berada sebagai kontrol di Control Center (akses cepat tanpa membuka aplikasi) — [Apple Support 108778](https://support.apple.com/en-us/108778)
- [K] Roku Private Listening sebagai fitur lanjutan — [Roku mobile app](https://www.roku.com/mobile-app)
- [K] Alexa/Fire TV: perintah suara memetakan "scroll/select" ke peristiwa D-pad dan select — [Amazon developer](https://developer.amazon.com/docs/fire-tv/voice-scrolling-and-selection.html)

### Gaps
- Makro/scene SmartThings/ThinQ, Quick Settings tile Android, notifikasi kontrol, multi-TV/ruangan: tidak ditemukan sumber yang cukup.

## 5. Standar kinerja persepsi

### Takeaway
Ambang terdukung: 0,1 s = terasa instan (Nielsen); respons RAIL 100 ms dengan pemrosesan input <=50 ms dan frame <=16 ms (target 10 ms). Latensi IR p50 76 ms Byremote berada di bawah 100 ms, tetapi sumber ini adalah latensi UI web, bukan latensi remote TV end-to-end [Opini].

### Cited Findings
- [V] Nielsen: 0,1 s batas "bereaksi seketika"; 1,0 s batas alur pikir tak terputus; 10 s batas perhatian — [NN/g](https://www.nngroup.com/articles/response-times-3-important-limits/)
- [V] RAIL: selesaikan transisi dari input pengguna dalam 100 ms (proses input dalam 50 ms); frame maksimum 16 ms, target 10 ms; idle 50 ms — [web.dev RAIL](https://web.dev/articles/rail)
- [V] RAIL memuat bahwa pada ~1000 ms pengguna kehilangan fokus tugas — [web.dev RAIL](https://web.dev/articles/rail)
- [V] Android menyediakan getKeyRepeatTimeout (jeda sebelum ulang pertama), getKeyRepeatDelay (jeda antar ulang), getLongPressTimeout, getTapTimeout, getPressedStateDuration; dokumen API tidak menyebut nilai default — [ViewConfiguration](https://developer.android.com/reference/android/view/ViewConfiguration)
- [V] KeyEvent: tahan tombol mengirim ACTION_DOWN awal lalu ACTION_DOWN dengan repeatCount > 0, lalu ACTION_UP — [KeyEvent reference](https://developer.android.com/reference/android/view/KeyEvent)
- [K] Komit AOSP memakai 500 ms hardcode dengan TODO ke getLongPressTimeout; timeout ulang pertama default mengikuti long-press — hasil pencarian ViewConfiguration/AOSP ([gitlab.e.foundation commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/093ea92aa25ada691c9c3913e7c93a3d447306cb)); nilai 500 ms perlu diverifikasi di sumber AOSP

### Inferences
- [Opini] Jeda awal tekan-tahan sekitar 400-500 ms (selaras long-press Android) dan interval ulang puluhan hingga ratusan ms adalah titik awal wajar; angka spesifik interval ulang remote fisik/aplikasi tidak terdukung sumber.
- [Opini] Debounce tidak punya sumber di sini; gunakan umpan balik visual/haptik <100 ms pada sentuhan agar terasa instan walau IR memakan 76 ms.

### Gaps
- Makalah HCI latensi (ACM/IEEE) tidak diambil. Interval ulang remote fisik (NEC/RC5 repeat), debouncing: [TV].
- Nilai persis DEFAULT_LONG_PRESS_TIMEOUT dan KEY_REPEAT_DELAY: [TV].

## 6. Keluhan pengguna dan praktik terbaik

### Takeaway
Dua keluhan berulang dalam ulasan/forum: iklan dan koneksi terputus. Bukan studi kuantitatif.

### Cited Findings
- [K] Ulasan aplikasi remote pihak ketiga mengeluhkan iklan yang menyela dan langganan berbayar — [Justuseapp LG remote reviews](https://justuseapp.com/en/app/1457468797/remote-control-for-lg/reviews)
- [K] Koneksi putus saat ponsel tidur atau berganti aplikasi; harus sambung ulang — [Roku community](https://community.roku.com/discussions/tv-and-players/roku-app-remote-keeps-disconnecting-to-the-roku-device/1052724)
- [K] Iklan di aplikasi pabrikan: keluhan iklan di aplikasi SmartThings — [SmartThings community](https://community.smartthings.com/t/add-a-3k-samsung-tv-to-smartthings-and-you-get-adds-in-the-mobile-app/163212)
- [K] Roku: pembaruan aplikasi dilaporkan memutus remote — [Roku community](https://community.roku.com/discussions/tv-and-players/roku-mobile-app-not-connecting-after-an-app-update/1077335/replies/1078367)

### Inferences
- [Opini] Praktik: tanpa iklan di layar Remote, sambung ulang otomatis diam-diam, banner terputus yang jelas dengan satu tombol "Sambung ulang". Keterbatasan: ulasan swapilih dan bias ke yang kecewa.

### Gaps
- Tidak ada angka kuantitatif keluhan; jangan mengutip rating/unduhan.

## 7. Pedoman platform

### Takeaway
Gunakan keycode Android standar dan prinsip "umpan balik instan dan jelas" dari Google; dokumen /design/ui/tv yang diambil bersifat umum.

### Cited Findings
- [V] Keycode standar tersedia (lihat bagian 1) — [KeyEvent](https://developer.android.com/reference/android/view/KeyEvent)
- [V] Prinsip D-pad dan 10-ft UI — [Android Design for TV](https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv)

### Gaps
- Panduan "Remote control" lebih rinci dan konvensi HDMI-CEC tidak dibaca (halaman Google/CEC tidak tertelusuri). Konvensi Android TV Remote Service v2 (protokol pairing) tidak diverifikasi.
