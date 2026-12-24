# Changelog
Format mengikuti Keep a Changelog; versi mengikuti SemVer.

## Belum dirilis
- Bluetooth LE: TV yang masih tersambung saat HP mendaftar ulang (aplikasi dibuka lagi, ganti profil) kini terbaca tersambung dan laporan bisa dikirim; nama Bluetooth HP yang terlalu panjang tidak lagi menggagalkan iklan. Belum diuji di TV.

## Byremote 140 / Probe 0.82
- BLE ke TV: sambungan yang sudah ada saat mendaftar ulang tidak lagi terlewat; nama Bluetooth yang terlalu panjang tidak lagi menggagalkan iklan. Belum diuji di TV.
- Suara: tombol tidak macet bila dialog dikte tidak pernah muncul.

## Byremote 139 / Probe 0.81
- Suara tanpa TV Wi-Fi (Bluetooth/IR, atau "suara lewat HP"): memakai dialog dikte bawaan Android, lalu teksnya diketik ke perangkat. Belum diuji di HP.

## Byremote 138 / Probe 0.80
- Perangkat yang hanya Bluetooth: tombol khusus Wi-Fi kini menjelaskan "Hanya tersedia lewat Wi-Fi", bukan "Belum terhubung ke TV". Temuan dari log POCO F4 GT.

## Byremote 137 / Probe 0.79
- Probe: tombol Bersihkan log kini meminta konfirmasi "Hapus log?".

## Byremote 136 / Probe 0.78
- Probe: seluruh tampilan didesain ulang senada dengan Byremote (terang/gelap), status dan langkah berikutnya di atas, log bisa dicari dan difilter. Fitur lama tetap ada. Belum diuji di HP.

## Byremote 135 / Probe 0.77
14 bug diperbaiki (tes JVM 1191 lulus, lint 0 error; belum diuji di perangkat).
- Probe: profil HID dikenali, tidak crash setelah ditutup, cap waktu aman, Bagikan memuat seluruh log, inspeksi berhenti saat putus.
- Byremote: dua host BLE ditangani, impor cadangan tidak menggandakan, pemisahan TV atomik, headset tidak dianggap penerima, TV Samsung/LG tidak ganda.
- Byremote: log TV disamarkan saat dibagikan, berkas dibaca di latar, server berkas membatasi header, callback GATT terlambat diabaikan.

## Byremote 134 / Probe 0.76
Lima bug diperbaiki (diuji di JVM, belum di perangkat):
- Alamat web tanpa skema (mis. tv.apple.com) tidak lagi disangka nama paket.
- Kirim berkas dan pintasan tidak lagi melaporkan berhasil bila saluran tidak mendukung atau waktu habis.
- Kembali saat menunggu izin TV Samsung/LG kini membatalkan sambungan.
- Masuk ulang ke Log TV menampilkan pengambilan yang masih berjalan.
- Perangkat yang dilupakan tidak lagi ditawarkan di panduan Bluetooth.

## Byremote 133 / Probe 0.75
Perapian tata letak dari tinjauan dua agen (dinilai dari render, belum dari HP). Tes JVM 1169 lulus, lint 0 error.
- Label tombol yang tidak muat mengecil, tidak terpotong; tab, tombol Ctrl/Alt, dan tombol game terlihat jelas.
- Daftar perangkat, AC, Kesehatan, Log, pintasan, dan banner terputus dirapikan untuk layar kecil dan font besar.
- Teks Bluetooth memakai "penerima"/"perangkat", bukan "TV".

## Byremote 132 / Probe 0.74
- Sisa nama lama "Byremote TV" diganti "Byremote" (nama pada sertifikat klien baru, NOTICE, dokumen aktif). Nama paket `id.byremote.tv` tetap agar pembaruan bisa menimpa tanpa hapus data.

## Byremote 131 / Probe 0.73
Tes JVM 1100 lulus; belum diuji di TV.
- **Buka aplikasi apa pun:** di Sunting pintasan, kolom Tautan menerima nama paket (mis. com.netflix.ninja). Tombolnya membuka halaman aplikasi itu di Play Store TV; pengguna menekan OK pada Buka. OK tidak ditekan otomatis agar tidak memasang atau membeli aplikasi tanpa sengaja.
- Batas ukuran APK rilis dinaikkan 8 MB → 15 MB dan baseline 3.872.751 → 11.882.190 byte (keputusan pemilik: database AC SmartIR tetap utuh). Hanya gerbang proyek; isi aplikasi tidak berubah.

## Byremote 130 / Probe 0.72
Tes JVM lulus; belum diuji di perangkat.
- **Receiver Bluetooth tidak pernah menerima siaran** (NOT_EXPORTED): bond di jalur BLE HID (host diingat/dilupakan), serta pencarian dan pairing di daftar perangkat. Terbukti untuk BLE HID dari log POCO 19 Des (12 `bt_bond_state`, 0 `ble_bond_change`); dokumentasi Android mengonfirmasi siaran Bluetooth butuh RECEIVER_EXPORTED.
- TV LG: soket tombol kini dibaca sehingga ping TV dibalas.
- Berbagi berkas: unduhan/streaming panjang tidak lagi dianggap diam; status "berbagi aktif" dimatikan saat server berhenti sendiri.
- Dialog izin: tindakan tertunda bertahan saat Activity dibuat ulang.
- Jalur root (debug): daftar paket Bluetooth tidak terpotong; pembaca keluaran `su` tidak menjatuhkan aplikasi saat timeout.

## Byremote 129 / Probe 0.71
Menuntaskan dugaan dari putaran sebelumnya (tes JVM 1094 lulus, 0 gagal; tidak diuji di perangkat).
- AC (SmartIR): nilai JSON `null` tidak lagi menjadi teks "null" yang dikirim sebagai kode IR.
- TV LG/Samsung: pembongkaran escape JSON diperbaiki (`\/`, `\n`, `\uXXXX`, urutan garis miring terbalik); `null` JSON tidak lagi terbaca sebagai teks.
- BLE: percobaan ulang iklan mendapat jatah baru pada tiap pemutusan (sebelumnya berhenti dicoba setelah sekali gagal ganda).
- Dikte: hasil akhir kosong memakai teks sementara, atau menampilkan pesan gagal (sebelumnya diam).

## Byremote 128 / Probe 0.70
Pengujian di server: lint Android (app + Probe), tes JVM penuh, dan fuzz deterministik decoder frame (3000 aliran acak + 500 round-trip terbelah acak): tidak ada pengecualian tak terduga.
- Lint: 3 "error" MissingPermission di EnvSnapshot adalah false positive (dibungkus safe{} yang menangkap SecurityException); diberi anotasi. Sisa 15 peringatan non-fungsional (Configuration.screenWidthDp, tanda hubung/pecahan di teks, konstanta BT).
- Tidak ada emulator/perangkat di server, jadi perilaku Bluetooth/UI nyata tetap hanya teruji lewat log perangkat.

## Byremote 127 / Probe 0.69
Putaran ketiga pencarian bug (tes JVM 1086 lulus, 0 gagal; tidak diuji di perangkat).
- Ekspor/impor cadangan TV: galat database (SQLException, mis. penyimpanan penuh) kini ditangkap dan dilaporkan, tidak lagi menutup aplikasi.
- Entri Bluetooth otomatis: pembandingan transport BLE tidak lagi peka huruf besar-kecil.
- IR: rentang pembawa kosong dari perangkat disaring sebelum memilih frekuensi.
- Dugaan tak diubah: MiniJson tak mendekode escape \n/\uXXXX; alias "settings" ganda di IrKeyNames; optString null di AcModel.

## Byremote 126 / Probe 0.68
Putaran kedua pencarian bug (tes JVM 1085 lulus, 0 gagal; tidak diuji di perangkat).
- **Sesi:** `TvSessionManager.tryOpen` tidak lagi membuat sesi kontrol baru yang bocor bila `deactivate()` menyela (cek pembatalan dipindah sebelum pembuatan).
- **UI:** posisi panel keyboard bertahan saat rotasi; tombol daya tahan memakai callback terbaru dan menghentikan pemicu berulang bila gestur dibatalkan.
- Belum diperiksa: driver-ir, driver-vendor, ir-db, fungsi hid* di AppViewModel, BluetoothSettingsScreen/Onboarding (hanya grep).

## Byremote 125 / Probe 0.67
Perbaikan bug hasil pencarian empat agen (tes JVM 1084 lulus, 0 gagal; tidak diuji di perangkat).
- **BLE:** satu host BLE putus tidak lagi membuang antrean notifikasi host lain dan tidak membebaskan gerbang notify yang masih dipakai (`NotifyOutbox.clear(address)`).
- **Pairing:** pembatalan pairing (Kembali, ketuk ganda, Coba lagi) tidak lagi meninggalkan baris TV setengah jadi + kunci yatim.
- **Protokol:** panjang frame varint 5 byte yang meluap Int kini ditolak sebagai frame rusak, bukan terbaca pendek.
- **UI:** gestur touchpad memakai ambang geser/haptik/aksi terbaru; Ctrl/Alt/Shift/Win dan buffer tab Keyboard bertahan saat rotasi; HoldKey/Stick memakai callback terbaru.
- Tidak terbukti / ditunda: callback notifikasi terlambat setelah gerbang dipaksa lepas, `advRetried` tak di-reset, jendela sempit `currentSession` di TvSessionManager.

## Byremote 124 / Probe 0.66
- **Probe: pairing kembali ke jalur yang terbukti.** Tombol pair memakai `createBond()` biasa (sama seperti Pengaturan Bluetooth), bukan bond paksa transport LE. Dasar: log Byremote 19 Des, sesi berhasil = bond classic lalu host membuka GATT dan menulis CCCD; sesi gagal = bond LE dari Probe, host tidak pernah membuka GATT dan ACL putus 5 dtk kemudian. Penyebab pasti (jalur bond vs headset aktif) belum terbukti; Byremote tidak berubah.

## Byremote 123 / Probe 0.65
Hasil tinjauan oleh empat agen peninjau (suara/ketik, siklus hidup HID, UX/bahasa, tes/privasi/proses), diperbaiki oleh empat agen lalu digabung. Tes JVM dan pemeriksa lulus; **tidak ada yang diuji di perangkat nyata**.
- **Siklus hidup HID permanen:** HID benar-benar dilepas (GATT+iklan) saat layanan berhenti atau pindah entri tanpa Bluetooth (sebelumnya iklan yatim); Bluetooth mati-nyala tidak mematikan layanan selama "HID selalu aktif" + HID diminta, dan HID dipulihkan saat Bluetooth menyala; satu keputusan `startHid` mengikuti sakelar; izin yang kurang menampilkan masalah izin; tombol "Matikan HID" di notifikasi mengikuti status + pesan; entri otomatis hanya untuk host terpasang saat HID diminta; data host dimuat sebelum sambungan pertama; panggilan binder BLE tidak lagi di thread utama.
- **Suara dan ketik:** cadangan otomatis ke papan ketik HP (kolom terfokus) bila dikte gagal; ketuk singkat tidak lagi membatalkan dikte (ketuk-mulai/ketuk-berhenti); layanan pengenal Google dicari lewat sistem sebagai percobaan ketiga; karakter pintar (kutip/apostrof lengkung, tanda pisah, elipsis) dipetakan ke ASCII sebelum dikirim, yang tetap dibuang dilaporkan; alasan gagal ketik dibedakan (terputus vs ditolak); draf tidak dikosongkan bila ditolak; `sendText` satu antrean dengan `typeKeys`.
- **UX/bahasa:** Kesehatan koneksi menyembunyikan baris Wi-Fi/jaringan/penemuan bila entri aktif bukan Wi-Fi; teks daftar/hapus/ekspor/keyboard/kartu Bluetooth netral ("perangkat"); dialog hapus entri Bluetooth meminta pemasangan dilupakan di penerima; sakelar Mode mouse selalu tampil (nonaktif dengan alasan bila HID belum tersambung) dengan semantik sakelar untuk TalkBack; Enter punya aksi TalkBack "Panah bawah".
- **Privasi/tes/proses:** alamat Bluetooth di log disamarkan seragam ke OUI (`AA:BB:CC:xx:xx:xx`); tes baru (RestoreGuard, NotifyOutbox, pad mouse, Enter) + 5 mutan baru, 2 mutan basi diperbaiki; `.claude/` dikecualikan dari pemindai dan zip sumber (hanya berkas terlacak git); sidik jari kunci di `signing/README.md` diperbarui; kebijakan privasi, draf Play, dan docs/hidprobe.md mengikuti perilaku sekarang (butir bertanda "Pemilik" perlu keputusan Anda).
- Dikte suara belum terbukti memperbaiki error 7 di POCO; log `stt_service`/`stt_retry` akan menunjukkan penyebabnya.
- Probe 0.65: penyamaan versi.

