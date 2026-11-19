# Pembanding antarmuka aplikasi remote TV (visual dan ergonomi)

Catatan: riset ini dibatasi ~10 pemanggilan alat. Tidak ada tangkapan layar yang bisa dilihat langsung; semua deskripsi layout berasal dari halaman teks. Ukuran dp aplikasi pesaing TIDAK terdokumentasi di sumber manapun yang ditemukan.

## Pola layout dominan, apa yang di atas/bawah, apa yang disembunyikan

### Takeaway
Pola umum: satu permukaan navigasi utama (touchpad swipe atau D-pad, bisa ditukar) dengan sedikit tombol di sekitarnya; kontrol sekunder (angka/warna, pengaturan, suara privat) disembunyikan di balik ikon/sheet. Hampir semua menyediakan dua mode navigasi (swipe vs D-pad).

### Cited Findings
- Google Home 2.46 (Nov 2021) memperkenalkan remote Android/Google TV hanya dengan swipe (geser untuk navigasi, ketuk untuk memilih); D-pad ditambahkan di 2.47.10 (Des 2021) dan harus diaktifkan manual lewat menu tiga titik "D-pad control" — [Android Police](https://www.androidpolice.com/google-home-gets-its-own-android-tv-remote-but-its-lacking-some-features/), [9to5Google](https://9to5google.com/2021/12/10/google-home-2-47-10-adds-d-pad-controls-to-android-tv-google-tv-remote/)
- Remote di aplikasi Google TV (redesain Des 2021): tampilan umum tetap, UI "sedikit lebih gelap", mendukung gesture dan D-pad; pemilih perangkat dipindah ke bagian bawah layar dengan tombol bulat/rounded yang lebih besar, satu per perangkat Android TV di jaringan (penulis hanya melihat 4 perangkat dari 5) — [9to5Google](https://9to5google.com/2021/12/13/google-tv-app-remote-design-update/)
- SmartThings (panduan TV 2024): kartu remote berisi Power, VOL (naik/turun/mute), CH (kanal/Guide); geser kiri pada VOL/CH menampilkan aplikasi/program/input; tombol Back (kiri bawah), Home, ikon Vision AI Companion, mikrofon Bixby (kanan bawah); satu tombol kotak/4 panah menukar touchpad dan tombol arah; ikon "123" (kanan atas) membuka pad angka dan warna — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)
- SmartThings touchpad: geser ke segala arah untuk navigasi, ketuk sekali memilih, ketuk dua kali kembali — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)
- SmartThings: tombol remote dapat diedit (Edit, ikon minus merah untuk menghapus, tambah opsi); "Remote options" mengubah tema, getar (vibration), dan mode aksesibilitas. Fitur/layout bervariasi menurut versi app, model remote, dan model TV — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)
- Apple TV Remote di Control Center: area sentuh (touch area) sebagai permukaan utama; geser untuk menggeser sorotan, ketuk untuk memilih, tahan untuk opsi tambahan, geser berulang cepat untuk menggulir daftar panjang. Ditambahkan lewat Settings > Control Center — [Apple Support](https://support.apple.com/en-qa/guide/tv/atvb701cadc1/15.0/tvos)
- Roku mobile: dua mode, "Swipe Gestures" dan "Button Pad", dipilih lewat ikon gerigi di kanan atas layar remote; ada ikon mikrofon (suara), keyboard, dan tombol headphone di bawah D-pad untuk private listening — [Cord Cutters News](https://cordcuttersnews.com/roku-makes-a-major-update-to-how-you-control-your-roku-tvs-players-with-its-mobile-app/), [Roku blog](https://www.roku.com/blog/3-cool-things-you-can-do-with-the-roku-mobile-app)
- LG ThinQ: kontrol di app disebut setara fungsi pointer dan tombol panah Magic Remote; beberapa model tidak mendukung — [LG Support](https://www.lg.com/us/support/help-library/tv-lg-tv-plus-remote-app-faq-CT10000018-20151116408158)

### Inferences
- Hierarki dominan (inferensi dari deskripsi teks, bukan tangkapan layar): perangkat/TV terpilih di atas atau bawah, permukaan navigasi di tengah, baris Back/Home/mic di bawah, power di pojok atas, angka/warna dan pengaturan di balik ikon.
- Kemampuan menukar swipe/D-pad (Google, Samsung, Roku) menandakan tidak ada satu mode yang cocok untuk semua; pilihan default dan penyimpanan preferensi penting.
- Kustomisasi tombol dan opsi getar/tema ala SmartThings adalah pola yang bisa ditiru.

### Gaps
- Tata letak piksel aktual, urutan atas-bawah pasti Google Home/ThinQ/Roku saat ini: tidak ditemukan halaman resmi yang merinci; Roku sendiri bertentangan soal mode default (Cord Cutters: swipe default; komunitas Roku: pengguna melaporkan swipe hilang/bermasalah, tanggal tidak jelas).
- Desain ThinQ khusus remote: hanya manual umum yang ditemukan.

## Ukuran/proporsi tombol dan jumlah tombol terlihat

### Takeaway
Tidak ada dokumentasi dp resmi dari aplikasi pesaing. Satu-satunya angka bersumber adalah pedoman platform: target sentuh minimum 48dp (Android), 44pt (Apple).

### Cited Findings
- Android: elemen interaktif minimal 48dp x 48dp; ikon visual boleh lebih kecil dengan padding mengisi target 48dp. Material: 48dp harus jadi default (kecuali produk iOS); komponen berkepadatan tinggi tidak memenuhi aksesibilitas dan harus opt-in — [Google Accessibility Help](https://support.google.com/accessibility/android/answer/7101858), [Material Design density](https://material.io/design/layout/applying-density.html)
- WCAG 2.2 AA (SC 2.5.8) minimum 24 CSS px; Apple 44pt — dari ringkasan hasil pencarian: [Android developers accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps)
- Google TV redesain: tombol pemilih perangkat "lebih besar, rounded" (relatif, tanpa angka) — [9to5Google](https://9to5google.com/2021/12/13/google-tv-app-remote-design-update/)
- Jumlah kontrol SmartThings layar pertama (dari daftar teks): sekitar 8 kontrol utama (Power, VOL, CH, Back, Home, AI, mic, toggle mode) plus area touchpad/D-pad; angka dihitung dari deskripsi, bukan dari gambar — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)

### Inferences
- Target aman untuk Byremote: tombol minimum 48dp, tombol utama (OK, volume) lebih besar; ukuran "besar" yang dikeluhkan lebih mungkin berasal dari proporsi dan kepadatan daripada melanggar 48dp.
- Jumlah kontrol layar pertama pesaing sekitar 8 sampai 12 (inferensi); angka ini hipotesis, perlu diverifikasi dengan tangkapan layar nyata.

### Gaps
- Ukuran dp D-pad/touchpad, radius sudut, tipografi, rasio D-pad terhadap lebar layar pesaing: tidak terdokumentasi; jangan dipakai sebagai fakta.
- Warna/kontras dan token spesifik pesaing: tidak ditemukan.

## Hal yang membuat terasa modern (kontras tonal, bentuk, ikon, gerak, haptic)

### Takeaway
Bukti bersumber terbatas: UI gelap, tombol rounded, ikon alih-alih teks, opsi getar/tema/aksesibilitas. Selebihnya inferensi.

### Cited Findings
- Redesain Google TV: UI sedikit lebih gelap, tombol rounded lebih besar — [9to5Google](https://9to5google.com/2021/12/13/google-tv-app-remote-design-update/)
- SmartThings menyediakan opsi tema, getar, dan mode aksesibilitas di Remote options — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)
- Apple: gestur (geser, ketuk, tahan) menggantikan tombol arah di iPhone — [Apple Support](https://support.apple.com/en-qa/guide/tv/atvb701cadc1/15.0/tvos)

### Inferences
- "Modern" kemungkinan berasal dari permukaan navigasi tunggal, sedikit label teks (ikon), bentuk membulat, kontras tonal (permukaan gelap bertingkat), dan haptic pada setiap tekan. Ini inferensi umum, bukan klaim sumber.

### Gaps
- Tidak ada sumber resmi tentang tipografi, motion, atau spesifikasi haptic untuk app-app ini.

## Onboarding, pencarian TV, dan jalan keluar bila TV tidak ditemukan

### Takeaway
Pairing umumnya: perangkat dan TV di Wi-Fi yang sama, pilih TV dari daftar, masukkan PIN/kode di TV. Jalan keluar kegagalan paling lemah di banyak app.

### Cited Findings
- SmartThings: ponsel dan TV satu Wi-Fi; + > Add device > pindai QR atau cari perangkat sekitar > pilih TV > masukkan PIN dari layar TV > selesai — [Samsung Support](https://www.samsung.com/hk_en/support/tv-audio-video/controlling-a-2024-samsung-smart-tv-with-the-smartthings-app-mobile-remote)
- LG: ponsel dan TV harus di jaringan sama; untuk Wi-Fi disebut 2.4 GHz yang sama — [LG Support](https://www.lg.com/us/support/help-library/tv-lg-tv-plus-remote-app-faq-CT10000018-20151116408158)
- Google Home: pemilih perangkat menampilkan TV di jaringan; pada uji penulis 1 dari 5 TV tidak muncul — [9to5Google](https://9to5google.com/2021/12/13/google-tv-app-remote-design-update/)
- Mode jaringan: jaringan sama dibutuhkan; laporan ulasan menyebut IR blaster hanya ada di ponsel tertentu dan iPhone tidak punya; app universal beralih dari fokus IR ke Wi-Fi — [ulasan App Store (agregasi)](https://apps.apple.com/app/id1644910903), [Kimola](https://kimola.com/reports/unlock-insights-universal-remote-app-user-feedback-analysis-app-store-us-145453)

### Inferences
- Jalan keluar yang layak: pemindaian ulang, input IP manual, pairing kode, dan petunjuk "satu Wi-Fi" yang eksplisit. Pesaing resmi tampak tidak menampilkan jalan keluar ini dalam panduan teksnya (belum diverifikasi visual).

### Gaps
- Alur layar-demi-layar pairing Google/Roku/Apple di app: tidak ditemukan sumber rinci.
- Cara pesaing menangani pilihan IR/Bluetooth/Wi-Fi dalam satu UI: tidak terdokumentasi dalam hasil.

## Keluhan pengguna pada aplikasi remote yang terasa jadul/besar

### Takeaway
Keluhan terdokumentasi lebih soal iklan, paywall, dan gagal terhubung daripada ukuran; keluhan "besar/jadul" tidak ditemukan secara eksplisit.

### Cited Findings
- Iklan paling sering dikeluhkan: video layar penuh yang mengganggu aksi cepat; laporan iklan muncul tiap ~8 detik di sebagian app remote Roku — [Unstar (agregasi ulasan)](https://unstar.app/blog/roku-app-wont-connect-to-tv-cant-find-device-reviews-2026), [ulasan App Store](https://apps.apple.com/app/id1644910903)
- "Tidak bisa menemukan TV" walau sudah terhubung; paywall mengunci fitur dasar seperti volume — [ulasan App Store](https://apps.apple.com/app/id1644910903)
- SmartThings: laporan touchpad/number pad gagal, kursor bergerak tapi tidak bisa klik; solusi sementara relaunch app (tanggal tidak jelas) — [SmartThings Community](https://community.smartthings.com/t/smartthings-app-tv-remote-control/193364)
- Roku: pengguna kesal karena opsi swipe hilang/tidak berfungsi — [Roku Community](https://community.roku.com/t5/Features-settings-updates/Roku-Mobile-app-new-layout/m-p/1002186)

### Inferences
- Bagi Byremote, tanpa iklan/paywall, respons cepat, dan pemulihan koneksi yang jelas bisa menjadi pembeda. Kesan jadul/besar tampaknya soal proporsi, kepadatan, dan gaya tombol; ini hipotesis yang tidak dikonfirmasi ulasan.

### Gaps
- Tidak menemukan thread Reddit (r/AndroidTV, r/googletv) yang relevan; sebagian sumber ulasan (marlvel.ai, onclarity, pages.dev) dibuang karena ringkasan AI. Aplikasi pihak ketiga ber-rating tinggi tidak dianalisis mendalam (belum ada data per-app yang andal).
- Sebagian sumber 2021; sedikit data 2024-2026 (hanya panduan Samsung 2024 dan Apple tvOS 15 ke atas, serta update pointer Google TV Mei 2026 yang menyangkut sisi TV, bukan UI ponsel).
