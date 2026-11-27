# Privasi, kebijakan Google Play, dan hukum untuk Byremote TV (Indonesia, per 27 November 2026)

Label: [V] terverifikasi dari sumber primer yang dibaca langsung; [K] kesimpulan/inferensi saya; [TV] tidak terverifikasi. Catatan ini informasi, bukan nasihat hukum.

## 1. Apakah Byremote TV (targetSdk 36) harus meminta izin jaringan lokal baru, dan kapan wajib bila targetSdk 37?

### Takeaway
Pada targetSdk 36 tidak perlu dan tidak boleh menambahkan ACCESS_LOCAL_NETWORK; akses LAN tetap implisit lewat INTERNET. Begitu targetSdk dinaikkan ke 37, akses LAN (mDNS/NSD, TCP/UDP ke IP lokal) diblokir default sampai izin runtime ACCESS_LOCAL_NETWORK diberikan, atau memakai picker NSD sistem.

### Cited Findings
- [V] Android 17 (API 37) stabil dirilis 16 Juni 2026 (pertama di Pixel; perangkat lain bergantung produsen). — [Android Developers Blog](https://android-developers.googleblog.com/2026/06/Android-17.html) (via hasil pencarian; tanggal juga di [Android 17 is Here](https://developer.android.com/blog/posts/android-17-is-here)). Catatan: Android Authority melaporkan 25 Juni; sumber berbeda ringan.
- [V] Mulai Android 17, perlindungan jaringan lokal diwajibkan untuk app yang menargetkan API 37+. Opt-in Android 16 (RESTRICT_LOCAL_NETWORK + NEARBY_WIFI_DEVICES) kini ditandai deprecated. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Tabel: Android 16 = target 36, izin sementara NEARBY_WIFI_DEVICES, akses LAN terbuka; Android 17 = target 37+, izin ACCESS_LOCAL_NETWORK, LAN diblokir default. Izin berada di grup NEARBY_DEVICES; jika pengguna sudah memberi izin lain di grup itu (mis. Bluetooth), tidak di-prompt ulang. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] App target <37 dengan INTERNET mendapat grant implisit ACCESS_LOCAL_NETWORK; dokumen menyatakan jangan menambahkan ACCESS_LOCAL_NETWORK ke manifest atau meminta saat runtime pada target SDK 36 atau lebih rendah. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Cakupan: TCP keluar/masuk, UDP unicast/multicast/broadcast kirim/terima semuanya butuh izin; berlaku di semua API jaringan (socket, OkHttp, Cronet); resolusi nama `.local` butuh izin; NsdManager terdampak. Pengecualian: DNS server lokal port 53, Output Switcher. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Jalur A (tanpa izin luas): NsdManager punya picker sistem (`DiscoveryRequest.FLAG_SHOW_PICKER`, `registerServiceInfoCallback`); koneksi ke IP yang didapat dari cara ini tidak butuh ACCESS_LOCAL_NETWORK. Jalur B: deklarasi + minta izin runtime, untuk kasus IoT/otomasi rumah yang butuh akses luas dan persisten. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Kegagalan: TCP biasanya timeout; UDP/penolakan umum berupa EPERM; NDK `android_getnetworkblockedreason()` mengembalikan `ANDROID_NETWORK_BLOCKED_REASON_LNP`. Ada mekanisme reset counter penolakan untuk meminta ulang izin. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Cara uji Android 16 (deprecated): `adb shell am compat enable RESTRICT_LOCAL_NETWORK <pkg>`, reboot; pulihkan dengan izin Nearby devices; nonaktifkan dengan `compat disable`. Pada opt-in itu API di luar proses app seperti NsdManager tidak terdampak. Panduan resmi untuk menguji target 37 selain menaikkan targetSdk: tidak ditemukan [TV]. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Halaman behavior changes Android 17 menegaskan: wajib bagi app target 37+, dua jalur (picker atau izin runtime). — [Behavior changes: apps targeting Android 17](https://developer.android.com/about/versions/17/behavior-changes-17)
- [V] Persyaratan target Play: app baru/update harus target API 36+ sebelum 31 Agustus 2026; perpanjangan sampai 1 November 2026 bisa diminta. — [Play target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
- [V] connectedDevice FGS: prasyarat salah satu dari izin manifest CHANGE_NETWORK_STATE, CHANGE_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, NFC, TRANSMIT_IR, atau izin runtime BLUETOOTH_CONNECT/ADVERTISE/SCAN, UWB_RANGING, atau UsbManager.requestPermission. Byremote sudah memenuhi lewat CHANGE_WIFI_MULTICAST_STATE dan TRANSMIT_IR. — [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [V] FGS dari latar belakang: dilarang untuk app target 12+ kecuali pengecualian (transisi dari UI terlihat, aksi pengguna di notifikasi/widget, dll.); FGS yang butuh izin while-in-use (mikrofon, kamera, lokasi) tidak bisa dibuat saat di latar belakang (SecurityException) pada target 14+. Tipe connectedDevice tidak butuh runtime while-in-use sendiri. — [FGS background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [V] Android 17 juga: ECH, CT default, background audio hardening (mengikat interaksi audio latar belakang, relevan hanya jika app memutar/fokus audio) untuk target 37. — [Behavior changes 17](https://developer.android.com/about/versions/17/behavior-changes-17)

### Inferences
- [K] Byremote TV memakai mDNS/NSD + TCP ke IP lokal, jadi pada target 37 tepat di wilayah yang diblokir. Rute pragmatis: tambahkan ACCESS_LOCAL_NETWORK + dialog rasional sebelum scan; atau (bila hanya ingin penemuan) pakai picker NSD. Picker membatasi pada satu perangkat per pilihan dan tidak cocok untuk daftar multi-TV serta jalur manual IP, jadi jalur B lebih mungkin cocok [K].
- [K] Pada target 36 (kondisi sekarang) tidak ada tindakan. Pengguna perangkat Android 17 tidak terdampak selama target <37 [V per tabel Legacy Apps]. Menaikkan ke 37 sebaiknya dijadwalkan terpisah dari rilis awal.
- [K] Jika pengguna menolak izin: UI harus menampilkan keadaan "izin jaringan lokal ditolak" dan tombol ke Pengaturan, bukan timeout membingungkan.
- [K] FGS connectedDevice Byremote tidak boleh dimulai dari receiver latar belakang tanpa pengecualian; mulai dari aksi pengguna/notifikasi.

### Gaps
- Tanggal akhir kapan Play mewajibkan target 37: tidak ditemukan; pola historis (target N+1 ke Agustus tahun berikutnya) hanya dugaan [TV].
- Timeout/pembatasan baru FGS connectedDevice di Android 16/17: halaman tipe FGS yang dibaca tidak menyebut timeout untuk connectedDevice (hanya mediaProcessing dan shortService); tidak ada perubahan Android 16/17 spesifik yang ditemukan [TV].
- Perilaku BLUETOOTH_CONNECT/SCAN dengan `neverForLocation` dan POST_NOTIFICATIONS tidak sempat diverifikasi dari dokumen resmi dalam sesi ini [TV]; pengetahuan umum: BLUETOOTH_SCAN dengan `usesPermissionFlags="neverForLocation"` menghindari kebutuhan lokasi, dan POST_NOTIFICATIONS runtime mulai API 33. Mohon dicek di developer.android.com/develop/connectivity/bluetooth/bt-permissions dan /develop/ui/views/notifications/notification-permission.
- Cara uji resmi target 37 di emulator/perangkat: tidak diverifikasi.

## 2. Bagaimana Data safety diisi untuk app tanpa server yang mengirim audio ke SpeechRecognizer sistem dan ke TV lokal?

### Takeaway
Definisi Play: "collection" = data dikirim keluar perangkat; data yang hanya diakses dan diproses di perangkat dan tidak pernah dikirim keluar tidak perlu diungkap. Tetapi form tetap wajib diisi dan kebijakan privasi wajib ditautkan, meski tidak ada data terkumpul. Audio via SpeechRecognizer sistem butuh penilaian hati-hati (lihat inferensi).

### Cited Findings
- [V] Setiap developer dengan app di Play, termasuk track closed/open/production, harus mengisi Data safety; hanya track internal testing yang dikecualikan. App yang tidak mengumpulkan data tetap wajib mengisi dan menautkan kebijakan privasi. — [Data safety form help](https://support.google.com/googleplay/android-developer/answer/10787469)
- [V] Collection = mengirim data pengguna keluar perangkat (termasuk lewat library/SDK dan webview yang dikendalikan app). Sharing = pemindahan data terkumpul ke pihak ketiga, termasuk ke app lain di perangkat. — [Data safety form help](https://support.google.com/googleplay/android-developer/answer/10787469)
- [V] Pengecualian: data yang hanya diakses/diproses di perangkat; data terenkripsi end-to-end yang tak bisa dibaca perantara termasuk developer. Pemrosesan ephemeral (hanya di memori, disimpan tidak lebih lama dari yang perlu) tetap dimasukkan ke respons form tetapi tidak ditampilkan di listing. — [Data safety form help](https://support.google.com/googleplay/android-developer/answer/10787469)
- [V] Transfer ke service provider yang memproses atas nama dan instruksi developer umumnya bukan "sharing"; transfer atas inisiatif pengguna yang diharapkan wajar juga dikecualikan. — [Data safety form help](https://support.google.com/googleplay/android-developer/answer/10787469)
- [V] Mikrofon termasuk data perangkat sensitif di kebijakan User Data: wajib in-app disclosure yang menonjol sebelum meminta izin dan persetujuan lewat tindakan afirmatif; form punya tipe data "Voice or sound recordings". — [User Data policy](https://support.google.com/googleplay/answer/10144311) (via ringkasan pencarian; teks kebijakan lengkap tidak dibaca langsung)
- [V] Review Play tidak memverifikasi akurasi Data safety; developer bertanggung jawab penuh. — [Google Play Data safety help](https://support.google.com/googleplay/answer/11416267) (via hasil pencarian)
- [V] Contoh pola kelas dunia: dokumentasi Google Home SDK menyebut SDK mengumpulkan otomatis data perangkat/aktivitas ke server log Google, tanpa opt-out, sehingga pengembang harus mencerminkannya di Data safety. Byremote tidak punya SDK semacam itu. — [Google Home data disclosure](https://developers.home.google.com/matter/apis/home/data-disclosure)

### Inferences
- [K] Data lokal (daftar TV, IP, kunci/sertifikat pairing, log) tidak keluar perangkat ke developer, jadi tidak "collected". Pengiriman ke TV di LAN adalah komunikasi yang diinisiasi pengguna ke perangkat pengguna sendiri (bukan pihak ketiga developer); pembacaan paling aman: tidak diungkap sebagai collected/shared, tetapi dijelaskan di kebijakan privasi.
- [K] Audio: SpeechRecognizer sistem dijalankan penyedia layanan suara perangkat (umumnya Google/produsen), bisa mengirim audio ke server mereka. Itu terjadi di luar kode Byremote, tetapi Play mendefinisikan collection untuk data yang ditransmisikan "oleh app", dan status SpeechRecognizer sistem sebagai service provider belum dijawab eksplisit. Opsi konservatif: jawab "tidak ada data dikumpulkan" disertai pernyataan di kebijakan privasi bahwa transkripsi dilakukan layanan pengenalan suara perangkat (pihak ketiga, bukan developer) dan teks hasil dikirim ke TV. Opsi lebih berhati-hati: nyatakan Audio "diproses ephemerally" bila memakai jalur yang audio-nya dikirim ke TV/ke layanan. Perlu keputusan dan, bila ragu, konfirmasi ke dukungan Play [TV].
- [K] Jika saluran suara mengirim audio mentah ke TV (protokol Android TV Remote v2), itu transfer ke perangkat pengguna sendiri, dimasukkan di kebijakan privasi sebagai "audio dikirim langsung ke TV Anda lewat jaringan lokal, tidak lewat server kami".
- [K] Pastikan prominent disclosure sebelum dialog RECORD_AUDIO, karena mikrofon sensitif.

### Gaps
- Teks eksplisit Play tentang SpeechRecognizer/on-device speech recognition: tidak ditemukan [TV].
- Teks lengkap kebijakan Permissions/User Data dan aturan khusus RECORD_AUDIO tidak dibaca langsung; hanya via ringkasan [TV].
- Isi halaman Data safety Google Home/Roku/SmartThings di listing Play tidak bisa diambil (halaman dinamis); hanya halaman developer SDK Google Home yang terverifikasi. Standar pengungkapan Roku/SmartThings: tidak terverifikasi [TV].

## 3. Kebijakan Play lain: FGS connectedDevice, akun baru, kebijakan privasi, target API, review

### Takeaway
Deklarasi FGS di Play Console wajib (target 14+), termasuk video yang menunjukkan pairing dan interaksi perangkat langsung di dalam app. Akun personal baru wajib closed test 12 tester x 14 hari sebelum produksi.

### Cited Findings
- [V] Deklarasi per tipe FGS di App content (Monitor and improve): deskripsi fungsi, dampak bagi pengguna jika ditunda/diinterupsi, tautan video, use case (preset/manual). Semua tipe FGS direview. — [FGS requirements](https://support.google.com/googleplay/android-developer/answer/13392821)
- [V] Use case connectedDevice "Continuous Data Transfer to an External Device" (Bluetooth, NFC, IR, USB, atau jaringan); video harus menunjukkan pairing/koneksi ke perangkat langsung di dalam app (setup in-app dan interaksi), bukan pengaturan sistem. Aktivitas otomatis/latar belakang umumnya tidak memenuhi syarat. — [FGS requirements](https://support.google.com/googleplay/android-developer/answer/13392821)
- [V] Akun personal dibuat setelah 13 November 2023: closed test dengan minimal 12 tester opt-in selama 14 hari berturut-turut sebelum apply production; review biasanya <= 7 hari. Pengecualian akun organisasi: tidak terkonfirmasi di halaman itu [TV]. — [Testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465)
- [V] Persyaratan target API: lihat bagian 1 (API 36 sebelum 31 Agustus 2026). — [Target API](https://support.google.com/googleplay/android-developer/answer/11926878)
- [V] Kebijakan privasi wajib ditautkan di app (dan di form Data safety) agar informasi Data safety tampil. — [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469)

### Inferences
- [K] Video demo FGS: rekam pairing TV dalam app, lalu tunjukkan notifikasi FGS dan remote tetap tersambung saat layar dikunci. Jelaskan dampak jika dihentikan: remote/suara terputus.
- [K] Hosting kebijakan privasi: URL publik HTTPS yang stabil (mis. GitHub Pages dari repo open source) cocok; persyaratan hosting spesifik Play (mis. tidak PDF) tidak diverifikasi [TV].

### Gaps
- Teks kebijakan RECORD_AUDIO khusus, detail proses review app, dan persyaratan hosting kebijakan privasi: tidak diverifikasi [TV].

## 4. Play Protect, Play Integrity, dan distribusi sideload

### Takeaway
Hal paling mendesak: sejak 30 September 2026, verifikasi developer Android berlaku di Indonesia; app non-Play di perangkat bersertifikat harus terdaftar oleh developer terverifikasi atau lewat "advanced flow" yang memberi gesekan. Ini mengubah rencana sideload untuk pengguna Indonesia.

### Cited Findings
- [V] Mulai 30 September 2026, perlindungan verifikasi developer berlaku di Brazil, Indonesia, Singapore, Thailand; app harus didaftarkan developer terverifikasi untuk dipasang di perangkat Android bersertifikat; global 2027. — [Android developer verification](https://developer.android.com/developer-verification/guides)
- [V] Jalur: Full distribution (verifikasi identitas, distribusi bebas), Limited distribution (tanpa verifikasi identitas, maksimal 20 perangkat, undangan), atau sideload tanpa registrasi lewat advanced flow. Langkah: akun Android Developer Console (bila di luar Play), verifikasi identitas, registrasi nama paket dengan APK yang ditandatangani kunci privat. Developer yang rilis lewat Play otomatis terdaftar. — [Android developer verification](https://developer.android.com/developer-verification/guides)
- [V] ADB tetap bisa untuk build/uji. Laporan menyebut advanced flow butuh setelan Developer options dan tunggu 24 jam [laporan sekunder]. — [Notebookcheck via ringkasan pencarian](https://www.notebookcheck.net/Google-implements-Android-s-new-mandatory-sideloading-rules-officially-in-four-countries.1415672.0.html)
- [V] Play Protect: peringatan "App Scan Recommended" saat app belum dikenal dan meminta izin sensitif/kode yang ditandai; "Send App for Security Check" bila app tidak dikenal Play Protect (appeal tidak menghapusnya); "App Compatibility Too Low" bila targetSdk >2 level di bawah API perangkat; app dari web/pesan/file manager yang meminta SMS, notification listener, atau accessibility diblokir di pasar tertentu. — [Play Protect warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance)
- [V] Praktik terbaik dari Google: izin minimal, target API baru, audit SDK, header APK valid, jangan salah set isAccessibilityTool. Banding klasifikasi PHA lewat formulir "Play Protect appeal" (butuh SHA-256 APK; hanya setelah memastikan patuh). — [Play Protect warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance); [PHA](https://developers.google.com/android/play-protect/potentially-harmful-applications)
- [V] Play Integrity: appLicensingVerdict UNLICENSED bila di-sideload; appRecognitionVerdict PLAY_RECOGNIZED/UNRECOGNIZED_VERSION; verdict app access risk dan Play Protect (NO_ISSUES, POSSIBLE_RISK bila Play Protect mati, MEDIUM/HIGH_RISK, dll.) hanya dievaluasi bila perangkat tepercaya dan app berlisensi Play. App access risk mendeteksi app lain yang bisa menangkap layar, overlay, atau mengontrol perangkat; ia dipakai oleh app yang memanggil API, bukan mengevaluasi app Anda. — [Integrity verdicts](https://developer.android.com/google/play/integrity/verdict)

### Inferences
- [K] Play Integrity tidak relevan untuk Byremote (tidak ada server). "App access risk" hanya jadi urusan pihak lain (mis. bank) yang melihat app Anda sebagai "UNKNOWN_*" bila di-sideload.
- [K] Praktik anti false positive sideload: tanda tangan konsisten, rilis dari kunci yang sama di Play dan sideload; izin minimal; hindari SMS/accessibility/notification listener; targetSdk terkini; tidak memakai SDK iklan/analitik; `dependenciesInfo` blok dimatikan (sudah dilakukan); R8 wajar; hash rilis dipublikasikan; unggah ke Play (closed testing) untuk membangun reputasi; ajukan banding bila diblokir.
- [K] Daftarkan package name dan kunci tanda tangan di Console segera, mengingat penegakan Indonesia sudah berlaku.

### Gaps
- Detail "Kirim untuk dipindai" (alur UI pengguna, apa yang dikirim): hanya ada penjelasan peringatan; mekanika dan waktu pemrosesan tidak diverifikasi [TV].
- Formulir banding menurut ringkasan pencarian: keputusan final tanpa balasan; sumber: [Play Protect appeals](https://support.google.com/googleplay/android-developer/contact/protectappeals) (hanya snippet).
- Sumber tentang reputasi berbasis tanda tangan/jumlah unduhan: tidak ditemukan [TV].

## 5. UU PDP Indonesia (UU 27/2022) untuk app dengan data hanya di perangkat

### Takeaway
Data seperti nama TV dan IP lokal berdiri sendiri bukan data pribadi yang jelas; mereka menjadi relevan bila dapat dikaitkan ke orang. Karena developer tidak menerima data, ia kemungkinan bukan Pengendali atas data di perangkat pengguna; namun jika ada pemrosesan oleh developer (mis. laporan bug dengan log), kewajiban Pengendali berlaku. Bukan nasihat hukum.

### Cited Findings
- [V] Pasal 1 angka 1: Data Pribadi = data tentang orang perseorangan yang teridentifikasi atau dapat diidentifikasi, langsung atau tidak langsung. Angka 4 Pengendali = pihak yang menentukan tujuan dan mengendalikan pemrosesan; angka 5 Prosesor = pihak yang memproses atas nama Pengendali. — [Teks UU 27/2022 (Wikisource)](https://id.wikisource.org/wiki/Undang-Undang_Republik_Indonesia_Nomor_27_Tahun_2022); salinan resmi: [JDIH Kemenkeu PDF](https://jdih.kemenkeu.go.id/download/46c17b53-4a45-411c-9b76-c6799e5769fc/UU_Nomor_27_Tahun_2022%20Perlindungan%20Data%20Pribadi.pdf)
- [V] Pasal 2: berlaku bagi pemrosesan di Indonesia dan di luar bila berakibat hukum di Indonesia atau terhadap WNI; tidak berlaku bagi pemrosesan oleh orang perseorangan dalam kegiatan pribadi atau rumah tangga. MK (putusan 14 April 2023) menolak uji materi Pasal 2 ayat (2); kegiatan pribadi/rumah tangga bersifat personal, nonkomersial, nonprofesional. — [Hukumonline](https://www.hukumonline.com/berita/a/mk--uu-pdp-lindungi-pemrosesan-data-privat-bersifat-nonkomersil-lt6454b8bc84511/)
- [V] Pasal 4: data umum mencakup nama lengkap, dll.; data spesifik mencakup biometrik, data anak, kesehatan, dll. — [Teks UU](https://id.wikisource.org/wiki/Undang-Undang_Republik_Indonesia_Nomor_27_Tahun_2022)
- [V] Pasal 20: Pengendali wajib memiliki dasar pemrosesan; Pasal 21: informasi saat persetujuan (tujuan, jenis data, retensi, hak). Pasal 46: pemberitahuan kegagalan PDP tertulis paling lambat 3x24 jam. Pasal 53: DPO untuk kondisi tertentu (layanan publik, pemantauan skala besar, data spesifik skala besar). Pasal 5-15: hak subjek (informasi, koreksi, akses/salinan, penghapusan, tarik persetujuan, keberatan atas keputusan otomatis, dll.). Pasal 74: masa transisi 2 tahun sejak diundangkan. — [Teks UU](https://id.wikisource.org/wiki/Undang-Undang_Republik_Indonesia_Nomor_27_Tahun_2022)

### Inferences
- [K] Nama TV (mis. "TV Ruang Tamu") dan IP privat bisa menjadi data yang "dapat diidentifikasi" hanya jika digabung dengan pengguna tertentu. Karena tidak keluar perangkat dan developer tidak memegangnya, posisi paling wajar: developer tidak menentukan tujuan/cara pemrosesan atas data itu di server, jadi tidak ada pemrosesan oleh developer [K, perlu telaah ahli].
- [K] Pengecualian pribadi/rumah tangga berlaku bagi pengguna perseorangan, bukan bagi developer yang mendistribusikan app secara publik; jangan bergantung padanya untuk developer.
- [K] Bila fitur ekspor/bagikan log atau laporan bug ditambahkan, developer atau pengguna yang mengirim ke developer menimbulkan pemrosesan oleh developer: butuh dasar (persetujuan eksplisit), minimisasi, redaksi IP/nama, kanal hak subjek, dan prosedur insiden.
- [K] Praktik aman: kebijakan privasi dalam Bahasa Indonesia yang menyatakan tidak ada pengumpulan, daftar data lokal, izin dan tujuannya, cara menghapus data (hapus TV/Hapus data app), kontak.

### Gaps
- Peraturan Pemerintah pelaksana UU PDP dan status lembaga PDP per November 2026: tidak diteliti [TV].
- Penerapan UU PDP pada developer app offline/lokal: tidak ada sumber otoritatif ditemukan [TV].
- GDPR (kerangka: data di perangkat tanpa akses developer umumnya di luar peran controller; household exemption Art. 2(2)(c)) dan COPPA: tidak diteliti dari sumber dalam sesi ini [TV]. Periksa gdpr-info.eu/art-2-gdpr dan ftc.gov COPPA FAQ. Catatan: Data safety dan Families Policy Play berlaku bila target audiens anak; sebaiknya tandai app bukan untuk anak.

## 6. Standar pengungkapan app sejenis (Google Home, Roku, SmartThings)

### Takeaway
Tidak terverifikasi dari halaman listing/privasi mereka (tidak bisa diambil). Hanya pola tidak langsung dari dokumentasi Google Home yang terverifikasi.

### Cited Findings
- [V] Google Home SDK mencantumkan kategori Device data, App activity, Client app metadata; pengiriman terenkripsi ke server log; tanpa identifier yang dapat dilacak; tidak bisa opt-out; developer disarankan memetakan ke tipe data Play. — [Google Home data disclosure](https://developers.home.google.com/matter/apis/home/data-disclosure)

### Inferences
- [K] Diferensiasi Byremote: pernyataan eksplisit "tanpa akun, server, iklan, analitik" dan tabel izin-tujuan adalah klaim yang bisa diverifikasi karena open source.

### Gaps
- Roku dan SmartThings (privasi, Data safety): tidak diperiksa [TV]. Google Home app Data safety listing: tidak bisa diambil [TV].