## Byremote 122 / Probe 0.64
- **Salah paham di build 121 diperbaiki (penjelasan pengguna dengan tangkapan layar):** layar utama perangkat bukan TV KEMBALI berupa layar luar yang sama (nama perangkat, status, Back/Beranda/Menu/Suara, volume, panel bawah). Perubahan: pad di tengah menjadi **mouse** dengan sakelar **"Mode mouse (Bluetooth HID)"** langsung di layar utama (aktif bawaan bila HID terhubung), tombol arah ▲▼◀▶ tetap di tepi pad, ketuk = klik; ikon perluas membuka Touchpad layar penuh. Tata letak baru build 121 (touchpad + bilah ketik) dihapus (`PeerRemote.kt`, `PeerLayoutTest`). Tes baru `PeerPadTest`.
- **Tombol Enter (papan ketik aplikasi):** ketukan = Enter, **tahan = panah Bawah berulang**; setelah ditahan, Enter tidak ikut terkirim (`EnterOrDownKey`, tes ketuk/tahan). Deskripsi aksesibilitas: "Enter. Tahan untuk panah bawah".
- Petunjuk pad ("Geser untuk menggerakkan kursor, ketuk untuk klik") tidak lagi terpotong di balik tombol panah kiri/kanan.
- HID permanen (build 121) tetap: HID tetap berjalan sebagai mouse saat aplikasi di latar.
- Probe 0.64: penyamaan versi.

## Byremote 121 / Probe 0.63
Log 190452 (build 120): HID BLE POCO→Xiaomi 17 terbukti bekerja (mouse report 3, keyboard teks, Back/consumer, `failed=0`; `bt_entry_created` membuat entri baru). Dikerjakan paralel oleh agen, digabung; tes JVM lulus, **belum diuji di perangkat**.
- **Nama aplikasi menjadi "Byremote"** (tanpa TV): label launcher/notifikasi/tile, nama klien pairing Wi-Fi, nama SDP HID, laporan sistem, dokumen toko. ID paket `id.byremote.tv` dan kunci tanda tangan TIDAK berubah (pembaruan tetap menimpa).
- **HID permanen:** `svc_idle_stop` lima menit mematikan HID; kini layanan latar tidak berhenti selama HID dinyalakan (`ServiceIdlePolicy`), HID dipulihkan saat aplikasi dibuka bila `hidAlwaysOn`, ada sakelar "HID Bluetooth selalu aktif" (Pengaturan Bluetooth) dan tombol "Matikan HID" di notifikasi. Risiko: tanpa wake lock; penghemat baterai MIUI/Doze belum terbukti tidak mengganggu iklan BLE; `START_NOT_STICKY`.
- **Profil lengkap:** pairing BLE bawaan (COMBO) kini memakai profil ALL = keyboard + media + mouse + gamepad (sebelumnya FULL tanpa gamepad); klasik tetap FULL. Karena peta laporan berubah, host harus "Lupakan" pemasangan lama lalu memasangkan ulang (pesan muncul saat profil berubah).
- **Layar utama perangkat bukan TV:** touchpad mouse besar di tengah (ketuk=klik kiri, 2 jari=klik kanan, geser 2 jari=gulir, ketuk-geser=seret), tombol arah + OK, Kembali/Beranda/Menu, bilah "Ketik di sini" yang mengirim ketikan HP langsung ke perangkat, volume/media; tanpa tombol pindah mode. Tata letak TV tidak berubah.
- Probe 0.63: penyamaan versi.

## Byremote 120 / Probe 0.62
Dikerjakan paralel oleh lima agen (inti, tampilan, server GATT, Probe, peninjau) lalu digabung; semua tes JVM lulus, **tidak ada yang diuji di perangkat nyata**.
- **Perangkat baru = entri baru (keluhan 19 Des):** `connectBluetooth` tidak lagi memakai ulang entri Bluetooth pertama pada BLE; identitas lewat alamat atau nama perangkat (`BtPeerIdentity`, `BtEntryPolicy`). Xiaomi 17 menjadi entri "Xiaomi 17 ultra (Bluetooth)", bukan "102 Polytron TV (Bluetooth)". Perangkat yang tersambung tanpa entri dibuatkan entri otomatis (`bt_entry_created`, pesan "Perangkat baru tersambung: …").
- **BLE tidak lagi dianggap gagal saat host memutus-menyambung:** alur pairing BLE tidak menunggu "stabil" dan tidak memutus sendiri (sebelumnya `bt_pairing_unstable` + `disconnect()` memutus sambungan sah).
- **Layar Remote untuk perangkat bukan TV:** banner dan teks netral dengan nama perangkat, tanpa "Tampil di TV", ikon jenis di pil nama, baris "Tersambung ke …" dan tombol "Pusat Input" (mouse/keyboard/gamepad/media); daftar bertajuk "Perangkat" dengan ikon jenis.
- **Server GATT BLE:** host diingat saat CCCD ditulis walau bond masih BONDING, dilupakan saat ikatan dihapus; CCCD=0 menurunkan status; gerbang notifikasi berbatas (`NotifyGate`) dengan watchdog 1 dtk; antrean FIFO (`NotifyOutbox`) menggantikan `@Synchronized`+tryAcquire, urutan tekan→lepas terjaga; Protocol Mode/Control Point disimpan; penekan pemulihan (`RestoreGuard`); log berisi alamat tersamar dan `ble_tx_summary`. **Risiko:** jalur kirim ditulis ulang tanpa uji perangkat; `sendReport` kini true = diterima antrean.
- **Probe 0.62:** perangkat bawaan HP tidak lagi dihitung sebagai "perangkat input Bluetooth"; event dihitung dengan perangkat sumber; klik/seret mouse lewat jalur sentuh + tombol Tangkap pointer; pita fokus dan umur event terakhir; tombol Tandai (sinkron dengan log Byremote); ringkasan sesi di laporan Salin; daftar terpasang diperbarui otomatis.

## Byremote 119 / Probe 0.61
- **Bukti (log 173129/173213 + tangkapan layar Pengaturan Bluetooth kedua HP):** koneksi BLE antara POCO (Byremote) dan Xiaomi 17 (host) BERHASIL di tingkat sistem: host membaca DIS, HID Information, Report Map (141 bita), mengaktifkan CCCD report 1/2/3 (`ble_cccd … enabled=true`) dan `hid_state Registered→Connected`; Pengaturan Bluetooth di Xiaomi 17 menampilkan POCO "Terhubung | Baterai 100%" dan di POCO menampilkan Xiaomi 17 "Terhubung".
- **Cacat yang membuat aplikasi tetap "Terputus":** (1) setelah putus ±1,4 dtk, host menyambung ulang tetapi TIDAK menulis CCCD lagi (CCCD perangkat terpasang dianggap tersimpan); aplikasi menurunkan status tersambung hanya dari CCCD, sehingga status kembali `Registered` dan `sendReport` menolak kirim (`subscribed` kosong) walau sambungan hidup. (2) Banner "Tidak terhubung ke TV… Tampil di TV" muncul karena pemancar IR HP menggagalkan syarat `bleWaiting`.
- **Perbaikan (belum teruji di perangkat):** host terpasang yang pernah mengaktifkan CCCD diingat (disimpan di preferensi, dimuat di thread latar) dan langganannya dipulihkan saat menyambung (`ble_cccd_restored`), status langsung `Terhubung` dan laporan dapat dikirim; `bleWaiting` kini hanya batal bila ada saluran Wi-Fi aktif (IR diabaikan) dan tombol "Tampil di TV" disembunyikan pada mode BLE. Tes `bluetoothLeWaitingBannerIgnoresAnIrEmitterButNotWifi`.
- **Belum terbukti:** apakah Android pada POCO menyampaikan notifikasi ke host yang tidak menulis CCCD ulang, dan apakah host memprosesnya sebagai input; itu yang diuji build ini. Log `ble_cccd_restored` lalu laporan terkirim dan `DIAGNOSA … perangkat input muncul` di Probe akan menjawabnya.
- Teks panduan Bluetooth dibuat netral perangkat (penerima: TV, komputer, atau HP) dan CCCD host dilupakan bila ikatan sudah dihapus (`ble_host_forgotten`). Riset dan audit ada di `docs/riset-hid-nirkabel.md` (sumber dan butir yang belum terbukti diberi label).
- Probe 0.61: penyamaan versi.

## Byremote 118 / Probe 0.60
- **Log 116b (POCO F4 GT):** (1) 74× `root_cmd … su_unavailable`: `ProcessBuilder("su")` gagal, jadi Byremote belum mendapat root (belum ada izin Superuser di pengelola root, atau `su` tidak ada di jalur aplikasi); (2) `hid_support_checked verdict=REGISTER_REJECTED`: pada layar Cek dukungan, `registerApp` untuk HID klasik langsung mengembalikan `false` (di jalur utama sebelumnya `true` tetapi tanpa jawaban); (3) BLE: pendaftaran `Registered` dan iklan menyala berulang kali, tetapi sambungan LE hanya terjadi sekali (±7 dtk, bond LE berhasil, tanpa satu pun `ble_read`/`ble_cccd`) dan tidak pernah tersambung lagi; ACL berikutnya dari alamat yang sama adalah sambungan klasik, bukan GATT HID.
- Diagnostik root (hanya build debug): kini mencoba `su`, `/system/bin/su`, `/system/xbin/su`, `/sbin/su`, `/data/adb/ksu/bin/su`, `/data/adb/ap/bin/su` (kandidat, tidak semua ada di semua ROM) dan mencatat alasan tiap kegagalan (`root_cmd … errors=`).
- Probe 0.60: penyamaan versi.

## Byremote 117 / Probe 0.59
- **Log 116 (POCO F4 GT):** alih otomatis ke BLE (build 114) **berhasil di sisi POCO**: `bt_auto_fallback_ble` → `ble_bind advertiser=true` → `ble_service_added` 1812/180F/180A `status=0` → `ble_adv_started` → `hid_state Registering→Registered`. Jadi pendaftaran HID lewat BLE jalan di POCO, berbeda dengan HID klasik. Satu perangkat (5E:7B:0A…, kemungkinan Xiaomi 17/Probe) menyambung (`ble_conn state=2`), memasangkan (bond LE BONDING→BONDED, ±5,5 dtk), lalu terputus ±1 dtk setelah bond (`ble_conn state=0 status=0`, putus bersih dari sisi lawan); iklan menyala kembali. Alasan pemutusan belum diketahui: butuh log Probe pada rentang waktu yang sama.
- **Regresi saya (build 116) diperbaiki:** pembacaan SharedPreferences jenis perangkat berjalan di thread utama (`strictmode_thread DiskReadViolation` di log); kini dimuat dan ditulis di thread latar.
- Probe 0.59: penyamaan versi.

