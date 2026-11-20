# Review kode aplikasi Byremote TV

Cakupan: `git log -12`, diff `8ba7c8f~6..HEAD`, driver-atv, core-protocol, DiagLog, manifest, string ID/EN.
Metode: baca kode dan diff. `./gradlew --offline test` selesai dengan exit 0. `scripts/audit-forbidden-patterns.sh` lulus (87 berkas). `scripts/check-log-events.py` lulus (190 pemanggilan log, 0 peringatan). `scripts/check-permissions.sh` dan `check-manifest.py` butuh APK, jadi tidak dijalankan. Daftar izin manifest dicocokkan manual dengan `scripts/allowed-permissions.txt` dan cocok.

Keterangan status bukti:
- **Terverifikasi-baca**: dipastikan dari teks kode.
- **Terverifikasi-penalaran**: berasal dari semantik Compose/coroutine/NsdManager yang diketahui dan belum dijalankan.
- **Dugaan**: perlu uji di perangkat.

Tidak ada perubahan pada kode sumber, tidak ada commit, tidak ada push.

## Ringkasan

| # | Tingkat | Ringkas | Bukti |
|---|---|---|---|
| 1 | penting | `widthIn` setelah `fillMaxSize` tidak berefek: batas lebar 640 dp di ScreenScaffold, KindScreen, dan PairingScreen tidak jalan | Terverifikasi-penalaran |
| 2 | penting | Snackbar: pada dua pesan atau lebih dalam satu giliran, pesan terakhir bisa tampil tanpa pewaktu dan menetap (Indefinite) | Terverifikasi-penalaran |
| 3 | penting | Pesan galat dengan instruksi (hingga ±50 karakter) hanya tampil 1 detik, melanggar keterbacaan dan aksesibilitas | Terverifikasi-baca |
| 4 | penting | `substringBefore('%')` membuang scope IPv6 link-local, sehingga koneksi ke `fe80::` tidak dapat tersambung | Terverifikasi-baca; dampak runtime dugaan |
| 5 | minor | Verdict `no_mdns_at_all` salah bila probe gagal start | Terverifikasi-baca |
| 6 | minor | Probe `_googlecast._tcp` ikut jalan di setiap `discover()`, termasuk rekoneksi dan cek kehadiran | Terverifikasi-baca |
| 7 | minor | `startFailed` tidak `@Volatile`/atomik; multicast lock bocor bila `discoverServices` melempar selain IAE/SecurityException | Terverifikasi-baca / dugaan |
| 8 | minor | Layout adaptif: `REMOTE_FIXED_ROWS_DP=300` hanya perkiraan; `twoPane` bisa berganti saat IME terbuka; minimum D-pad tak lagi ditegakkan | Terverifikasi-baca / dugaan |
| 9 | minor | Matriks tes 9 ukuran hanya menguji posisi PEEK; tidak mencakup panel terbuka, fontScale 1,3 sampai 1,49, atau lebar Scaffold | Terverifikasi-baca |
| 10 | minor | Protokol: pin sertifikat diambil dari port 6467 lalu dipakai untuk 6466; kecocokan antar-port belum diuji | Dugaan |

Protokol Android TV Remote v2, keamanan, dan privasi: tidak ditemukan pelanggaran kritis. Rincian ada di bagian 2 dan 3.

## 1. Bug dan race pada perubahan terbaru

