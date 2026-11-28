# Uji bug di emulator (Android 30 x86_64, mode perangkat lunak/TCG)

Tanggal: 2026-11-28. APK: `bughunt/test.apk` (id.byremote.tv, debug 0.0.1). Kode sumber tidak diubah, tidak ada commit, `./gradlew` tidak dijalankan.
Bukti ada di `/tmp/claude-0/-home-user-Byremote-tv/f67111fa-b4d4-5014-a739-f2e3c7c85918/scratchpad/bughunt/` (PNG, `monkey1.log`, `monkey2.log`, `monkey3.log`, `anr_app.txt`).

## Lingkungan dan batasan

- Emulator tanpa KVM, `-accel off` dengan `ANDROID_I_WANT_MY_TCG=yes`. `sys.boot_completed` sudah 1 sekitar 3 menit setelah dimulai, tetapi layanan sistem baru lengkap beberapa menit kemudian.
- Emulator sangat lambat: peluncuran dingin aplikasi "Displayed +36s". Tangkapan layar sering tertinggal (layar kosong atau layar lama) beberapa detik setelah ketukan. Semua temuan di bawah sudah dicek ulang setelah menunggu.
- Bahasa perangkat Inggris, jadi yang terlihat adalah string `values-en`. Teks Indonesia tidak diuji.
- Data AVD ternyata masih berisi log sesi lama (tanggal 11-20). Setelah `pm clear` pada 13:22 data aplikasi bersih.
- Tidak diuji: koneksi TV sungguhan, mikrofon sungguhan (emulator tanpa audio), IR/HID, Wi-Fi nyata.

## Yang dijalankan

Layar awal Jenis TV, "Test mode without a TV (debug)", layar Remote (OK, D-pad, Back/Home/Menu, volume, tab Type/Numbers/Media/Apps, kolom ketik dengan papan ketik), touchpad inline dan layar penuh, Pengaturan (8 tema satu per satu, kontras tinggi, ukuran tombol Large), Log sistem (filter Warning), Panel uji, Pilih TV (menu Rename/Remove), Kesehatan koneksi, dialog mikrofon, rotasi lanskap, font 2,0, `wm size` 800x1280 dan 480x800, Home lalu buka lagi, force-stop lalu buka lagi, Back sistem, tiga putaran monkey.

## Ringkasan hasil

- Crash (FATAL EXCEPTION) dari id.byremote.tv: tidak ada. `adb logcat -b crash -d` hanya berisi noise `AndroidRuntime` dari proses monkey sendiri.
- Monkey: seed 1 (600 diminta, 234 terkirim sebelum monkey berhenti karena ANR), seed 2 (400 event, selesai bersih), seed 3 (300 event, selesai bersih). Seed 2 dan 3 memakai `--ignore-timeouts --throttle 700`.
- ANR satu kali (seed 1), kemungkinan besar artefak emulator, lihat B1.
- Bug tata letak/perilaku nyata yang terbukti: 3 minor (B2, B3, B4) ditambah satu catatan (B5).

## Temuan

### B1. ANR "Input dispatching timed out" saat monkey (kemungkinan artefak TCG, bukan bug terbukti)

- Tingkat: tidak dinilai sebagai bug aplikasi. Direproduksi: tidak (1 dari 3 putaran).
- Langkah: `monkey -p id.byremote.tv --pct-syskeys 0 --throttle 400 -s 1 -v 600`, event #200 (trackball) pada 13:12:46.
- Hasil: `// NOT RESPONDING: id.byremote.tv (pid 4086)`, "Waited 5005ms for MotionEvent". Monkey berhenti di 234 event. Proses tidak mati, aplikasi lanjut normal sesudahnya (`mResumedActivity` tetap id.byremote.tv).
- Bukti: `monkey1.log` baris 131 dan seterusnya; `anr_app.txt`: utas `main` berada di `Looper.loop/nativePollOnce` (bukan memblokir kode aplikasi), tidak ada kunci/utas aplikasi yang saling menunggu. CPU 84% system_server dan 83% aplikasi (JIT `Jit thread pool` sudah 2:45 menit CPU), total 93% di emulator 4 inti TCG. Saat diam, aplikasi 0% CPU (`top -H`).
- Kesimpulan: kelaparan CPU akibat emulator lambat dan JIT pada beban monkey. Dua putaran monkey berikutnya dengan throttle lebih besar tidak menghasilkan ANR. Tidak ada bukti masalah di kode aplikasi.

### B2. Label chip filter "Warning" terpotong jadi dua baris ("Warnin" / "g") di layar Log

- Tingkat: minor. Reprodusibel: ya (terlihat dua kali, sebelum dan sesudah layar dibuka ulang).
- Langkah: Pengaturan, Diagnostics, System log, ketuk "Filter", ketuk chip "Warning" (tema Dusk, skala font 1,0, layar 720x1280 @ 280 dpi, bahasa Inggris).
- Hasil: ketika chip terpilih, teks pecah di tengah kata menjadi "Warnin" dan "g", dan chip menjadi lebih tinggi dari tiga chip lainnya.
- Diharapkan: satu baris, atau skala teks menyusut/ellipsis, tinggi chip sama.
- Bukti: `c03_warn.png`.

### B3. Ringkasan Kesehatan "1 problems" (pluralisasi Inggris salah)

- Tingkat: minor (kopi). Reprodusibel: ya.
- Langkah: Remote, ketuk chip status "WI-FI" untuk membuka Connection health.
- Hasil: judul ringkasan "1 problems · 6 warnings".
- Diharapkan: "1 problem".
- Bukti: `x01_health.png`; string `health_problems` = `%1$d problems` di `values-en/strings.xml:197` (tanpa bentuk jamak).

### B4. Nama TV hilang total di layar sangat sempit (240 dp)