## Byremote 116 / Probe 0.58
- **Jenis perangkat di daftar Bluetooth:** tiap perangkat kini berikon sesuai jenisnya (TV, kotak TV, host/komputer, ponsel, audio, lainnya). Jenis ditebak dari kelas Bluetooth lengkap lalu nama (nama TV menang atas kelas audio generik, jadi "102 Polytron TV" tidak lagi berikon headset), dan dapat **ditimpa pengguna** lewat menu titik tiga "Anggap sebagai: TV / Kotak TV / Host (komputer) / Ponsel / Audio / Otomatis". Pilihan tersimpan per alamat (`bt_device_kinds`) dan tercatat `bt_kind_set`. Tes `BtDeviceKindTest`, render `72-bt-jenis-perangkat.png`.
- **Batas yang tidak bisa saya lewati:** ikon perangkat di Pengaturan Bluetooth bawaan Android dan nama kelas yang dilihat TV ditentukan kelas perangkat (CoD) HP itu sendiri; aplikasi biasa tidak bisa mengubahnya (butuh izin sistem). Karena itu Xiaomi 17 (ponsel) tetap tampil sebagai ponsel di luar aplikasi; di dalam Byremote pengguna menandainya sebagai TV/kotak TV/host.
- Belum: ikon jenis di bilah atas layar Remote dan daftar TV tersimpan (baru di pemilih Bluetooth).
- Probe 0.58: penyamaan versi.

## Byremote 115 / Probe 0.57
- **Log lebih lengkap untuk diagnosis HID/BLE:** laporan sistem Byremote kini memuat `radio.ble_advertiser`, `ble_multi_adv`, `ble_ext_adv`, `ble_2m_phy`, `hid_device_profile_state`, `bt_scan_mode`; header log Probe memuat baris `SYS: kemampuan BLE …` (pemindai, pengiklan, iklan ganda/diperluas, PHY 2M, status profil HID_DEVICE/HID_HOST). Log BLE yang sudah ada (iklan, GATT, notifikasi, pemindaian mentah) tidak diubah.
- **Variasi registrasi HID klasik:** percobaan ke-3 (setelah bind ulang proxy) memakai subclass tak terkategori selain tanpa QoS; tercatat di `hid_register_profile subclass=UNCATEGORIZED(retry)`. Jika tetap tanpa `hid_cb_app_status`, semua variasi parameter yang masuk akal sudah dicoba dan sistem HP-lah yang tidak menjawab. Variasi deskriptor HID per percobaan belum dibuat (butuh perubahan manager); dicatat sebagai kemungkinan berikutnya.
- Jalur yang sudah ada untuk POCO sebagai remote uji: HID klasik (gagal di POCO), BLE (alihan otomatis build 114, belum teruji), Wi-Fi Android TV Remote v2 (teruji di TV), IR (pemancar ada).
- Probe 0.57: penyamaan versi.

## Byremote 114 / Probe 0.56
- **Peran uji:** POCO F4 GT = Byremote (remote uji di banyak TV), Xiaomi 17 Ultra = Probe (host). Karena HID klasik tidak dijawab sistem di POCO (log 112), saat konflik registrasi aplikasi kini **beralih otomatis sekali per proses ke Bluetooth LE** (HID-over-GATT, tidak memakai profil HID Device), mencatat `bt_auto_fallback_ble`, dan memberi tahu pengguna; dapat dikembalikan di Pengaturan Bluetooth. **Belum teruji di perangkat**; jalur BLE masih berstatus percobaan dan belum terbukti diterima TV maupun Probe.
- Probe 0.56: penyamaan versi.

## Byremote 113 / Probe 0.55
- **Log build 112 (POCO F4 GT):** perbaikan nomor percobaan terbukti bekerja (`attempt=1,2`, `qos=none`), tetapi sistem tetap tidak menjawab: `registerApp accepted=true`, `connected_devices=0`, `unregister result=false`, `onAppStatusChanged` tidak pernah datang. Jadi penyebabnya BUKAN QoS dan bukan aplikasi lain (tidak ada yang terdaftar); layanan HID Device di HP ini (Android 17) tidak menjawab pendaftaran aplikasi biasa. Log Probe 0.54 yang rapi mengonfirmasi: POCO hanya menawarkan layanan ponsel dan `hid_sdp=TIDAK`.
- **Byremote:** (1) tombol "Buka Pengaturan Bluetooth" kini selalu tampil di layar Pairing Bluetooth (sebelumnya hanya saat gagal; hilang di mode klasik); (2) daftar perangkat terpasang disegarkan setiap kembali ke layar (mis. dari Pengaturan Bluetooth sistem); (3) saat pendaftaran HID tidak dijawab, teks wajib PRD tetap, ditambah keterangan jujur (tanpa aplikasi lain pun sistem bisa tidak menjawab) dan tombol "Coba lewat Bluetooth LE".
- **Probe 0.55:** fitur bawaan aktif ("Catat setiap event gerak" dan "Coba baca karakteristik HID" kini menyala); tombol baru **Sambung (host)** per perangkat: meminta profil HID Host menyambung dan mencatat hasil/penolakannya (metode itu tersembunyi di Android, sering ditolak; hasilnya dicatat sebagai bukti). Sambungan nyata tetap butuh pengirim yang mengiklankan HID (0x1124).
- Rekomendasi uji: jalankan Byremote di Xiaomi 17 Ultra (di sana registrasi HID klasik terbukti berhasil pada log build 99) dan Probe di POCO F4 GT sebagai host; atau coba Bluetooth LE di POCO.

## Byremote 112 / Probe 0.54
- **Log build 111 (POCO F4 GT, Android 17):** percobaan registrasi ulang berjalan (`hid_register_retry attempt=1` dan `attempt=2` dengan bind ulang proxy), tetapi `hid_register_profile` tetap `qos=best_effort attempt=0` pada ketiga percobaan, dan `onAppStatusChanged` tidak pernah datang (`RegisterConflict` lagi). **Bug saya:** nomor percobaan tidak diteruskan oleh `SwitchableHidPlatform` dan `LoggingHidPlatform`, jadi hipotesis "buang QoS" belum pernah benar-benar diuji. Diperbaiki, dengan tes (`PlatformWrapperTest`, `SwitchableHidPlatformTest`).
- Diagnostik baru: `hid_unregister_result` dan `hid_register_context connected_devices=… attempt=…`.
- Belum diketahui apakah buang QoS menolong; jika log 112 masih tanpa `hid_cb_app_status`, penyebabnya lebih mungkin di layanan HID Device ROM (bukan parameter kita) dan langkah berikutnya adalah membandingkan dengan "Cek dukungan Bluetooth HID" di aplikasi.
- Probe 0.54: penyamaan versi.

## Byremote 111 / Probe 0.53
- **Log 19 Des (POCO F4 GT = pengirim, Xiaomi 17 Ultra = host Probe, Android 17):** di pengirim `registerApp` diterima (`hid_register_result accepted=true`) tetapi `onAppStatusChanged` tidak pernah datang dalam ±2 menit (tidak ada `hid_cb_app_status`), lalu `hid_timeout state=Registering` → `RegisterConflict`. Akibatnya tidak ada rekaman SDP HID: log Probe menunjukkan pengirim hanya menawarkan layanan ponsel (0x1105, 0x110A, 0x110E, 0x1112, 0x1115, 0x1116, 0x111F, 0x112D, 0x112F, 0x1132) tanpa 0x1124. Sisi host (cari, pasang, ambil SDP, ACL) berfungsi; tidak ada yang bisa disambung host selama pengirim tidak mengiklankan HID.
- **Perbaikan (belum terbukti di perangkat; penyebab pasti belum diketahui):** registrasi yang tidak dijawab kini diulang dulu: percobaan 2 = lepas registrasi lalu daftar lagi tanpa QoS; percobaan 3 = lepas, ikat ulang proxy, daftar lagi; baru sesudahnya dinyatakan konflik. Log `hid_register_retry attempt=…` dan `hid_register_profile … attempt=… qos=…`. Tes baru: pemulihan saat sistem akhirnya menjawab, dan konflik setelah semua percobaan.
- **Probe 0.53, log:** tombol Salin kini memasang header (versi, perangkat, ringkasan peristiwa) dan melaporkan hasil lewat toast; teks dipotong ke 400 ribu karakter terbaru agar tidak melebihi batas clipboard (gagal diam-diam sebelumnya diduga karena ukuran, belum dipastikan); baris log dapat dipilih; tiap perangkat mencatat `hid_sdp=ADA/TIDAK` dan nama layanan klasik umum (OBEX Push, AVRCP, Handsfree AG, dll.).
- Tanda tangan sama dengan 109/110 (pembaruan tanpa mencopot).

## Byremote 110 / Probe 0.52
- **Logo Disney+:** pada tangkapan layar pengguna, ikon asli Disney+ belum tampil karena aplikasinya sedang diunduh di Play Store (belum terpasang), sehingga yang tampil adalah tanda cadangan (biru, mirip Hotstar lama). Warna cadangan diganti teal agar mendekati Disney+ sekarang. Setelah Disney+ terpasang, ikon aslinya dibaca otomatis lewat paket `com.disney.disneyplus` (belum diuji di perangkat dengan Disney+ terpasang).
- Ikon asli YouTube, Prime Video, Vidio, Spotify, Play Store, dan Netflix sudah tampil di HP pengguna (terlihat di tangkapan layar).
- Tanda tangan APK sama dengan build 109 (pembaruan 109→110 tanpa mencopot).
- Probe 0.52: penyamaan versi.

## Byremote 109 / Probe 0.51
- **Keyboard IME (diagnostik):** setelah teks dikirim lewat IME, aplikasi mengamati 1,5 dtk apakah TV memperbarui counter kolom/IME dan mencatat `atv_ime_ack changed=… waited_ms=… counter_before=… field_before=…` (tanpa isi teks). Tidak mengubah perilaku. `changed=false` bukan bukti teks hilang, tetapi bersama keluhan "tidak muncul di TV" membedakan "TV menolak" dari "kolom sudah tidak aktif". Tes `imeTextSendIsObservedAndNeverLogsTheText`.
- **Belum bisa saya perbaiki tanpa perangkat/log nyata:** keyboard di TV Polytron, BLE menyambung sendiri dan stabil, BT klasik setelah adopsi peer, kode AC Polytron, ADB di TV hotel, pemisahan TV campuran. Semuanya sudah punya jalur kode dan tes terhadap tiruan; kebenaran di perangkat hanya bisa dipastikan dari log.
- Probe 0.51: penyamaan versi.

## Byremote 108 / Probe 0.50
- **"Selengkapnya/Lebih sedikit" rata kiri** dengan teks di atasnya (sebelumnya menjorok 12 dp karena padding bawaan TextButton); tinggi sentuh tetap ≥48 dp. `LongHintTest` lulus.
- Warna oranye ganda (Power dan titik status) sengaja dibiarkan: titik status adalah warna semantik status koneksi, bukan dekorasi.
- Probe 0.50: penyamaan versi.