### 1.1 [penting] Batas lebar `widthIn` tidak berefek pada layar sekunder dan onboarding
- File: `app/src/main/kotlin/id/byremote/tv/ui/screens/Scaffold.kt:37`, `Onboarding.kt:119`, `Onboarding.kt:247`.
- Kode: `Column(Modifier.fillMaxSize().widthIn(max = Layout.CONTENT_MAX_DP.dp)...)`.
- Masalah: `fillMaxSize()` memaksa constraint min=max=lebar induk. `widthIn(max)` sesudahnya dipaksa masuk ke constraint masuk (`enforceIncoming`), sehingga tetap selebar induk. Urutan yang benar adalah `widthIn(max).fillMaxWidth()`.
- Skenario: tablet 800 dp potret. Pengaturan, Log, Kesehatan, pemilihan jenis TV, dan Pairing tetap terentang penuh. Pembungkus `Box(TopCenter)` tidak punya efek apa pun. Commit 8ba7c8f mengklaim isi dibatasi, tetapi hal itu tidak terjadi.
- Pembanding yang benar: `RemoteScreen.kt` memakai urutan `widthIn(max).fillMaxWidth()` pada kolom satu panel, dan `widthIn(max).fillMaxSize()` pada Row dua panel.
- Dampak turunan: ScreenScaffold dipakai 12 tempat. Tes tidak menangkapnya karena `SizeMatrixTest` hanya memeriksa RemoteScreen.
- Perbaikan: pindahkan `widthIn` sebelum `fillMaxSize`/`fillMaxWidth`, atau pakai `Modifier.widthIn(max).fillMaxHeight().fillMaxWidth()`. Tambahkan tes lebar pada layar w800dp.

### 1.2 [penting] Snackbar 1 detik: race pewaktu dan kemungkinan pesan menetap
- File: `app/src/main/kotlin/id/byremote/tv/ui/AppRoot.kt:71-80`.
- Pewaktu (`delay(MESSAGE_MS)` lalu `dismiss()` pada `currentSnackbarData`) dimulai saat `launch`, bukan saat pesan benar-benar tampil. Pemanggilan `showSnackbar` mengantre pada Mutex internal `SnackbarHostState`, dan `dismiss()` selalu menyasar pesan yang sedang aktif, bukan pesan pemilik pewaktu.
- Skenario (penalaran urutan coroutine): pesan A tampil. Pesan B dan C masuk beruntun dalam satu giliran collector (mis. `showReason` disusul `msg_send_failed`):
  - B dan C sama-sama men-`dismiss` A dan masing-masing `launch`, dengan pewaktu sendiri yang mulai hampir bersamaan.
  - B tampil. Saat pewaktu B habis (t+1 dtk), `dismiss` mengenai B. Pewaktu C habis hampir bersamaan, saat pesan aktif masih B, sehingga `dismiss` tidak berefek pada C.
  - C baru tampil sesudahnya dengan `Indefinite` dan tanpa pewaktu. Snackbar C menetap sampai pesan berikutnya (M3 Snackbar tanpa aksi tidak punya geser-tutup bawaan).
  - Pada kasus yang lebih ringan, pesan yang mengantre tampil kurang dari 1 detik karena pewaktu sudah berjalan selama menunggu.
- Kebocoran coroutine: tidak ditemukan. Semua `launch` adalah anak `LaunchedEffect`, dan `job.cancel()` dipanggil setelah `showSnackbar` kembali. Kasus `showSnackbar` dibatalkan di tengah jalan (CancellationException) ditangani oleh pembatalan induk.
- Perbaikan: serialkan dan mulai pewaktu pada saat tampil, mis. `collect { snackbar.currentSnackbarData?.dismiss(); withTimeoutOrNull(MESSAGE_MS) { snackbar.showSnackbar(text, duration = Indefinite) } }` di dalam `launch` tunggal berbasis `collectLatest`, atau pakai Channel konflasi.
- Lainnya: `padding(bottom = 96.dp)` di `AppRoot.kt:102` adalah angka ajaib. Tidak ada jaminan 96 dp cukup di atas panel bawah pada font besar.