- Tingkat: minor (layar ekstrem, di bawah ponsel nyata terkecil ±320 dp). Reprodusibel: ya.
- Langkah: `adb shell wm size 480x800; wm density 240`, buka layar Remote.
- Hasil: pil pemilih TV hanya menampilkan "…" dan panah; nama "Test TV (demo)" tidak terlihat sama sekali. Pil status "WI-FI" dan tombol Power mengambil lebar lebih dulu.
- Diharapkan: nama tetap terbaca sebagian (mis. "Test T…") dengan pil minimal lebar.
- Bukti: `t02_small.png`. Pada 800x1280 @ 213 dpi tata letak normal (`t01_800.png`). Pada font 2,0 nama menjadi "Test…" (`j02_f2_top.png`), wajar.

### B5. Catatan: peringatan StrictMode `LeakedClosableViolation` (SurfaceControl.finalize) berulang

- Tingkat: minor/belum jelas. Reprodusibel: ya, tercatat berulang.
- Hasil: layar Log (filter Warning) memuat `strictmode_vm type=android.os.strictmode.LeakedClosableViolation ... f2=SurfaceControl.finalize:1104 f3=Daemons$FinalizerDaemon.doFinalize`. Pada sesi sebelumnya (11-20) tercatat banyak kali; pada sesi ini muncul pada 13:12:29 (saat beban monkey seed 1), 13:34:02 dan 13:38:30 (sesudah keluar lewat Back dan buka ulang, dan saat monkey seed 3).
- Catatan: jejak asal pembuatan objek tidak ada (hanya jejak finalizer), jadi tidak bisa dipastikan apakah berasal dari kode aplikasi, Compose, atau framework API 30 di emulator. Layak diperiksa di perangkat nyata; jika tidak muncul di sana, abaikan.
- Bukti: layar Log (`z01_logwarn.png`, `c03_warn.png`).

## Yang diuji dan tampak benar (tidak ada bug)

- Layar awal: kartu jenis TV, tombol Lanjut, tautan Settings/System log/About terbaca; tombol uji tampil.
- Remote: D-pad, OK, Back/Home/Menu/Voice, volume −/mute/+, tab Type/Numbers/Media/Apps muncul dan berpindah; tab Apps menampilkan YouTube/Netflix/Prime Video/Disney+/Vidio/Spotify; panel bawah dapat diciutkan dan dibuka dengan menekan pegangan.
- Kolom ketik: papan ketik muncul, teks "halo" terketik, kolom tidak tertutup papan ketik secara berarti (kolom berhimpitan ±3 px dengan atas papan ketik, `m2_typed.png`), teks petunjuk "The TV has not asked for text..." tampil saat TV belum meminta teks.
- Delapan tema (System, Light, Graphite, Light blue, Dark blue, Cream, Emerald, Dusk): semua terbaca, ikon bilah status kontras benar (`th_all.png`). Kontras tinggi dan ukuran tombol Large bekerja (`d03_hc_large.png`, `e03.png`).
- Dialog penjelasan "Microphone for voice commands" muncul sebelum dialog izin sistem pada pemakaian pertama (data bersih), `p04_mic_first.png`; tekan Continue membuka dialog sistem. Pada data lama dialog penjelasan tidak muncul lagi karena sudah pernah dikonfirmasi (sesuai `micDisclosed`).
- Lanskap: dua panel (D-pad di kiri, panel di kanan), kolom kiri bisa digulir sehingga Back/Home/Vol tetap terjangkau (`i03_land.png`, `i04_land_top.png`). Daya guna lanskap kurang efisien (D-pad besar, tombol bawah harus digulir) tetapi tidak rusak.
- Font 2,0: tombol dan label terbaca, kolom ketik terjangkau dengan menggulir panel (`j06.png`). Sempat terlihat panel terpotong sesaat setelah rotasi (`j02_f2_top.png`), tetapi hilang setelah panel diketuk, jadi dianggap artefak render lambat.
- Home lalu buka lagi mempertahankan layar Pengaturan (`s01_home_reopen.png`); force-stop lalu buka ulang kembali ke Remote TV demo yang tersimpan (`s02_cold.png`). Back dari Remote keluar ke launcher (wajar).
- Touchpad inline dan layar penuh tampil, geser dan ketuk tidak crash.
- Panel uji, menu Rename/Remove TV, dan layar Kesehatan tampil tanpa teks terpotong.

## Hal yang tidak bisa dipastikan

- Setelah izin mikrofon ditolak sekali, menekan tahan Voice lagi tidak menampilkan dialog atau pesan yang sempat tertangkap dalam 1 sampai 3 detik (`r_all.png`). Bisa pesan sekejap yang terlewat oleh tangkapan layar lambat; tidak dinyatakan bug.
- Tombol "Simulate the TV asking for the keyboard" di Panel uji tidak memunculkan papan ketik setelah kembali ke Remote dalam pengamatan saya (`e02_ime.png`, `e03.png`); tidak sempat diulang dengan TV demo dalam keadaan terhubung, jadi belum bisa disebut bug.
- Ketukan di kolom ketik pertama kali meleset ke tombol Send karena salah koordinat saya, bukan perilaku aplikasi.
- Pengujian `adb input text` dengan garis bawah di dialog Rename hanya memasukkan "TV_" dan tidak memeriksa batas panjang nama; kemungkinan keterbatasan `input text` dan IME di emulator lambat, bukan aplikasi.

## Pembersihan

Emulator dimatikan dengan `adb emu kill`, lalu `adb kill-server`; tidak ada proses emulator/qemu/adb tersisa. Pengaturan emulator (font, rotasi, wm size) sudah dikembalikan sebelum dimatikan, kecuali rotasi otomatis yang dimatikan (AVD sekali pakai).