## Byremote 107 / Probe 0.49
- **Motion terpusat** (`MotionSpec.kt` + token `Motion`): ease-out untuk masuk dan ease-in untuk keluar (satu konstanta), durasi 200–300 ms (SHORT 200, MEDIUM 240, MAX 300), stagger 50 ms untuk 8 item pertama (selebihnya langsung tampil), skala tekan 0,96 dengan pegas kembali, dan "reduce motion" (skala animator sistem 0) mematikan skala/stagger.
- **Perubahan keputusan lama:** batas gerak sebelumnya ≤200 ms dan skala tekan 0,94 (token Motion) diganti sesuai arahan motion baru: 200–300 ms dan 0,96. Tes `DesignTokensTest` disesuaikan.
- Penerapan: tombol (KeyButton, Power, tuas volume) kini mengecil saat ditekan; transisi layar masuk ease-out / keluar ease-in; stagger pada pintasan aplikasi, daftar TV, dan menu Pengaturan; peralihan warna chip, progres volume, onboarding, dan panel keyboard memakai spec yang sama.
- Tidak diubah (alasan di laporan): D-pad (cincin, bukan tombol terpisah), dialog konfirmasi (jendela Material, tidak punya titik pemicu), menu titik tiga (Material DropdownMenu sudah berskala dari jangkarnya).
- Probe 0.49: penyamaan versi.

## Byremote 106 / Probe 0.48
- **Logo pintasan = ikon asli aplikasi bila terpasang di HP** (usulan pengguna: logo asli seperti di Play Store). Ikon dibaca saat berjalan lewat `PackageManager.getApplicationIcon` dari YouTube, Netflix, Prime Video, Disney+/Hotstar, Vidio, Spotify, dan Play Store; artwork tidak disalin ke dalam aplikasi (merek dagang pemiliknya). Bila aplikasi tidak terpasang, tampil tanda sederhana gambar sendiri seperti sebelumnya. Manifest memakai `<queries><package>` hanya untuk sembilan paket itu (visibilitas paket Android 11+), bukan izin membaca semua aplikasi.
- Nama paket Disney+ Hotstar belum dapat saya pastikan (dicoba berurutan `com.disney.disneyplus`, `in.startv.hotstar`, `in.startv.hotstar.dplus`); yang lain sesuai pengetahuan saya, belum diuji di perangkat. Di render uji (tanpa aplikasi terpasang) yang tampil tetap tanda cadangan.
- Lingkungan build baru: Android SDK dipasang ulang (platform 36 dan 37.0, build-tools 36.0.0 dan 37.0.0); `gradle/verification-metadata.xml` ditambah 6 checksum POM BOM (guava-parent, groovy-bom, bc-jdk18on-bom, kotlinx-coroutines-bom, junit-bom), semuanya dicocokkan ke sha1 Maven Central.
- Probe 0.48: penyamaan versi.

## Byremote 105 / Probe 0.47
- **Pintasan aplikasi pada font besar (>1,15×):** tombol ditinggikan (112 dp, normal tetap 72 dp) dan nama boleh dua baris, sehingga "Prime Video" dan "Disney+ Hotstar" tidak lagi terpotong "…" (render uji `71-font-1-5x-remote.png`). Pada font normal tampilan tidak berubah.
- Probe 0.47: penyamaan versi.

## Byremote 104 / Probe 0.46
- **Teks terpotong pada font 1,5× dirapikan** (render uji `71-font-1-5x-remote.png`): nama TV di bilah atas kini boleh dua baris dan memakai ukuran sedikit lebih kecil ("102 Polytron TV" utuh); "Aplikasi aktif: YouTube" boleh dua baris, tidak lagi "Aplikasi akt…".
- Masih terpotong "…" pada font 1,5×: "Prime Video" dan "Disney+ Hotstar" (tinggi tombol tetap 72 dp, dua baris tidak muat bersama logo). Nama lengkap tetap ada di deskripsi aksesibilitas. Belum diperbaiki.
- Probe 0.46: penyamaan versi.

## Byremote 103 / Probe 0.45
- **Font besar (1,5×), render uji baru `71-font-1-5x-remote.png`:** label Kembali/Beranda terpotong ("KEMB…", "BERA…"). Perbaikan: label kapital pendek pada tombol sempit memakai skala font maksimal 1,15× (deskripsi aksesibilitas tetap utuh). Kini terbaca penuh.
- Masih terpotong dengan "…" pada font 1,5×: nama TV panjang, "Aplikasi aktif: …", "Prime Video", "Disney+ Hotstar"; tab panel bawah hanya berikon (nama tersedia lewat aksesibilitas). Belum diperbaiki.
- Tes silang Byremote→Probe (`ByremoteLinkTest`): ukuran tiap report HID sama dengan Report Map yang dibaca Probe.
- Probe 0.45: penyamaan versi.

## Byremote 102 / Probe 0.44
- **Logo aplikasi pada pintasan** (panel Apps layar Remote): YouTube, Netflix, Prime Video, Disney+ Hotstar, Vidio, Spotify, dan Play Store kini bertanda logo di atas nama (tombol lebih tinggi; nama panjang dipotong dengan "…" bila perlu). Logo dikenali dari nama atau tautan, jadi pintasan yang disunting tetap bertanda; aplikasi lain tetap tanpa logo.
- Logo adalah **tanda sederhana gambar sendiri** (Canvas), bukan artwork resmi; merek dagang milik pemiliknya. Hasil baru terverifikasi lewat render uji (`70-pintasan-logo.png`) dan `AppLogosTest`, belum di perangkat nyata.
- Probe 0.44: penyamaan versi.

## Byremote 101 / Probe 0.43
- **Log 99 (Xiaomi 25113PN0EG, Bluetooth klasik, TV id 5):** TV yang SUDAH terpasang (44:A9:72…, terpasang, ACL tersambung, HID `CONNECTED`) menyambung sendiri berkali-kali, tetapi aplikasi menolaknya 4× sebagai `hid_foreign_peer_rejected` lalu `ReconnectGaveUp`. Penyebab: alamat tersimpan untuk entri itu adalah **FF:DD:4D…**, alamat *acak statis LE* (dua bit teratas = 11) sisa pairing BLE; alamat Bluetooth klasik selalu publik, jadi alamat itu tidak mungkin valid untuk transport klasik, dan HP juga mencoba `hid_platform_connect` ke alamat tersebut (3× timeout). Log sesi lama memuat pola sama (peer 6C:4C:80… ditolak).
- Perbaikan (`BtHidManager`): untuk transport klasik, alamat tersimpan yang berupa alamat acak LE (a) tidak lagi dihubungi keluar (`hid_connect_skipped reason=stale_le_address`) dan (b) digantikan oleh peer yang menyambung (`hid_peer_adopted`), sehingga TV asli diterima. Peer berbeda dengan alamat tersimpan **publik** tetap ditolak (laptop/mobil tidak jadi TV). Tes `staleLeAddressIsNeverDialledAndTheRealTvIsAdopted` dan `aDifferentPublicPeerIsStillRejectedWhenTheSavedAddressIsPublic`.
- Catatan: alamat tersimpan di entri belum otomatis diperbarui; adopsi terjadi tiap sambungan. **Belum diuji di perangkat nyata.**
- Probe 0.43: penyamaan versi.

## Byremote 100 / Probe 0.42
- **Tinjauan tema gelap dan lanskap** (render uji; harness kini memberi latar sesuai tema seperti `AppRoot`, tanpa itu tema gelap tampak di atas putih, itu artefak tes). Tema gelap (Graphite, Senja, Biru gelap) terbaca baik: kontras teks, tombol, dan D-pad memadai.
- **Cacat lanskap diperbaiki:** pada ponsel lanskap (640×360 dp) baris Kembali/Beranda/Menu/Suara dan Volume berada di bawah D-pad dan harus digulir. Kini dua panel menaruh baris itu di panel kanan di atas panel keyboard, sehingga semua kontrol utama terlihat tanpa menggulir.
- **Cacat label:** tab "Aplikasi" di panel bawah terpotong ("APLIKAS"/"APLIKA") di potret dan lanskap → "Apps" (label tab; deskripsi aksesibilitas tetap "Aplikasi").
- Probe 0.42: penyamaan versi.

## Byremote 99 / Probe 0.41
- **UI/UX (poin 1, 3, 4, 5 dari tinjauan):**
  1. *Dinding teks:* komponen `LongHint` (dua baris + "Selengkapnya/Lebih sedikit") dipakai pada catatan Bluetooth (jenis perangkat, transport), batasan ADB, dan petunjuk Remote AC. Tes `LongHintTest` (grafis NATIVE agar teks terukur nyata).
  3. *Daftar tema:* kisi 2 kolom dengan chip vertikal (swatch di atas nama): delapan tema = empat baris, bukan delapan; font ≥1,3× tetap satu kolom.
  4. *Pairing Bluetooth klasik:* petunjuk "Di TV buka Pengaturan…" tidak lagi muncul dua kali (paragraf + kartu langkah); paragraf diganti satu kalimat. Kartu kosong yang tampil sebagai batang abu-abu saat belum ada perangkat dihilangkan.
  5. *Progres:* pindai AC menampilkan batang progres (kode ke-n dari N).
- Probe 0.41: penyamaan versi.

## Byremote 98 / Probe 0.40
- **Log sistem TV lewat ADB (HP → TV), baru:** Pengaturan → Menu → **Log sistem TV (ADB)**. Klien ADB ditulis sendiri (tanpa pustaka baru): CNXN → AUTH (tanda tangan token RSA, lalu kunci publik androidpubkey bila TV belum mengenal HP → dialog "Izinkan debugging" di TV) → `shell:` → WRTE/OKAY → CLSE; menjalankan `getprop` dan `logcat -d -v threadtime -t 8000`, menyaring per topik (Bluetooth/Remote/Wi-Fi) lalu membagikannya sebagai berkas. Soket diikat ke Wi-Fi; hanya IPv4 literal. Kunci ADB dibuat sekali dan disimpan terenkripsi (Keystore).
  - **Terbukti dengan tes:** struct kunci publik dan tanda tangan token IDENTIK byte-demi-byte dengan pustaka referensi adb-shell (Google, Apache-2.0) pada kunci yang sama; alur penuh terhadap adbd tiruan yang memverifikasi tanda tangan memakai kunci yang diurai dari blob kita (kunci baru → kirim kunci publik; kunci dikenal → hanya tanda tangan; chunking WRTE/OKAY; potong di 4 MB; tak disetujui → `NotApproved`; port tertutup → `ConnectFailed`). 13 tes klien/kunci + 4 tes saringan/alamat.
  - **Belum terbukti:** TV Polytron/HKC menerima ADB jaringan (TV hotel sering mengunci Opsi pengembang). **Tidak didukung:** "Wireless debugging" berkode pairing (TLS).
- Layar ADB ditata sebagai 4 langkah + indikator progres, bukan satu paragraf panjang.
- Probe 0.40: penyamaan versi.

## Byremote 97 / Probe 0.39
- **Tinjauan visual layar sekunder** (render uji): tambah TV, Pairing Bluetooth (klasik/LE), Pairing Wi-Fi, Cari TV, Kesehatan, Log, Tentang, Pusat Input (mouse/keyboard), IR TV. Cacat yang ditemukan dan diperbaiki: tab Pusat Input terpotong ("KEYBOA", "GAMEPA") → "Mouse / Ketik / Game / Media"; tombol "ENTE" terpotong → "Ent". Layar lain tidak menunjukkan cacat yang perlu diubah.
- Probe 0.39: penyamaan versi.