### 1.3 [penting, aksesibilitas/UX] Pesan galat actionable hanya tampil 1 detik
- File: `AppRoot.kt:77` (durasi), `Motion.MESSAGE_MS = 1000` di `DesignTokens.kt:57`, string di `values/strings.xml:249-251,305-310`.
- Bukti: `msg_ir_send_failed` ("Kode IR gagal dikirim. Periksa pemancar IR ponsel", ±50 karakter), `msg_forget_failed`, `msg_mic_permission`, `msg_hid_non_ascii` (memuat daftar karakter dinamis).
- Masalah: `SnackbarDuration.Indefinite` dengan pewaktu manual melewati penyesuaian durasi aksesibilitas bawaan M3 (`Short` memakai waktu rekomendasi layanan aksesibilitas). Teks dua kalimat tidak terbaca dalam 1 detik, apalagi dengan TalkBack. Ini melanggar WCAG 2.2.1 (batas waktu yang dapat disesuaikan).
- Catatan: durasi 1 detik adalah permintaan pemilik (komentar kode). Namun permintaan itu wajar untuk umpan balik singkat, bukan untuk galat dengan instruksi.
- Saran: durasi tergantung jenis pesan (galat dan instruksi lebih lama), atau hormati `AccessibilityManager.getRecommendedTimeoutMillis`.

### 1.4 [penting] Scope IPv6 link-local dibuang, koneksi ke `fe80::` gagal
- File: `app/src/main/kotlin/id/byremote/tv/android/NsdDiscovery.kt:67`: `resolved.host?.hostAddress?.substringBefore('%')`.
- Komentar kode menyebut scope "tidak berguna untuk koneksi". Itu tidak benar untuk alamat link-local IPv6 (fe80::/10): soket butuh scope id. `LanAddress.parse` di `core-protocol/.../LanAddress.kt` justru sudah menyediakan `withScope` untuk kasus ini.
- Skenario: NsdManager me-resolve TV dengan alamat pertama `fe80::...%wlan0`. Alamat tersimpan tanpa scope (`tvs().updateIp`). Koneksi TLS ke 6466/6467 gagal (EINVAL/ENETUNREACH), sehingga tampak seperti "TV tidak merespons" walau ditemukan mDNS.
- Status: kode terverifikasi-baca. Apakah perangkat nyata mengembalikan IPv6 lebih dulu belum diuji (dugaan). Saran: pilih alamat IPv4 dari `hostAddresses` (API 34) atau pertahankan scope.

### 1.5 [minor] Diagnostik mDNS (`NsdDiscovery.kt` dan `DiscoveryDiagnosis.kt`)
- **Verdict salah bila probe gagal start** (`NsdDiscovery.kt:84` dan `:~76`): `nsd_probe_failed`/`nsd_probe_threw` tidak mengubah status apa pun. Dengan `targetFound=0` dan `probeFound=0`, `verdict()` mengembalikan `no_mdns_at_all` ("multicast diblokir"), padahal probe tidak pernah berjalan. Perlu status `probeStarted && probeOk` pada argumen `verdict`.
- **Probe di setiap discover()**: `discover()` dipanggil tiga tempat: layar Discovery (`AppViewModel.kt:570`), cek kehadiran (`:821`), dan rekoneksi (`TvSessionManager.kt:131`). Dua yang terakhir menyalakan listener kedua dan paket query `_googlecast._tcp` tanpa kebutuhan diagnostik. Ini juga mendekati batas listener NsdManager (FAILURE_MAX_LIMIT) bila beberapa discover() paralel. Saran: probe hanya untuk layar Discovery.
- **Verdict pada penutupan dini**: `first{}` di rekoneksi menutup alur sebelum 8 dtk dan mencatat `verdict`. Itu benar (`found_ok`/`too_short`) tetapi menambah baris log tiap rekoneksi.
- **`var startFailed`** (`NsdDiscovery.kt:37`): ditulis dari thread callback NsdManager, dibaca di `awaitClose`. Praktisnya aman karena `close()` memberi happens-before, tetapi sebaiknya `AtomicBoolean`.
- **Multicast lock bocor** (`NsdDiscovery.kt:32,82-96`): lock di-acquire sebelum `try`. Pengecualian selain `IllegalArgumentException`/`SecurityException` dari `discoverServices` utama (mis. `IllegalStateException` pada ROM tertentu) keluar dari blok callbackFlow sebelum `awaitClose` terdaftar. Lock tidak pernah dilepas, sehingga filter multicast Wi-Fi tetap mati sampai proses berakhir. Dugaan, tetapi sederhana ditutup dengan `try/finally`.
- **Resolve kedaluwarsa**: `withTimeoutOrNull(5 dtk)` membatalkan coroutine tetapi resolve di NsdManager tetap aktif. Resolve berikutnya bisa mendapat `FAILURE_ALREADY_ACTIVE` (kode sudah mengakui kasus ini di komentar kelas). Sudah ada sebelum perubahan terbaru.
- **Dua DiscoveryListener paralel**: dua listener berbeda tipe layanan diperbolehkan oleh NsdManager. Penghentian keduanya di `awaitClose` (probe lebih dulu, dibungkus `IllegalArgumentException`) benar. Tidak ada kebocoran listener yang terbaca di kode.
- **Privasi log**: `nsd_diag_start` mencatat `wifiEnabled`, `lockHeld`, `sdk`, tipe layanan. `nsd_service_found` mencatat jumlah dan waktu. `nsd_resolved` mencatat `port` dan `hasHost`. Nama TV, SSID, dan alamat tidak dicatat. Sesuai.