## Byremote 96 / Probe 0.38
- **Tidak ada lagi tampilan gabungan "Wi-Fi + BT"** (permintaan 16 Des: merusak). Chip `WIFI_BLUETOOTH` dihapus dari model, UI, dan string; chip selalu satu jalur sesuai saluran navigasi aktif. Tes `wifiAndBluetoothAreNeverShownAsOneCombinedLink` menjaga ini.
- **TV lama yang memuat Wi-Fi + Bluetooth bersamaan dipisah otomatis, sekali** saat aplikasi dibuka: entri Bluetooth baru "<nama> (Bluetooth)" dengan konfigurasi `mac=` utuh, TV Wi-Fi asli (termasuk pairing) tidak berubah, tidak ada yang dihapus (`MixedTvSplitter`, log `tv_split_mixed`). TV dengan Wi-Fi + IR tidak disentuh. Tes `MixedTvSplitterTest` (3).
- Kode gabung Bluetooth yang tak terpakai (menu "Gabungkan ke…", pembersih entri otomatis) dihapus.
- Probe 0.38: penyamaan versi.

## Byremote 95 / Probe 0.37
- **Rapikan UI/UX (tinjauan visual lewat render uji Robolectric):**
  - Pengaturan, bagian *Saluran*: dua baris sama-sama bernama "Wi-Fi" (Remote v2 dan vendor Samsung/LG) → yang kedua kini "Wi-Fi (Samsung/LG)".
  - Pengaturan, bagian *Menu*: baris "Pilih TV" kini punya subjudul seperti baris lain.
  - Halaman Bluetooth ditata dalam bagian *Pairing dan pengecekan*, *Jenis perangkat dan jalur*, *Lanjutan*; tombol "Sambungkan Bluetooth ke TV ini" (menyiratkan penggabungan ke TV aktif, padahal entri Bluetooth sengaja terpisah sejak build 90) diganti "Pairing Bluetooth baru".
  - Tes pembuat tangkapan layar menambah layar Pengaturan penuh, Bluetooth penuh, dan papan ketik aplikasi.
- Tinjauan visual yang menemukan **tidak ada cacat**: papan ketik aplikasi, Pilih TV, layar AC (3 fase), Kirim berkas, Remote (Wi-Fi saja).
- Probe 0.37: penyamaan versi.

## Byremote 94 / Probe 0.36
- **Tinjauan + perbaikan (tanpa log baru):**
  - *Penolakan pairing harus persisten:* dialog "Pasangkan ulang" (yang menghapus TV) sebelumnya bisa muncul setelah 3 penolakan dalam ±7 dtk; TV yang sedang boot atau Wi-Fi yang goyah bisa memicunya. Kini juga disyaratkan penolakan pertama sudah ≥30 dtk (`PAIRING_REJECTED_MIN_SPAN_MS`). Tes `fastRejectionsWithinTheMinimumSpanDoNotStopReconnecting` dan `repeatedPairingRejection…` diperketat.
  - *Pindai AC berhenti setelah satu putaran:* sebelumnya berputar selamanya dan menembak IR tanpa henti; kini berhenti dengan pesan setelah semua kode dicoba (`ac_scan_exhausted`).
  - *Nama entri Bluetooth:* tidak lagi menjadi "X (Bluetooth) (Bluetooth)" (`TvNaming`, tes `TvNamingTest`).
- Probe 0.36: penyamaan versi.

## Byremote 93 / Probe 0.35
- **Riset hubungan remote ↔ TV** (`docs/riset-hubungan-remote-tv.md`): perbandingan baris-demi-baris dengan pustaka referensi androidtvremote2.
- **Cacat Wi-Fi ditemukan:** deteksi idle hanya menghitung pesan dari TV dengan batas 10 dtk. Referensi memakai 16 dtk dan menghitung aktivitas KLIEN juga, karena TV tidak mengirim ping saat perintah mengalir. Log Oppo: ping terakhir 1797357907, tombol dikirim 909–915, lalu `atv_idle_timeout` 917 → putus palsu setelah rentetan tombol. Kini batas 16 dtk, pembaca bangun tiap 4 dtk, dan tulis/baca sama-sama menunda idle (`ControlSession.idleLimitMs`/`pollMs`). Tes: `clientActivityKeepsTheSessionAliveWhileTheTvIsSilent`, `silenceInBothDirectionsClosesAsIdle`.
- **Layar Remote:** nama TV tidak lagi terpotong jadi "1…" di layar 360 dp (chip koneksi pindah ke baris info saat terhubung; tetap di atas saat terputus); "Aplikasi aktif" menampilkan nama ramah (YouTube, Play Store, Beranda, Netflix, …) bukan nama paket (`TvAppNames`, tes `TvAppNamesTest`).
- Probe 0.35: penyamaan versi.

## Byremote 92 / Probe 0.34
- **Log 01:34 (build 91):** pairing ulang Wi-Fi berhasil (`pairing_lost_prompt` → `tv_forgotten` → `pair_result outcome=Paired`) dan Wi-Fi kembali `OK`; ini membenarkan dugaan pairing hilang di TV. Sesi itu juga memuat uji Remote AC: 13 kode Flipper terkirim benar (`ir_send result=Sent`, durasi sesuai) tetapi tidak satu pun membuat AC merespons; jadi bukan masalah pemancar IR, melainkan kodenya tidak cocok.
- **Remote AC ditulis ulang dengan basis data SmartIR (MIT, 396 model Broadlink):** merek Hisense, Midea, Gree, Chigo, AUX, TCL, Haier, Daikin, Panasonic, LG, Samsung, dst. (`ir-db/ac-smartir/`, provenance + hash diperiksa). Alur: pilih merek (atau semua) → **pindai otomatis** (satu kode uji tiap 3 detik, kode identik hanya sekali) → tekan Berhenti saat AC berbunyi → Pakai kode ini → papan kontrol dengan **suhu − / +, mode (dingin/panas/kering/kipas/otomatis), kipas, Nyalakan, Matikan**; setiap perubahan mengirim keadaan lengkap lewat IR; pilihan model dan keadaan disimpan. Pindai berhenti otomatis saat layar ditinggalkan.
  - Dekoder Broadlink (`BroadlinkIr`): satuan 2^-15 dtk, header terverifikasi pada data nyata (≈9 ms + 4,5 ms), padding Base64 yang salah di sebagian berkas ditoleransi (LG 1067). 149.160 dari 153.253 string perintah terdekode; sisanya bukan kode IR.
  - Kode Flipper (13 berkas) dan wizard lama dihapus.
  - **Belum terbukti:** salah satu dari 396 model cocok dengan AC Polytron Anda; Polytron tidak ada di daftar SmartIR. Pembawa 38 kHz diasumsikan.
- Tes baru: `BroadlinkIrTest` (+regresi LG 1067), `AcModelTest`, `AcStateTest`, `AcCatalogTest`.
- Probe 0.34: penyamaan versi.

## Byremote 91 / Probe 0.33
- **Log 01:21 (build 89), Wi-Fi TV 42 tidak bisa tersambung:** 88 kali TLS selesai (`tls_connected`, TLSv1.3) lalu TV langsung memutus (`atv_read_failed SSLProtocolException`, `rx_frames=0`, 80–350 ms), dengan percobaan tak berujung (≥18 kegagalan beruntun) dan tanpa petunjuk ke pengguna. Pola ini cocok dengan TV yang tidak lagi mengenali sertifikat klien HP (pairing hilang di TV, mis. direset); itu kesimpulan dari pola log, bukan terbukti. Sesi yang sama sebelumnya bekerja (`atv_ready`), jadi aplikasi tidak rusak; yang hilang adalah pairing di sisi TV.
- Perbaikan: penyebab baru `PAIRING_REJECTED` (SSLException tanpa satu frame pun). Setelah 3 penolakan beruntun aplikasi berhenti mencoba (`reconnect_pairing_lost`) dan menampilkan dialog **TV tidak mengenali HP ini** dengan tombol **Pasangkan ulang** (menghapus entri TV lama dan memulai tambah TV). Tes `repeatedPairingRejectionStopsReconnectingAndReportsTheCause` dan `anOtherFailureBetweenRejectionsResetsThePairingCounter`.
- Probe 0.33: penyamaan versi.

## Byremote 90 / Probe 0.32
- **Wi-Fi dan Bluetooth satu TV kini entri TERPISAH lagi** (permintaan 16 Des: digabung memicu galat). Ini membalik permintaan sebelumnya (build 82 menggabung); pairing Bluetooth tidak lagi menempel ke TV Wi-Fi aktif dan menu "Gabungkan ke ..." dihapus. Entri Bluetooth baru diberi nama "<nama TV aktif> (Bluetooth)" supaya mudah dibedakan; pairing ulang memakai entri Bluetooth yang sudah ada (tidak membuat duplikat). TV yang sudah punya kedua saluran dari build lama tetap utuh.
- **Konsekuensi:** tanpa penggabungan, tidak ada fallback otomatis Wi-Fi → Bluetooth (mis. Power/Volume saat Wi-Fi putus) antar dua entri; pilih entri Bluetooth secara manual bila Wi-Fi TV mati.
- Probe 0.32: penyamaan versi.

## Byremote 89 / Probe 0.31
- **Keyboard aplikasi kini mengetik langsung seperti keyboard Android TV (Wi-Fi):** log Oppo 16 Des menunjukkan 14 huruf terkirim sebagai kode tombol (`mode=keys`, tanpa galat) tetapi tidak muncul di kolom pencarian YouTube/Play Store, sementara Backspace (DEL) bekerja. Papan ketik aplikasi sekarang memakai perintah `live`: bila TV sudah mengumumkan kolom teks aktif (counter IME dari `ime_key_inject`/`show_request`), teks disisipkan lewat IME seperti pustaka referensi androidtvremote2 (`atv_type_live`); tanpa kolom aktif jatuh ke kode tombol. Tes `typeLiveUsesImeWhenTvAnnouncedAField`. **Belum terbukti di TV Polytron/HKC**; kalau masih gagal, kirim log: cari `atv_type_live` dan nilai `ime_counter`/`field_counter` di `atv_text_send`.
- **Menu dirapikan:** Pengaturan kini diawali bagian **Menu** (Pilih TV, Pusat Input, Remote AC (IR), Kirim berkas ke TV, Pintasan aplikasi), masing-masing halaman sendiri. Tombol AC dan Kirim berkas dihapus dari panel Remote. Pengaturan Bluetooth (pairing, jenis perangkat, jalur LE/klasik, cek dukungan) dipindah ke halaman **Bluetooth** sendiri.
- Log Oppo: 64 `strictmode_thread` berasal dari kerangka ColorOS (`ActivityThread$AndroidOs`), bukan kode aplikasi; 2 `atv_idle_timeout` = TV diam >10 dtk. `emitter_ir=false` dan izin `BLUETOOTH_CONNECT=tidak`: HP Oppo itu tidak punya pemancar IR dan izin Bluetooth belum diberikan, jadi Bluetooth/IR tidak bisa dipakai di sana.
- Probe 0.31: penyamaan versi.

## Byremote 88 / Probe 0.30
- Telaah menyeluruh log 20:47 (5.176 baris, 3 build berbeda di dalamnya). Rekap WARN/ERROR: 3 `crash` NPE `getStatePrefs` hanya dari build lama (sudah diperbaiki di build 78); `strictmode_thread` DiskReadViolation: `restoreLastTv` membaca SharedPreferences di main thread, kini di `Dispatchers.IO` (juga pembacaan pilihan kode AC); `svc_idle_stop` 300 dtk = layanan berhenti sendiri saat tidak dipakai (disengaja); `tls_failed`/`atv_open_failed`/`reconnect_failed` = TV Wi-Fi tidak terjangkau (EHOSTUNREACH/TIMEOUT), pemulihan bertahap bekerja.
- **Tidak diubah (tidak terbukti perlu):** 39 `strictmode_vm` UntaggedSocket (peringatan StrictMode build debug, tidak memengaruhi fungsi) dan `IDLE_TIMEOUT` pendek (TV diam setelah handshake; menaikkan batas hanya menunda deteksi putus).
- Probe 0.30: penyamaan versi.

## Byremote 87 / Probe 0.29
- **Akar putus Bluetooth LE yang tidak mau menyambung lagi (dari log 20:47):** setelah TV memutus, iklan BLE dimulai ulang dengan callback yang sama dan selalu gagal `ble_adv_failed error=3` (ALREADY_STARTED), jadi HP tidak beriklan dan TV baru menyambung >100 dtk kemudian. Sebaliknya, setiap kali pendaftaran HID dibuat baru (iklan baru) TV menyambung <1 dtk (4 kejadian di log: 0,9 dtk, 1 dtk, ...). Perbaikan: iklan lama dihentikan lalu dimulai dengan callback BARU, dan diulang sekali bila gagal (`ble_adv_retry`). Ini kesimpulan dari pola log; **belum diuji di perangkat nyata**.
- Entri "Bluetooth" (id 43) tetap terpisah dari TV Wi-Fi (42) karena entri lama tidak otomatis digabung. Menu ⋮ **Gabungkan ke <nama TV>** pada entri Bluetooth-saja kini tidak perlu mengaktifkan TV Wi-Fi dulu: tujuannya TV Wi-Fi/IR pertama di daftar.
- Probe 0.29: penyamaan versi.

## Byremote 86 / Probe 0.28
- **Remote AC lewat IR (percobaan)**, tombol "Remote AC (IR)" di panel pintasan layar Remote. Wizard coba-kode: kirim sinyal nyala dari tiap berkas AC (urutan awal Hisense, Tornado/Gree, Daikin, Panasonic; itu hanya dugaan prioritas, bukan bukti protokol Polytron), pengguna menjawab apakah AC merespons; berkas yang cocok disimpan dan seluruh tombolnya (mode/suhu/kipas sesuai isi berkas) ditampilkan. Aplikasi hanya meneruskan sinyal rekaman, bukan encoder terstruktur.
- Data: 13 berkas AC dari Flipper-IRDB (Lucaslhm, CC0) di `ir-db/ac/`. 156 berkas lama dilewati karena CC0 repositori itu hanya mencakup commit setelah 2319685. Provenance dan hash diperiksa `check-ir-provenance.py`.
- **Belum terbukti:** berkas mana pun cocok dengan AC Polytron Anda. Hanya satu berkas Hisense (DG11R1-01) yang boleh diimpor; berkas Hisense/Kelon lain lisensinya tidak dinyatakan. Perekaman sinyal asli (penerima IR) tetap satu-satunya jalan pasti.
- Tes: `AcProfilesTest` (termasuk semua berkas AC nyata terurai dan punya sinyal uji yang bisa dikirim).
- `scripts/build-both.sh` kini juga menjalankan tes `:driver-ir`, `:driver-vendor`, dan `:core-protocol` (sebelumnya tidak masuk daftar, sehingga hasil tes modul itu bisa basi).
- Probe 0.28: penyamaan versi.

## Byremote 85 / Probe 0.27
- **Zip sumber tiap build** (`scripts/make-source-zips.sh`, otomatis dari `build-both.sh`): `byremote-tv-source-<kode>.zip` (seluruh proyek) dan `hidprobe-<versi>-source.zip` (Probe mandiri), untuk cadangan bila sesi hilang. Keduanya dibuktikan terbangun dari hasil ekstrak. Lihat `docs/pulihkan-dari-zip.md`.
- Perbaikan pemeriksa: nama peristiwa log berbagi berkas kini literal (`share_served`, `share_peer_rejected`, `share_idle_stop`); perilaku sama dengan build 84. Probe 0.27: penyamaan versi.

## Byremote 84 / Probe 0.26
- **Kirim berkas ke TV** (percobaan; tombol "Kirim berkas ke TV" di panel pintasan layar Remote):
  - **Wi-Fi:** HP menyajikan satu berkas lewat server HTTP sementara (token acak 128-bit di URL, hanya GET/HEAD, mendukung Range, hanya IP TV aktif yang dilayani, berhenti otomatis setelah 10 menit tanpa permintaan atau lewat tombol Hentikan), lalu TV diminta membuka tautannya lewat fitur app link. Tes `FileShareServerTest` (8) lulus. **Belum terbukti** TV Polytron/HKC membuka tautan `http://`.
  - **Bluetooth:** membuka menu Bagikan sistem; berhasil hanya bila TV menerima berkas Bluetooth (OPP). Profil HID kita tidak bisa mengirim berkas.
- **Riset AC inframerah:** `docs/riset-ir-ac.md`. Protokol Polytron tidak ditemukan; belum ada kode AC (butuh model/rekaman remote dan HP ber-IR).
- Probe 0.26: penyamaan versi.

## Byremote 83 / Probe 0.25
- Telaah ulang semua putus di log 15 Des (build 80): Wi-Fi 71 sesi → 56 `IO_ERROR` tanpa data sama sekali (27 `EHOSTUNREACH`, 29 `TIMEOUT`; TV mati/tidur atau di luar jangkauan, 9 di antaranya saat HP tanpa Wi-Fi), 11 `IDLE_TIMEOUT`, 4 `LOCAL_CLOSE` (tutup oleh aplikasi). Bluetooth: 1 putus karena pengguna menghapus entri TV 41 (`UserDisconnect`), selebihnya TV memutus lalu HP mencoba menyambung balik.
- **Bluetooth LE:** HP (peripheral) tidak lagi mencoba menyambung keluar ke TV. Di log tiap upaya timeout 15 dtk ×3 lalu `ReconnectGaveUp` dan tidak pernah berhasil; sambungan baru jadi saat TV memulai. Status tetap "Terdaftar/menunggu TV", beriklan terus, sambungan dari TV tetap diterima (`hid_connect_skipped` di log). Klasik tidak berubah. Tes `blePeripheralNeverDialsOutAndStillAcceptsTheTv`.
- **Tidak diubah (disengaja):** menggagalkan cepat saat tak ada Wi-Fi akan merusak kasus TV tersambung ke hotspot HP.
- Koreksi: batas kegagalan sambung BT di log adalah 3 (`max=3`), bukan 5 seperti saya tulis sebelumnya.
- Probe 0.25: penyamaan versi.

## Byremote 82 / Probe 0.24
- **Satu TV, satu entri.** Dari log 15 Des: setiap pairing Bluetooth lewat Pilih TV membuat entri TV baru bernama "Bluetooth" (id 41 dan 43) di samping TV Wi-Fi (id 42). Kini pairing Bluetooth otomatis menaruh saluran Bluetooth **di bawah TV aktif** yang sudah punya saluran Wi-Fi/vendor/IR (nama sama); entri "Bluetooth" bawaan sisa pairing lama dibersihkan. Bila tidak ada TV aktif dengan saluran lain, tetap dibuat entri sendiri.
  - Asumsi yang dicatat: dengan TV aktif berkanal Wi-Fi, pairing BT dianggap untuk TV itu. Untuk TV kedua, pilih/aktifkan TV lain dulu atau tambah TV dulu.
  - Menu ⋮ di Pilih TV: **Gabungkan ke TV aktif** untuk entri BT-saja yang sudah ada.
- **Mode mouse:** gerak jari tidak lagi dipotong per peristiwa (log menunjukkan `hid_mouse_move dx=0 dy=0`); sisa pecahan disimpan dan ada akselerasi berbasis kecepatan (pelan ≈1×, cepat sampai 3×). Dipakai di touchpad Remote dan Pusat Input. Tes `PointerMotionTest`.
- **Belum dikerjakan/tak terbukti:** log menunjukkan sambungan BLE baru jadi ketika TV sendiri memulai koneksi; upaya sambung dari sisi HP berulang kali timeout (dugaan, belum terbukti penuh). Perilaku itu tidak diubah di rilis ini; belum diuji pada perangkat nyata.
- Probe 0.24: penyamaan versi.

## Byremote 81 / Probe 0.23
- TV yang sedang **"Mencari aksesori"** (foto 15 Des) tidak menemukan HP. Dua perubahan, keduanya agar HP terlihat:
  - Banner terputus di layar Remote punya tombol **Tampil di TV** (bila ada saluran Bluetooth): mendaftarkan HP sebagai perangkat HID dan meminta mode terlihat (dialog sistem).
  - Pairing Bluetooth klasik kini meminta mode terlihat otomatis saat dimulai (bila belum terlihat); sebelumnya harus mengetuk "Jadikan HP terlihat".
- **Batas yang belum terbukti:** apakah daftar aksesori TV Polytron menampilkan HP sebagai keyboard/gamepad/remote bergantung pada Class of Device dan appearance, yang tidak bisa diatur dari aplikasi biasa (BleHidPlatform: "Appearance GAP tidak bisa diatur dari aplikasi"). Belum ada log yang membuktikan penyebab sebenarnya. Perlu log Byremote dari saat TV mencari (cari `bt_discoverable_requested`, `hid_state`, `bt_acl`).
- Tes: `disconnectedWithBluetoothOffersShowToTv`, `showToTvIsHiddenWithoutABluetoothChannel`.
- Probe 0.23: penyamaan versi.

## Byremote 80 / Probe 0.22
- Power kini punya jalur cadangan: bila jalur utama (Wi-Fi) mengembalikan **Failed** (tidak terkirim), perintah diulang SEKALI di jalur berikutnya (Bluetooth, lalu IR). Dasar: log 15 Des, TV mati + Wi-Fi putus, Power gagal tanpa mencoba jalur lain (`fallback=false`). **Timeout tidak diulang**, karena toggle daya bisa terlanjur sampai dan TV akan menyala lalu mati lagi. Tes: `failedPowerOnWifiIsRetriedOnBluetooth`, `failedPowerOnFallsBackToIrWhenWifiIsNotConnected`, `timedOutPowerIsNeverRetried`.
- Catatan jujur: jalur cadangan hanya membantu bila Bluetooth/IR memang tersambung/tersedia saat itu. Di log 15 Des Bluetooth sedang terputus, jadi kasus itu tetap gagal; dan apakah TV Polytron bisa dinyalakan lewat Bluetooth HID belum teruji.
- Layar Kesehatan koneksi: baris baru **Mode hemat daya** (peringatan + tombol ke pengaturan hemat daya) bila `PowerManager.isPowerSaveMode` aktif. Ini dugaan penyebab sambungan tersendat, belum terbukti.
- Probe 0.22: penyamaan versi.

## Byremote 79 / Probe 0.21
- Satu TV, satu hubungan: bila Wi-Fi (Remote v2) dan Bluetooth HID tersambung bersamaan, chip status di layar Remote menampilkan "Wi-Fi + BT" (sebelumnya hanya satu jalur). Bila salah satu putus, chip menunjukkan jalur yang masih hidup. Tes `oneTvWithBothWifiAndBluetoothShowsOneCombinedLink`.
- Dari log 15 Des: build 78 tidak crash lagi (3 crash `statePrefs` semuanya dari build 75-77); perintah Home/Menu/Volume berhasil lewat Bluetooth saat Wi-Fi putus (fallback bekerja).
- Probe 0.21: penyamaan versi.