### 1.6 [minor] Layout adaptif (`RemoteScreen.kt`, `Dpad.kt`)
- `RemoteScreen.kt:246` `REMOTE_FIXED_ROWS_DP = 300` adalah "perkiraan" (kata di komentar kode) dan tidak diukur. `compact` dan `maxSheet` bergantung padanya. Bila baris tetap lebih tinggi (ukuran tombol LARGE menambah 16 dp, banner dua baris, fontScale 1,3 sampai 1,49, di bawah ambang 1,5), kolom non-gulir bisa melebihi tinggi layar. Panel bawah terpotong dan tidak terjangkau karena kolom tidak bisa digulir. Dugaan, karena tidak ada tes pada kondisi ini.
- `RemoteScreen.kt:109-116`: `twoPane` dihitung dari `maxHeight` yang sudah dikurangi IME (`imePadding` dipasang pada BoxWithConstraints itu sendiri). Pada tablet atau lipat dengan lebar ≥600 dp yang tingginya turun di bawah lebar/1,15 saat papan ketik terbuka, struktur berganti dari satu panel ke dua panel di tengah pengetikan. KeyboardSheet berpindah posisi komposisi, kolom ketik kehilangan fokus, dan IME menutup. Kondisinya sempit (ukuran peralihan), jadi dugaan.
- `Dpad.kt:80-82`: `coerceAtLeast` dihapus. `Sizes.DPAD_SEGMENT_MIN=64` dan `DPAD_OK_MIN=72` tidak lagi ditegakkan. Pada `side=160` (minimum non-compact), segmen = 49,6 dp (masih ≥48), tetapi pada jendela sempit atau split-screen (<±145 dp) segmen turun di bawah 48 dp (target sentuh). Dokumentasi KDoc `DpadRing` ("≥64 dp per segmen, OK ≥72 dp") sudah tidak benar.
- `RemoteScreen.kt:127-131`: slot banner hanya `heightIn(min=48)`. Aman karena `maxLines=1`.
- `Dpad.kt`: `pointerInput` ring dan zona berurutan; zona di atas Canvas menerima sentuhan dulu, sudut cincin ditangani Canvas. Tidak ada double-tap yang terbaca.
- `compact`: `rememberScrollState()` dipanggil bersyarat (`if (compact)`). Itu diperbolehkan di Compose, tetapi status gulir hilang saat `compact` berganti.