## Byremote 78 / Probe 0.20
- **Perbaikan crash saat aplikasi dibuka** (log Android 15 Des): `NullPointerException` di `AppViewModel.restoreLastTv` karena `statePrefs` dideklarasikan setelah blok `init` yang langsung memakainya. Diperkenalkan di Byremote 74 (fitur ingat TV terakhir). Deklarasi dipindah ke atas `init`.
- Pemeriksa baru `scripts/check-init-order.py` (dijalankan oleh `build-both.sh`); terbukti gagal pada kode lama. Tes Robolectric tidak bisa membuat `AppContainer` (AndroidKeyStore tidak ada), jadi urutan diperiksa dari sumber.
- Probe 0.20: penyamaan versi.
- Catatan: APK 74-77 bisa crash saat dibuka; pakai 78.

## Byremote 77 / Probe 0.19
- Bluetooth HID: tombol Rewind, Fast-forward, dan Stop di layar Remote kini terkirim (Consumer 0x00B4/0x00B3/0x00B7, sudah ada di deskriptor; sebelumnya tidak dipetakan sehingga mati). Channel, Guide, Info, Input, Settings dan tombol warna tetap tidak didukung (belum ada bukti host Android menerimanya).
- Tes baru `transportKeysMapToConsumerUsages`.

## Byremote 76 / Probe 0.18
- Pusat Input lanskap: tab Mouse menaruh touchpad di kiri dan tombol di kanan (tidak lagi menjadi pita tipis); tab Media 6 tombol per baris. Gamepad sudah bergulir.
- Pemeriksaan dependensi (Maven, 2026-12-11): Compose BOM 2026.12.00 tersedia (kini 2026.09.00) tetapi tidak bisa diunduh di lingkungan ini, jadi tidak dinaikkan. Kotlin 2.5.0 tersedia; naik butuh KSP/AGP selaras, belum dicoba. protobuf 5.38.0-RC1, Robolectric 4.19-beta-1, lifecycle 2.12 alpha: bukan stabil, dilewati. Room 2.8.5, activity 1.13.0, coroutines 1.11.0, BouncyCastle 1.87, JUnit 4.13.2 sudah terbaru.

## Byremote 75 / Probe 0.17
- Probe: `createBond(TRANSPORT_LE)` dijaga dengan API 37 (sebelumnya API 33; lint `NewApi` menandainya error). Di bawah API 37 pemasangan tetap otomatis (AUTO), jadi jalur "paksa LE" belum berlaku di Android 16.
- `lintDebug` kini lulus (exit 0).

## Byremote 74 / Probe 0.16
Perbaikan dari peninjauan independen yang diverifikasi di kode:
- Impor TV tidak lagi crash di Android 9-12 (`readNBytes` baru ada di API 33; diganti pembacaan berbatas manual).
- TV yang dibuka saat aplikasi mulai kini diingat sendiri (id TV terakhir dibuka); "Pindah ke atas" dan impor tidak lagi bisa mengganti TV awal. `lastUsedAt` hasil impor dijepit ke waktu sekarang.
- Ketikan Wi-Fi di Pusat Input diserialkan (urutan huruf dan Backspace tidak tertukar).
- Pemicu sambung ulang BLE tidak lagi memutus sambungan baru akibat jadwal dari sambungan lama (stempel per sambungan).
- Pusat Input lewat Wi-Fi: petunjuk benar ("butuh Bluetooth HID"), dan tombol pengubah/pintasan dinonaktifkan karena Remote v2 tidak membawa Ctrl/Alt/Shift/Win.
- Impor: duplikat dikenali lintas ruang (mDNS dan MAC Bluetooth); aturan nama+merek kosong ikut IP. Tes baru: lintas ruang, batas ukuran, batas jumlah TV.
- Probe 0.16: penyamaan versi.

## Byremote 73 / Probe 0.15
- Pilih TV: **Ekspor daftar TV** (JSON lewat pemilih berkas) dan **Impor daftar TV**. Isi: ruang, TV, saluran; tanpa sidik jari sertifikat dan kunci pasangan Wi-Fi (pasangkan ulang TV Wi-Fi setelah impor). Impor memvalidasi seluruh berkas dulu, hanya menambah, melewati TV yang sudah ada, dan tidak pernah menimpa atau menghapus. Log hanya jumlah.
- Probe 0.15: penyamaan versi.

## Byremote 72 / Probe 0.14
- Pilih TV: menu baris punya "Pindah ke atas"; daftar kini diurutkan menurut terakhir dipakai (nama bila sama). Hanya mengubah waktu pakai, tidak ada data yang dihapus atau diubah.
- Log: `tv_moved_top`, `tv_renamed`, `tv_forget_requested` (hanya id dan jumlah TV tersimpan, tanpa nama). Hapus tetap meminta konfirmasi.
- Probe 0.14: penyamaan versi.

## Byremote 71 / Probe 0.13
- Pusat Input > Keyboard: tata letak lanskap dua kolom (ketik, pengubah, penyuntingan | panah, F1-F12 dalam dua baris, pintasan); potret tetap satu kolom bergulir.
- Keyboard lewat Wi-Fi (Remote v2): F1-F12, Esc, Tab, Backspace, Delete, Home, End, PgUp, PgDn, Insert, panah, Enter, dan teks lewat tombol Android. Pengubah (Ctrl/Alt/Shift/Win) tidak bisa lewat Wi-Fi dan diberi pesan. Mouse, gamepad, media tetap hanya Bluetooth HID.
- Probe 0.13: penyamaan versi.

## Byremote 70 / Probe 0.12
- Bluetooth HID: tombol Hapus (Backspace) kini terkirim sebagai tombol keyboard 0x2A; sebelumnya dipetakan ke null sehingga dianggap tidak didukung dan hanya menampilkan pesan "tidak terhubung" (log 7 Des: tidak ada satu pun scan=0x2A).
- Touchpad di layar Remote kini punya panah atas/bawah/kiri/kanan di tepi, sama seperti touchpad layar penuh.
- Probe 0.12: hanya penyamaan versi.

## Byremote 69 / Probe 0.11
- Layanan latar tidak lagi berhenti sendiri (svc_idle_stop, 5 menit) selama masih ada saluran non-IR yang tersambung; sebelumnya HID yang sedang Connected ikut diputus saat layar tidak terlihat.
- Probe dinaikkan ke 0.11 agar pasangan versi sama dengan Byremote 69 (tanpa perubahan perilaku).

## Probe 0.10
- Tombol Pasangkan di tab BLE memaksa jalur LE (API 33+); sebelumnya bond otomatis bisa memilih BR/EDR pada perangkat dual sehingga layanan HID LE tidak dikenali.
- 15 detik setelah bond, log `DIAGNOSA` menyebut apakah perangkat input muncul dan langkah berikutnya (nyalakan Perangkat input).

## Byremote 68
- BLE HID: bila host sudah terpasang tetapi 12 detik tanpa membaca layanan HID dan tanpa langganan, sambungan diputus sekali supaya host menyambung ulang sebagai perangkat terpasang (pola yang dulu berhasil). Percobaan; log `ble_idle_check` dan `ble_idle_kick`.

## Byremote 67
- Kesehatan koneksi: TV Bluetooth-saja tidak lagi menampilkan peringatan Wi-Fi/jaringan/TV ditemukan saat sesi belum berjalan; saluran diambil dari TV aktif yang tersimpan.

## [Belum dirilis]
### Diperbaiki
- Gerak mouse lewat BLE tidak lagi "hanya gerak sedikit": notifikasi GATT hanya boleh satu sekali jalan (menunggu onNotificationSent) sedangkan layar sentuh menghasilkan puluhan gerak per detik, jadi sebagian besar gerak ditolak (`ble_notify_busy`). Gerak yang menunggu kini dijumlahkan (MouseReportMerger) dan dikirim begitu giliran kosong; klik dan perubahan tombol tetap dikirim sendiri dan berurutan.
- Pemasangan LE berulang tidak lagi menambah entri TV baru: alamat penerima LE acak dan berganti, jadi entri Bluetooth yang ada dipakai ulang (alamat diperbarui). Klasik hanya memakai ulang alamat yang sama (log nyata: tv=37..40 dalam satu sesi). (pemburu bug, 4 area)
- Bluetooth: mengganti jenis perangkat/mode kompatibel/transport kini mendaftar ulang sambil mempertahankan TV tujuan (`BtHidManager.restart`), sebelumnya sambungan putus dan tidak pernah tersambung lagi. Sambungan masuk dari perangkat lain ditolak bila TV tujuan sudah ditentukan; pairing tidak lagi menyimpan perangkat asing sebagai TV. Semaphore notifikasi BLE direset saat putus.
- Cek dukungan HID: proxy yang datang terlambat ditutup (bocor sebelumnya), `unregisterApp` hanya bila probe sendiri yang mendaftar, probe dibatalkan bila sesi HID aplikasi mulai, hasil tidak lagi diambil dari sesi lama yang gagal.
- Sesi Wi-Fi: soket TLS yang selesai tepat saat pembatalan ditutup (bocor), pengamat status ATV dihentikan saat nonaktif, penutupan sesi di thread IO, `activate`/`deactivate` diserialkan, status "menyambung"/hitung mundur milik loop lama tidak menimpa loop baru.
- Samsung/LG dan pemindaian: batas waktu TOTAL handshake WebSocket dan permintaan HTTP pemindaian (host yang menetes 1 byte tidak lagi menahan tanpa batas); token Samsung tidak dikirim bila pin sertifikat hilang. Mode demo membuang koneksi HID TV sebelumnya; instance jaringan bernama `demo-tv` tidak lagi dijadikan TV demo.
- UI: "Suara lewat HP" kini berlaku pada tombol mikrofon (sebelumnya salah pasang di tahan-ulang D-pad/volume); TV yang dihapus lewat Pasang ulang tidak diaktifkan lagi; ganti nama TV aktif tidak kembali ke nama lama; mengubah pengaturan tidak mereset mode navigasi sementara; indeks sunting pintasan ikut bergeser saat geser/hapus; izin Bluetooth LE diminta terhadap transport baru; ketuk ganda "Selesai" IR dan layar yang sama tidak menggandakan; hasil uji koneksi TV lain dibersihkan.

### Diperbaiki
- Papan ketik aplikasi kini benar-benar bawaan: di mode panel "mengintip" tab Ketik menampilkan tombol "Buka papan ketik aplikasi" (bukan kolom teks yang memunculkan keyboard HP), dan permintaan keyboard dari TV menaikkan panel ke papan ketik aplikasi tanpa memanggil keyboard HP. Keyboard HP hanya bila dipilih lewat "Pakai keyboard HP". Panel yang tersembunyi kini ikut muncul saat TV meminta keyboard.
- `scripts/allowed-permissions.txt`: izin `INTERNET` kembali ke daftar (terhapus tidak sengaja di komit 70eba6b sehingga `audit-release.sh` gagal pada gerbang izin). Baseline ukuran APK rilis dinaikkan dari 3,31 MB ke 3,87 MB karena fitur baru (driver Samsung/LG, Bluetooth LE, cek dukungan HID, gamepad); batas keras 8 MB tetap.

### Diperbaiki
- Ketukan beruntun pada "Sambungkan ulang" diabaikan 3 detik (log nyata: 4 ketukan dalam 7 detik mengulang penyambungan LE dari nol). Gerak mouse kini dicatat (`hid_mouse_move`, tiap ke-25) dan kegagalan kirim (`hid_mouse_move_failed`).

### Ditambahkan
- Probe 0.9: Daftar uji di tab Input (✓ terlihat / ○ belum) untuk gerak kursor, klik kiri/kanan/tengah/mundur/maju, seret, gulir vertikal/horizontal, huruf, angka, Enter, Backspace, Esc/Tab/Spasi, panah, Home/End/PgUp/PgDn, F1-F12, pengubah, kombinasi, tombol media, tombol gamepad, D-pad, stik kiri/kanan, pelatuk. Tiap kemampuan yang baru terlihat dicatat `TERLIHAT: ...` di log. Cocok untuk menguji Pusat Input Byremote.
- Pusat Input (layar baru, ikon keyboard di layar Remote): mouse/touchpad lengkap (gerak, klik kiri/kanan/tengah/mundur/maju, gulir dua jari, seret, tahan), keyboard penuh (ketik langsung, Ctrl/Alt/Shift/Win, F1-F12, navigasi, pintasan), gamepad virtual (D-pad, A/B/X/Y, bahu, stik analog) dan tombol media. Jenis perangkat HID baru "Semua" memuat keyboard, media, mouse, dan gamepad sekaligus. Report mouse kini 5 tombol + roda + AC Pan. Lihat docs/input-center.md.
- Probe 0.8: tombol "Simpan" di tab Log menyimpan log lengkap ke berkas pilihan pengguna (Unduhan/Drive) lewat pemilih sistem.
- Petunjuk pemasangan lama: panduan LE Byremote dan tab BLE Probe 0.7 menyebut bahwa pemasangan lama membuat perangkat tidak tampil sebagai perangkat baru dan perlu di-Lupakan di kedua HP (log nyata: Xiaomi 17 masih menyimpan `POCO F4 GT` dengan alamat lama). Probe menampilkan daftar perangkat yang sudah terpasang.
- Layar Remote pada transport Bluetooth LE: bila satu-satunya saluran adalah BLE dan penerima belum menyambung, banner kini berbunyi "Menunggu penerima menyambung lewat Bluetooth LE..." dengan tombol **Buka Pengaturan Bluetooth** (sebelumnya banner umum "TV mungkin mati atau tidur" dan tombol Sambungkan untuk Wi-Fi yang tidak berlaku untuk LE).
- Panduan LE: setelah bond dengan penerima selesai muncul tombol **Buka remote sekarang** (remote aktif begitu penerima menyambung sebagai perangkat input; sebelumnya Byremote hanya lanjut setelah notifikasi diaktifkan sehingga bond yang berhasil tidak membuka mode remote/mouse/gamepad). Pilihan jenis perangkat (5 opsi) ditumpuk penuh lebar karena "Mouse/touchpad" dan "Gamepad" terpotong. Penolakan sambungan dari alamat asing dinonaktifkan untuk LE (alamat acak berganti-ganti), lewat `HidPlatform.peerAddressStable`.
- Probe 0.6: setelah bond selesai Probe meminta sistem mengenali layanan perangkat (`fetchUuidsWithSdp`), karena log uji nyata menunjukkan `uuid=-` sesudah bond LE sehingga HID host sistem tidak menyambung otomatis; tab BLE menampilkan apakah sudah ada perangkat input dari Bluetooth.
- Jalur root (Magisk, KernelSU, atau KernelSU Next; langkah KernelSU: izin di daftar Superuser dan, untuk modul, metamodule) untuk HP yang profil HID Device-nya dimatikan (mis. POCO F4 GT): bagian **Mode root** di layar Cek dukungan HID (hanya build debug; rilis memakai pengganti kosong): diagnosis hanya-baca, `pm enable` komponen HidDeviceService + mulai ulang Bluetooth + cek ulang, dan `pm default-state`. Perintah hanya disusun dari daftar paket yang diizinkan. Modul Magisk overlay (`tools/bt-hid-enabler`) untuk menyalakan `profile_supported_hid_device`. Panduan: `docs/root-bt-hid.md`. Belum diuji di Android 17. Panduan Bluetooth mode LE kini menjelaskan alur dari sisi penerima dan menyembunyikan daftar pilih-TV klasik. Probe: tombol UUID sistem di tab BLE.
- Probe 0.4: pengamat waktu 8 detik untuk tiap operasi GATT (operasi yang tidak dijawab dilaporkan dan inspeksi berhenti setelah dua kali), pembacaan karakteristik HID dilewati secara bawaan karena Android menjatuhkannya untuk aplikasi biasa (bukti: log uji nyata 3 Des 2026; sumber pengembang menyebut butuh BLUETOOTH_PRIVILEGED), daftar pindai membuang alamat yang tidak terlihat 20 detik, dan nama status GATT. Byremote: `ble_stale_callback` dan `ble_read_response` di server GATT.
- Log lengkap. Byremote: peristiwa Bluetooth tingkat sistem (`bt_adapter_state`, `bt_scan_mode`, `bt_acl`, `bt_bond_state`, `bt_uuids`), rincian peer saat HID tersambung/terputus (`hid_peer`: bond, jenis tautan, kelas perangkat, UUID SDP), profil deskriptor yang dipakai di `hid_register_profile`, hasil `registerApp` (`hid_register_result`), dan klik mouse (`hid_mouse_click`). Probe 0.3: log 20.000 baris dengan jam, disimpan ke berkas dengan rotasi 2 MB, tombol Bagikan, header lingkungan, peristiwa ACL/bond/status Bluetooth, rincian perangkat input saat ditambah beserta lama hidupnya saat dilepas, rincian event tombol/gerak, iklan BLE mentah dan seluruh pohon GATT.
- Layar Touchpad: tombol **Klik kiri** dan **Klik kanan** (HID mouse tombol 1 dan 2) di bawah area sentuh, dan tombol panah atas/bawah/kiri/kanan di empat sisi area sentuh (tahan untuk mengulang). Panah butuh report keyboard, jadi tersedia pada jenis Remote/Keyboard/Kombo; pada jenis Mouse/touchpad (hanya mouse) panah nonaktif dengan alasannya.
- Jenis perangkat Bluetooth **Mouse/touchpad**: deskriptor hanya mouse (profil `MOUSE`), SDP subclass mouse, hanya kemampuan Mouse; setelah tersambung layar Touchpad langsung terbuka dalam mode kursor. GATT HOGP kini hanya memuat report yang ada di Report Map (sebelumnya selalu ID 1..3, jadi profil gamepad dan touchpad tidak bisa mengirim lewat LE).
- Modul `:hidprobe` (Byremote HID Probe, `id.byremote.hidprobe`): aplikasi uji kedua untuk HP penerima. Menampilkan perangkat input dan event yang masuk, memeriksa layanan GATT HOGP (Report Map dibandingkan dengan deskriptor Byremote), dan memasangkan/memeriksa UUID HID klasik, sehingga Bluetooth HID klasik dan LE bisa diuji antar dua HP tanpa TV. Panduan: `docs/hidprobe.md`. Belum dijalankan di perangkat nyata.
- Layar jenis TV: kartu **Pairing Bluetooth** tepat di bawah kartu Wi-Fi (membuka panduan Bluetooth; HP jadi perangkat input TV). Panduan Bluetooth punya pilihan jenis perangkat (Remote, Keyboard, Kombo, Gamepad percobaan), dan bila HP tidak menyediakan profil HID klasik muncul tombol "Coba lewat Bluetooth LE (percobaan)" yang beralih ke transport LE (HOGP) lalu mengulang pemasangan.
- Persiapan Play: tautan "Coba tanpa TV" di layar awal juga di build rilis (TV demo tanpa jaringan, untuk reviewer toko dan pengguna tanpa TV); panel uji tetap hanya di build debug. Dokumen kebijakan privasi dan isian Play Console diperbarui (BLUETOOTH_ADVERTISE, pencarian jaringan lokal, token Samsung/LG, akses reviewer, status kesiapan).
- Mode gamepad Bluetooth HID (percobaan): pilihan jenis perangkat "Gamepad" memakai deskriptor gamepad (15 tombol, hat, 4 sumbu) + consumer dan SDP SUBCLASS2_GAMEPAD. Panah jadi hat, OK jadi tombol A, tombol media tetap consumer; ketik teks, digit, dan touchpad tidak tersedia di mode ini. Pemetaan tombol mengikuti urutan BTN_GAMEPAD Linux dan belum terbukti diterima TV.
- Layar Pengaturan > Bluetooth > Cek dukungan Bluetooth HID: probe terpisah (ikat profil HID Device, daftar SDP minimal, lepas lagi) dengan 10 hasil (didukung, tanpa Bluetooth, Android lama, Bluetooth mati, izin kurang, profil ditolak, tak menjawab, pendaftaran ditolak/timeout, sesi sibuk). Hanya menjawab dukungan HP, bukan penerimaan TV; belum dicoba di HP nyata selain lewat tes.
- Jaringan: soket TV diikat ke Wi-Fi, `TCP_NODELAY`, keepalive 4/2/3 dtk, log `net_bind`/`net_tune`/`atv_target`, errno pada `tls_failed` (ADR 0014; efek di TV nyata belum terbukti).
- Sambung ulang dengan batas jeda 4 dtk saat layar terlihat dan `nudge` saat Wi-Fi aktif atau aplikasi dibuka; deteksi TV diam 10 dtk, sebelumnya 16 (ADR 0016).
- Uji koneksi dengan kesimpulan (sehat, lambat, putus-putus, TV diam, layanan mati, TV tidak ditemukan, subnet beda) dan log `conn_diag`.
- Pengaturan Bluetooth `btCompat`, `btSubclass`, `btHostConnect` dan pengaturan suara `voicePhone` (ADR 0015; belum terbukti memperbaiki di TV nyata).
- Suara: pesan 20 KiB, ekor hening, berhenti otomatis saat TV selesai, kunci mikrofon untuk ketukan singkat, statistik audio di `atv_voice_end`.
- Antrean tombol serial (umur maks. 1,5 dtk), kisi PIN (`PinGrid`), panel Angka tidak loncat ke tab Ketik.
- Skema tautan berbahaya pada pintasan aplikasi diblokir; log `hid_cb_*`, `stt_event`, `voice_chunk`, `key_stale`, `queued_ms`/`total_ms`.
- Verifikasi checksum dependensi Gradle (`gradle/verification-metadata.xml`), Dependabot, dan token CI read-only (riset standar global R06/R07).
- Log alasan proses sebelumnya berakhir (`process_exit`, ApplicationExitInfo) untuk mendiagnosis penghemat baterai OEM dan crash tanpa SDK pihak ketiga.
- Penjelasan mikrofon sebelum dialog izin sistem pada perintah suara.
- Lima tema warna (Biru terang, Biru gelap, Krem, Zamrud, Senja) dengan pemilih tema berpratinjau di Pengaturan; ikon status bar mengikuti tema yang dipilih.
- Fondasi repo dan modul `core-protocol` (framing, pairing, mesin Remote v2, parser TXT mDNS).

## Percobaan: Samsung dan LG lewat Wi-Fi

- Modul `driver-vendor` (ADR 0018): klien WebSocket RFC 6455, driver Samsung Tizen dan LG webOS, saluran `VENDOR_LAN`, layar pemasangan, pin sidik jari sertifikat. Belum teruji di TV nyata.

## Catatan pengujian

- Baru satu TV nyata yang pernah diuji (HKC/Polytron Android TV 14), dan sambungan Wi-Fi-nya masih putus-putus; lihat `docs/kompatibilitas-tv.md`. Fitur Samsung, LG, dan Bluetooth LE belum diuji di perangkat nyata.