### 1.7 [minor] Cakupan tes layout
`app/src/test/kotlin/id/byremote/tv/ui/SizeMatrixTest.kt:30-31` hanya memasang `KeyboardSheetModel(SheetPosition.PEEK)`. Skenario yang melatarbelakangi commit cd4d319 dan 8ba7c8f (panel angka/media terbuka) tidak diuji. fontScale 1,0 sampai 1,49 dan lebar isi ScreenScaffold (temuan 1.1) juga tidak diuji. Tes lulus tetapi tidak membuktikan perilaku yang diklaim.

## 2. Keamanan dan privasi

Tidak ada temuan kritis.

- **DiagLog** (`controller/.../DiagLog.kt`): nama peristiwa dibatasi regex. Nama field sensitif (`key`, `token`, `code`, `pin`, `secret`, `password`, `text`, `audio`, `cert`, `fingerprint`, `pcm`, `payload`) diganti `[REDACTED]`. Nilai string disamarkan (IPv4 menjadi `a.b.c.x`, MAC menjadi tiga oktet awal, IPv6 `ipv6:x`, heksadesimal ≥32 karakter, token 6 heksa). Objek selain angka, boolean, dan enum hanya nama kelasnya. Hasil audit `check-log-events.py` bersih. Nama field `pin` pernah bisa mengena kata tak berbahaya seperti `mapping`, tetapi sifatnya hanya menyembunyikan lebih banyak.
- Pemanggilan log baru (`nsd_*`): tidak memuat nama TV, SSID, alamat, atau kode. `ui_message` hanya mencatat nama sumber daya. `ControlSession.loggableKey` menyamarkan digit (PIN kunci anak). Teks ketikan hanya panjangnya. Tautan aplikasi tidak dicatat.
- **Minor, fingerprinting log ekspor** (`EnvSnapshot.kt:42-47`): `build_display`, `brand`, `patch`, `locale`, `tz_offset_min`, `net_prefix_v4`, `wifi_link_mbps`. Tidak ada pengenal langsung, tetapi gabungan model, build, bahasa, dan zona waktu mendekati sidik jari perangkat dalam berkas yang dibagikan pengguna. Pengguna memilih sendiri untuk membagikan log (FileProvider tidak diekspor), jadi risiko rendah. Pertimbangkan peringatan "tinjau sebelum kirim".
- **Manifest** (`app/src/main/AndroidManifest.xml`): 12 izin, semuanya ada di `scripts/allowed-permissions.txt` (INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, BLUETOOTH_CONNECT, BLUETOOTH/ADMIN dibatasi `maxSdkVersion=30`, TRANSMIT_IR, RECORD_AUDIO, FOREGROUND_SERVICE, FOREGROUND_SERVICE_CONNECTED_DEVICE, POST_NOTIFICATIONS). `allowBackup=false`, aturan ekstraksi data mengecualikan semua domain, FileProvider dan `ConnectionService` tidak diekspor, `RemoteTileService` memakai `BIND_QUICK_SETTINGS_TILE`. Satu-satunya Activity yang diekspor adalah launcher. Tidak ada pelacak, iklan, analitik, atau pustaka jaringan pada daftar dependensi Gradle (hanya Compose, Room, coroutines, protobuf-lite).
- **Trafik tak perlu**: `TlsConnector.connect` menolak host selain literal IP LAN (`LanAddress.parse`) dan tidak memanggil resolver. Tidak ada URL jaringan di kode produksi. URL di `AppShortcuts.kt` adalah deep link untuk TV, bukan trafik ponsel. Satu-satunya trafik baru adalah query mDNS `_googlecast._tcp` (temuan 1.5).
- **Penyimpanan kunci**: `AndroidCredentialStore.kt`. Kunci RSA 2048 per TV di AndroidKeyStore, tidak dapat diekspor, tidak ikut backup. Sidik jari TV (pin TOFU) disimpan di database. Catatan: komentar kode di `AndroidCredentialStore.kt:16-17` masih menyebut "[Belum diverifikasi]" bahwa JSSE bisa memakai kunci Keystore untuk client auth ke TV nyata (Q-16). Itu risiko fungsional yang belum tertutup, bukan keamanan.
- **TLS** (`Tls.kt`): protokol dibatasi TLS 1.2/1.3. `PinningTrustManager` bukan permisif (tanpa pin hanya saat pairing dengan `allowFirstUse`). Perubahan identitas TV memutus koneksi (`IDENTITY_CHANGED`, terminal). Watchdog tulis 5 detik menutup soket macet.

## 3. Kebenaran protokol Android TV Remote v2 (driver-atv dan core-protocol)

Dibandingkan dengan `reports/Protokol remote TV semua merk.md`. Bagian itu sendiri berlabel [V] untuk kode androidtvremote2 dan menandai rincian lain sebagai inferensi.

| Aspek | Catatan riset | Implementasi | Hasil |
|---|---|---|---|
| Port | pairing 6467, perintah 6466 | `TvPorts.kt`: PAIRING=6467, CONTROL=6466 (WAKE=6465 hanya konstanta) | Sesuai. Komentar `TvPorts.kt:3-5` ("sumber sekunder bertentangan (Q-10)") sudah usang karena riset terbaru menegaskan dengan kode primer |
| Urutan pairing | PairingRequest(`atvremote`, nama), Options (hex, 6), Configuration, Secret | `PairingEngine.kt`: request, ack, options, options, configuration, ack, kode, secret, ack; urutan dipaksa lewat `Phase`; pesan di luar urutan menjadi `UNEXPECTED_MESSAGE` | Sesuai |
| Secret | SHA-256(klien modulus,eksponen; server modulus,eksponen; bytes kode[2:]); byte pertama hash = kode[0:2] | `PairingSecret.kt` sama; bilangan big-endian minimal tanpa byte tanda | Sesuai. Riset mencatat perbaikan 0.3.3 pada hashing sertifikat saat pairing yang rinciannya tidak dibaca [TV]; belum bisa dipastikan implementasi ini bebas dari bug yang sama (uji dengan TV yang modulusnya berawalan bit rendah) |
| Timeout pairing | 10 dtk | `PairingSession.RESPONSE_TIMEOUT_MS=10_000` | Sesuai |
| Bendera fitur | PING=1, KEY=2, IME=4, VOICE=8, POWER=32, VOLUME=64, APP_LINK=512 | `RemoteFeature` identik; konfigurasi dibalas dengan `requested and cfg.code1` | Sesuai |
| Ping | TV ±5 dtk; klien menunggu 16 dtk | `RemoteEngine` membalas `remote_ping_request` dengan `val1` yang sama; `IDLE_TIMEOUT_MS=16_000` dipasang sebagai `soTimeout` baca | Sesuai |
| Pembingkaian | panjang varint protobuf; 0.3.2 memperbaiki bug framing | `Framing.kt`: varint ≤5 byte, batas 1 MiB, decoder streaming tahan potongan | Sesuai; ketahanan terhadap pesan terpotong sudah ada |
| Tombol | `remote_key_inject` dengan arah SHORT/START_LONG/END_LONG | `RemoteCommands.key`; `holdKey` mengirim END_LONG di `NonCancellable` | Sesuai |
| Daya | tombol POWER (26); TV_POWER/WAKEUP/SOFT_SLEEP tersedia | `wake()` hanya POWER dan hanya saat `isOn=false` | Sesuai; varian lain belum dipakai (catatan fungsional, bukan ketidaksesuaian) |
| Sertifikat klien | riset: RSA 2048, SHA-256, self-signed | `AndroidCredentialStore`: RSA 2048, dihasilkan Keystore, berlaku 20 tahun | Sesuai pada parameter. Keabsahan client auth lewat Keystore belum diuji di TV nyata (lihat bagian 2) |
| Penemuan | `_androidtvremote2._tcp.local.` | `MdnsTxt.SERVICE_TYPE` dipakai pada `NsdManager.discoverServices` | Tidak diverifikasi di sini (nilai konstanta di `MdnsTxt.kt` tidak dibaca ulang); disarankan dicek bahwa tidak ada titik atau akhiran salah, seperti yang disebut riset |

Temuan tambahan:
- **[minor, dugaan]** `PairingSession` memakai `PinningTrustManager(allowFirstUse=true)` pada 6467, lalu `ControlSession` memin sertifikat itu pada 6466. Riset hanya mengatakan nama dan MAC TV bisa dibaca dari sertifikat server di port pairing; riset tidak menyatakan sertifikat 6467 sama dengan 6466. Bila ada TV dengan sertifikat berbeda antar-port, koneksi akan ditolak sebagai `IDENTITY_CHANGED`. Uji pada beberapa merk.
- **[minor]** `RemoteCommands.kt:CLIENT_PACKAGE="atvremote"` dan `DEVICE_INFO_UNKNOWN1/2` sengaja menyalin pustaka rujukan dan ditandai belum diverifikasi di komentar kode. Itu wajar, bukan bug.
- Tidak ditemukan ketidaksesuaian yang mengubah perilaku protokol. Catatan riset sendiri menandai bagian protokol sebagai terverifikasi dari kode primer.

## 4. Aksesibilitas dan UX

- **Target sentuh**: `KeyButton` menegakkan `heightIn(min=max(height,48))` dan `sizeIn(minWidth=48)`. Tombol kembali, TopBar, dan banner memakai ≥48 dp. Zona D-pad: lihat 1.6 untuk kasus sempit.
- **contentDescription**: zona D-pad memakai `semantics(mergeDescendants)` dengan `contentDescription` dan `onClick`. Ikon di dalamnya `null` (tidak ganda). Tombol aksi memakai `onClick` semantik. Indikator volume memakai `contentDescription`. Pesan sementara bersifat live region lewat SnackbarHost.
- **Urutan fokus**: pada dua panel, kolom kontrol (kiri) mendahului panel (kanan). Itu urutan baca yang wajar. Tombol aksi di sudut D-pad berada di dalam `Box` yang sama dengan cincin, setelah cincin dalam urutan semantik (bisa dicoba ulang dengan TalkBack; dugaan, tidak ada tes).
- **Teks UI Bahasa Indonesia tanpa kata ganti**: pencarian regex untuk `anda|kamu|kau|saya|aku|kita|kami|-mu|-ku` di `values/strings.xml` tidak menemukan apa pun. Sesuai.
- **Sinkron ID/EN**: 309 kunci di `values/` dan 309 di `values-en/`, himpunan sama.
- **Pesan 1 detik**: lihat 1.3.

## 5. Catatan perbaikan yang disarankan (urut prioritas)

1. Perbaiki urutan modifier pada `Scaffold.kt:37`, `Onboarding.kt:119`, `Onboarding.kt:247`, dan tambahkan tes lebar w800dp.
2. Serialkan Snackbar: pewaktu dimulai saat tampil (`withTimeoutOrNull` di sekeliling `showSnackbar`), dan bedakan durasi untuk pesan galat/instruksi.
3. Pertahankan scope IPv6 link-local atau pilih IPv4 dari hasil resolve (`NsdDiscovery.kt:67`).
4. Verdict diagnostik: catat status start probe; jalankan probe hanya untuk layar Discovery; `try/finally` untuk multicast lock; `AtomicBoolean` untuk `startFailed`.
5. Layout: ganti `REMOTE_FIXED_ROWS_DP` yang diperkirakan dengan ukuran terukur (mis. `SubcomposeLayout`) atau jadikan kolom non-gulir selalu dapat digulir; tambah tes panel terbuka dan fontScale 1,3 sampai 1,49; perbarui KDoc `DpadRing` atau kembalikan minimum.
6. Uji perangkat: sertifikat TV pada 6467 versus 6466; klien Keystore untuk client auth pada TV nyata (Q-16); hashing sertifikat pairing pada TV dengan modulus tak lazim.
