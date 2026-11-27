# Kualitas teknis dan perilaku sistem Android untuk aplikasi remote TV (Byremote TV)

Label: [V] = diverifikasi dari halaman sumber yang saya ambil pada sesi ini (Nov 2026); [K] = pengetahuan/klaim tanpa fetch langsung, perlu verifikasi; [TV] = tidak terverifikasi / tidak ditemukan. Inferensi saya ditandai sebagai Inferensi.

## 1. Ambang numerik Android vitals ("bad behavior") di Play

### Takeaway
Ambang saat ini (halaman resmi): user-perceived crash rate 1,09% (keseluruhan) dan 8% per model ponsel; user-perceived ANR 0,47% keseluruhan dan 8% per model; excessive partial wake locks 5% sesi. Data dihitung rata-rata 28 hari. Ada metrik baru memori/bitmap dan DEX optimization dengan dampak visibilitas mulai Februari 2027.

### Cited Findings
- [V] Core vitals: user-perceived crash rate, user-perceived ANR rate, excessive partial wake locks, memory usage, bitmap memory usage. Tabel ambang: crash 1,09% overall / 8% per phone model / 4% per watch model; ANR 0,47% overall / 8% per phone model / 5% per watch; excessive partial wake locks 5% (hanya overall). — [Android vitals](https://developer.android.com/topic/performance/vitals)
- [V] Jika melampaui ambang, Play dapat menurunkan visibilitas dan menampilkan peringatan di listing. Play menilai pakai data 28 hari, dicek harian; "emerging issues" ditandai bila crash/ANR > 7 hari. — [Android vitals](https://developer.android.com/topic/performance/vitals)
- [V] Metrik memori (Anonymous RSS + Swap) dan bitmap, serta DEX code optimization (aplikasi dengan >10 MB DEX harus minimal 25% teroptimasi/obfuscate/shrink): dampak visibilitas "mulai Februari 2027". Bitmap: 200 MB (user-perceived services/background), 400 MB (cached). Memori foreground perangkat RAM 4 GB: 2,00 GB; User-perceived Services 1,00 GB; 0-4 GB RAM (<3200 MB) tanpa ambang ("-"). — [Android vitals](https://developer.android.com/topic/performance/vitals)
- [V] ANR yang dihitung "user-perceived" saat ini hanya tipe "Input dispatching timed out". Definisi: persentase daily active users (per perangkat per hari) yang mengalami minimal satu. — [ANR vitals](https://developer.android.com/google/play/vitals/anr)
- [V] Excessive partial wake lock: total semua partial wake lock >= 2 jam dalam 24 jam, hanya dihitung bila dipegang saat app di background atau menjalankan foreground service; wake lock audio, lokasi, dan JobScheduler user-initiated dikecualikan. Jika terjadi pada >5% sesi dalam 28 hari, visibilitas bisa terpengaruh. — [Excessive wake locks](https://developer.android.com/google/play/vitals/excessive-wakelock)
- [V] Data Vitals hanya dari perangkat bersertifikasi, app dari Play, pengguna yang menyetujui berbagi data; termasuk crash sebelum SDK init. Dihitung per daily active user, bukan per sesi (berbeda dari Crashlytics). — [Android vitals](https://developer.android.com/topic/performance/vitals)

### Inferences
- Byremote dengan FGS connectedDevice berpotensi memegang partial wake lock di background; bila FGS dipakai lama (mis. wake lock untuk menjaga soket), risiko 2 jam/24 jam relevan. Fakta bahwa FGS berhenti setelah 5 menit UI tidak terlihat sangat membantu.
- Target internal yang aman: crash <1% dan ANR <0,3% (ini saran saya, bukan angka sumber).

### Gaps
- Ambang "excessive battery usage" untuk ponsel: tabel hanya memuat untuk Wear (1%); tidak ada ambang ponsel [V bahwa kolom ponsel "-"].
- Ambang startup lambat: halaman "App startup time" tidak saya ambil; angka (mis. cold >5 s) tidak diverifikasi [TV].

## 2. Arsitektur modern resmi (UI/domain/data, UDF, DI, navigasi)

### Takeaway
Panduan resmi: minimal dua layer (UI dan data), domain opsional, UDF, single source of truth, state holder (ViewModel) berumur sama dengan layar. Resminya merekomendasikan DI dan Hilt, tapi DI manual diakui sebagai pola (service locator/DI); ViewModel raksasa seperti AppViewModel bertentangan dengan prinsip separation of concerns.

### Cited Findings
- [V] "design each application with at least two layers": UI layer dan Data layer; domain layer opsional "only when needed" untuk logika kompleks/dipakai ulang oleh banyak ViewModel. — [Guide to app architecture](https://developer.android.com/topic/architecture)
- [V] Prinsip: separation of concerns, drive UI from data models, single source of truth (SSOT), unidirectional data flow (state turun, event naik). — [Guide to app architecture](https://developer.android.com/topic/architecture)
- [V] State holder (ViewModel) "should live for the same duration as the UI element"; ViewModel layar dipertahankan sampai layar dibuang dari back stack. — [Guide to app architecture](https://developer.android.com/topic/architecture)
- [V] "Use the dependency injection pattern and the Hilt library in Android apps." Pola service locator juga disebut sebagai alternatif pengumpul dependensi. — [Guide to app architecture](https://developer.android.com/topic/architecture)
- [V] Rekomendasi lain: jangan simpan data di komponen app (Service/Activity), kurangi dependensi kelas Android, tipe bertanggung jawab atas concurrency policy (main-safe), persist data. — [Guide to app architecture](https://developer.android.com/topic/architecture)
- [V] Arsitektur modern mencakup R8, Baseline Profile, dan Macrobenchmark sebagai bagian praktik. — [Guide to app architecture](https://developer.android.com/topic/architecture)

### Inferences
- Pecah AppViewModel per layar/fitur (state holder per layar) dan jangan simpan status koneksi di Service; Service hanya adapter yang mengekspos Flow dari repository (SSOT) yang hidup di AppContainer.
- Hilt vs manual vs Koin: resmi hanya mengunggulkan Hilt [V]. Untuk proyek solo dengan kontainer manual yang sudah jalan, migrasi ke Hilt bernilai terutama untuk verifikasi compile-time; Koin adalah opsi non-resmi [K]. Putusan kapan masing-masing cocok tidak saya verifikasi dari sumber resmi [TV].

### Gaps
- Navigation Compose vs Navigation 3: tidak diambil [TV]. NowInAndroid sebagai referensi CI/arsitektur: tidak diambil [TV].

## 3. Foreground service: tipe, izin, timeout, restriksi (Android 14-17)

### Takeaway
connectedDevice butuh izin FOREGROUND_SERVICE_CONNECTED_DEVICE plus salah satu prasyarat (mis. CHANGE_WIFI_MULTICAST_STATE, CHANGE_NETWORK_STATE, TRANSMIT_IR, atau runtime BLUETOOTH_CONNECT), tanpa timeout (timeout 6 jam hanya dataSync/mediaProcessing). Mulai FGS dari latar belakang dilarang kecuali ada pengecualian; ini berarti Service harus dimulai saat UI terlihat. Android 17 menambah izin jaringan lokal yang penting bagi NSD.

### Cited Findings
- [V] Sejak Android 14 (API 34) tiap FGS harus mendeklarasikan tipe, plus izin spesifik tipe, kalau tidak SecurityException. — [FGS changes](https://developer.android.com/develop/background-work/services/fgs/changes)
- [V] connectedDevice: izin manifest FOREGROUND_SERVICE_CONNECTED_DEVICE; prasyarat minimal satu dari: manifest CHANGE_NETWORK_STATE, CHANGE_WIFI_STATE, CHANGE_WIFI_MULTICAST_STATE, NFC, TRANSMIT_IR; atau runtime BLUETOOTH_CONNECT/ADVERTISE/SCAN, UWB_RANGING; atau UsbManager.requestPermission(). Deskripsi: "Bluetooth, NFC, IR, USB, or network connection". Alternatif yang disarankan: Companion Device Manager + companion device presence API. — [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [V] Play: wajib mendeklarasikan tipe FGS di Play Console (Policy > App content) bila target 14+. — [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [V] dataSync dan mediaProcessing (target 15+): 6 jam per 24 jam, lalu Service.onTimeout(int,int); bila tidak stopSelf dalam beberapa detik, RemoteServiceException (crash/ANR). Timer reset saat user membawa app ke foreground. Tes: `adb shell am compat enable FGS_INTRODUCE_TIME_LIMITS <pkg>`. connectedDevice tidak disebut punya timeout. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- [V] shortService ~3 menit; hanya itu yang punya onTimeout lebih singkat. — [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [V] Android 12+ (target 31+): tidak boleh mulai FGS dari background kecuali pengecualian, melempar ForegroundServiceStartNotAllowedException. Pengecualian relevan: transisi dari state terlihat (activity); aksi user pada notifikasi/widget/bubble; Companion Device Manager dengan REQUEST_COMPANION_START_FOREGROUND_SERVICES_FROM_BACKGROUND atau REQUEST_COMPANION_RUN_IN_BACKGROUND; user mematikan battery optimization; BOOT_COMPLETED/LOCKED_BOOT_COMPLETED/MY_PACKAGE_REPLACED; exact alarm untuk aksi user. — [Restrictions on starting FGS](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [V] Target 15+: BOOT_COMPLETED tidak boleh meluncurkan dataSync, camera, mediaPlayback, phoneCall, mediaProjection, microphone; connectedDevice tidak ada dalam daftar. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- [V] Android 16 (semua app): background job yang dimulai dari FGS kini mengikuti runtime quota (JobScheduler/WorkManager/DownloadManager). — [FGS changes](https://developer.android.com/develop/background-work/services/fgs/changes)
- [V] Android 17 (API 37) untuk app target 37+: akses jaringan lokal diblokir default; butuh izin runtime ACCESS_LOCAL_NETWORK (grup NEARBY_DEVICES; tak diprompt ulang bila izin Bluetooth sudah diberikan). Mencakup mDNS/SSDP raw socket, NsdManager, TCP keluar/masuk, UDP unicast/multicast/broadcast, resolusi `.local`, semua API jaringan (OkHttp, Cronet). App target <=36 mendapat grant implisit bila punya INTERNET. Alternatif: NsdManager `DiscoveryRequest.FLAG_SHOW_PICKER` (picker sistem; koneksi ke IP dari picker tanpa izin). Kegagalan: TCP timeout, UDP EPERM. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
- [V] Jangan tambahkan ACCESS_LOCAL_NETWORK bila target <=36. — [Local network permission](https://developer.android.com/privacy-and-security/local-network-permission)

### Inferences
- Pola resmi untuk Byremote: mulai ConnectionService hanya dari aksi user saat Activity terlihat (atau dari tindakan notifikasi); jangan restart dari background. Tipe connectedDevice sesuai dengan CHANGE_WIFI_MULTICAST_STATE/TRANSMIT_IR/BLUETOOTH_CONNECT. Jaga cadangan jika ForegroundServiceStartNotAllowedException (tangkap dan tampilkan notifikasi).
- Menaikkan targetSdk ke 37 akan memutus mDNS/koneksi ke TV tanpa ACCESS_LOCAL_NETWORK atau picker. Remote TV butuh akses LAN persisten (WebSocket/ADB ke TV), jadi jalur B (izin runtime) hampir pasti diperlukan; picker saja kurang karena TV sudah dikenal dan koneksi ulang harus otomatis. Ini inferensi.
- Timeout 5 menit buatan sendiri sejalan dengan ruh aturan; tidak ada timeout sistem untuk connectedDevice yang saya temukan.

### Gaps
- Daftar lengkap perubahan FGS khusus Android 17 (selain jaringan lokal): halaman perubahan FGS hanya mencantumkan sampai Android 16; pencarian tidak menemukan perubahan FGS Android 17 [TV].
- Aturan Companion Device Manager untuk TV (association TV tidak punya jenis profil khusus) [TV].

## 4. Doze, App Standby, Bluetooth/NSD/multicast di latar belakang

### Takeaway
App standby bucket membatasi job/alarm (bukan FGS aktif); menjalankan FGS panjang mempromosikan app ke bucket Active. Pengecualian restricted bucket mencakup aplikasi Companion Device. NSD/multicast dipengaruhi izin jaringan lokal Android 17.

### Cited Findings
- [V] Lima bucket (Active, Working set, Frequent, Rare, Restricted) + Never; pembatasan hanya saat baterai. Active termasuk app yang "runs a long running foreground service" atau diketuk dari notifikasi. — [App Standby Buckets](https://developer.android.com/topic/performance/appstandby)
- [V] Restricted bucket (Android 13+) setelah 8 hari tanpa interaksi atau terlalu banyak broadcast/binding; job 1x/hari dalam sesi 10 menit, 1 alarm/hari. Pengecualian: app Companion Device, app yang user tandai "unrestricted", app dengan widget aktif, USE_EXACT_ALARM, dll. Cek: `adb shell am get-standby-bucket <pkg>`. — [App Standby Buckets](https://developer.android.com/topic/performance/appstandby)
- [V] Rekomendasi: jangan manipulasi bucket; pastikan perilaku baik di bucket mana pun. — [App Standby Buckets](https://developer.android.com/topic/performance/appstandby)
- [V] Pengecualian FGS background-start: user mematikan battery optimization. — [Restrictions on starting FGS](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)

### Inferences
- Widget/Quick Settings tile (sudah ada di Byremote, tile) dan widget aktif membantu pengecualian bucket dan jalur start FGS dari aksi user.

### Gaps
- Detail Doze (maintenance window, pembatasan jaringan saat Doze) dan multicast lock (WifiManager.MulticastLock, perilaku saat layar mati) tidak diambil [TV]. Perilaku BluetoothHidDevice di background (profil HID, koneksi ulang) [TV]. NSD `registerServiceInfoCallback` (API 34) dinyatakan sebagai metode resmi lewat halaman jaringan lokal [V], tetapi halaman NSD guide gagal diambil (404).

## 5. Penghemat baterai OEM

### Takeaway
dontkillmyapp.com adalah sumber komunitas yang memeringkat OEM; di daftar itu Xiaomi, Samsung (rating 5), Oppo (4), Vivo dan realme (3) bermasalah. Pesan: pengembang harus mengarahkan pengguna dan melaporkan ke Google.

### Cited Findings
- [V] Peringkat (skala "poop" 0-5): Huawei 5, Xiaomi 5, OnePlus 5, Samsung 5 (terutama setelah Android P), Meizu 4, Asus 4, Oppo 4, Vivo 3, realme 3, Motorola 3; terbaik: AOSP/Pixel, Nokia, HTC. Halaman tidak memuat tanggal dan rinciannya (cara perbaiki per vendor ada di sub-halaman). — [dontkillmyapp.com](https://dontkillmyapp.com/)
- [V] Pesan situs: "Don't kill apps, make them work!"; pengembang dapat melapor ke Google lewat IssueTracker. — [dontkillmyapp.com](https://dontkillmyapp.com/)
- [V] Android vitals hanya menghitung perangkat bersertifikasi; dan pembunuhan oleh OEM akan muncul sebagai exit reason (lihat bagian 7). — [Android vitals](https://developer.android.com/topic/performance/vitals)

### Inferences
- Penanganan: deteksi (ApplicationExitInfo REASON_USER_REQUESTED/SIGNALED/OTHER saat tak ada crash) lalu tawarkan layar panduan per merek (Autostart, battery "No restrictions", kunci di recents). Ini praktik umum [K]; nama menu HyperOS/ColorOS/One UI/FuntouchOS/Realme UI per versi [TV] (tidak diverifikasi di sumber, perlu dicek di sub-halaman dontkillmyapp atau di perangkat nyata).

### Gaps
- Langkah per-OEM terkini (HyperOS, ColorOS, One UI 7/8, Funtouch/OriginOS, Realme UI) belum diambil [TV].

## 6. Pengujian: piramida, Compose, Robolectric, perangkat, Macrobenchmark, Baseline Profile

### Takeaway
Panduan resmi memakai piramida 5 lapis; Robolectric diakui untuk lapis komponen/fitur, tetapi aplikasi yang bergantung perangkat keras (media/kamera) memang punya piramida berbeda. Baseline Profile: sekitar 30% lebih cepat eksekusi kode sejak peluncuran pertama (klaim resmi "many apps"), plus ~15% dari Startup Profile.

### Cited Findings
- [V] Piramida: unit, component, feature, application, release candidate; unit/component tiap commit (lokal, Robolectric), feature pre-merge, application post-merge (emulator, 1 phone, 1 foldable), release candidate pre-release pada 8 ponsel + 1 foldable + 1 tablet, build minified. Catatan resmi: aplikasi yang bergantung fitur perangkat keras tertentu "might change the shape of this pyramid". — [Testing strategies](https://developer.android.com/training/testing/fundamentals/strategies)
- [V] Rule of thumb: pilih lapisan terendah yang memberi umpan balik cukup; UI behavior test di Robolectric untuk komponen; screenshot test Compose Preview; JVM test dengan fakes untuk integrasi. — [Testing strategies](https://developer.android.com/training/testing/fundamentals/strategies)
- [V] Baseline Profile: "improve code execution speed by about 30% from the first launch"; "Many apps measure performance boosts of about 30%". Via AGP 8.2: R8 rewriting menambah cakupan metode ~30% dan performa ~15%; Startup Profile menambah startup ~15% "or significantly more for large apps". — [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)
- [V] Versi minimum: AGP 8.0 (plugin Gradle Baseline Profile; 8.2+ disarankan), benchmark-macro-junit4 1.5.0 (halaman: "or higher"), profileinstaller 1.4.1. Generasi harus dari varian tanpa obfuscation (isMinifyEnabled=false); release harus minify (R8 menulis ulang aturan). Profil biner harus <1,5 MB. Profile dikirim Play; internal testing track mendukung, internal app sharing tidak. Cloud Profiles butuh Android 9+, hari-hari setelah update. — [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)
- [V] Macrobenchmark: modul `com.android.test` terpisah; app harus `profileable`, non-debuggable, idealnya minify; buat build type `benchmark` (`initWith(release)`, `matchingFallbacks += listOf("release")` pada multi-modul); metrik StartupTimingMetric, FrameTimingMetric, TraceSectionMetric; jalankan `./gradlew :macrobenchmark:connectedCheck`; emulator tidak disarankan dan error pada emulator/baterai rendah; Android 14+ disarankan. — [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview)
- [V] Contoh generator Baseline Profile memakai `BaselineProfileRule().collect(packageName){ uiAutomator { startApp(...) } }`. — [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)
- [V] Peringatan resmi: generasi bisa gagal di OnePlus (matikan "Disable permission monitoring"); optimasi baterai di Huawei mengganggu pemasangan profil. — [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)

### Inferences
- Untuk Byremote (proyek Gradle multi-modul): tambahkan modul `:baselineprofile` (plugin `androidx.baselineprofile`), terapkan plugin consumer di `:app`, tambahkan `androidx.profileinstaller`; jalur lengkap perintah plugin (`generateBaselineProfile`) ada di halaman Create Baseline Profiles yang tidak saya ambil [TV pada detail].
- Fidelitas hardware: Robolectric tidak mengganti BluetoothHidDevice/IR/NSD nyata; wajib antarmuka fake dan tes manual terstruktur di perangkat nyata. Gradle Managed Devices/Firebase Test Lab tidak punya IR/BT HID dan TV pasangan; halaman Gradle Managed Devices/FTL tidak diambil [TV].
- Jaga angka Baseline Profile apa adanya: ~30% adalah klaim "many apps" kualitatif, bukan jaminan; ukur sendiri dengan Macrobenchmark (CompilationMode.None vs Partial).

### Gaps
- Angka startup spesifik (ms) dari studi kasus tidak diambil [TV]. Jank test/StrictMode/Compose testing detail tidak diambil [TV].
- Aplikasi sejenis (Google TV remote, SmartThings, Roku) dan cara mereka menguji perangkat keras: tidak ditemukan sumber [TV].

## 7. Observabilitas lokal tanpa telemetri

### Takeaway
ApplicationExitInfo (API 30) memberi alasan kematian proses beserta trace ANR dan tombstone native (API 31+), tanpa SDK. ProfilingManager (API 35+) mengumpulkan system trace/heap secara lokal dan bisa diambil via adb. Bagikan laporan secara manual lewat share sheet.

### Cited Findings
- [V] `ApplicationExitInfo` ditambahkan di API 30; alasan: REASON_ANR, REASON_CRASH, REASON_CRASH_NATIVE, REASON_LOW_MEMORY, REASON_USER_REQUESTED (Force stop/swipe dari Recents), REASON_SIGNALED, REASON_FREEZER (API 33), REASON_EXCESSIVE_RESOURCE_USAGE, dst. `getTraceInputStream()` tersedia untuk ANR; sejak API 31 tombstone protobuf untuk crash native (bisa tertimpa); `setProcessStateSummary(byte[])` menyimpan data kustom yang muncul di exit info; `getDescription()` teks bebas, tidak stabil. — [ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo)
- [V] ProfilingManager: dari Android 15 (API 35) untuk app-driven; trigger-based dari Android 16 (API 36); tipe: system trace, Java heap dump, heap profile, stack sampling; ambil lokal via adb atau unggah dengan WorkManager; ada trigger ANR (TRIGGER_TYPE_ANR) dan OOM. — [ProfilingManager](https://developer.android.com/topic/performance/tracing/profiling-manager/overview)
- [V] Vitals Play memuat crash sebelum init SDK dan ANR; AQI Android Studio menampilkan insight. — [Android vitals](https://developer.android.com/topic/performance/vitals)

### Inferences
- Rancangan tanpa SDK: `Thread.setDefaultUncaughtExceptionHandler` menulis stack ke file lokal; pada start berikutnya baca `ActivityManager.getHistoricalProcessExitReasons` dan cocokkan; log ring-buffer di file; tombol "Bagikan laporan" via `ACTION_SEND` / FileProvider; redaksi IP/nama TV/token. Tidak memakai jaringan. Ini rancangan saya, bukan pola resmi.
- Untuk pelacakan penghentian oleh OEM: simpan `setProcessStateSummary` (mis. status koneksi) agar tampak saat exit.

### Gaps
- Pedoman privasi resmi Play untuk laporan crash manual (Data safety, "dikumpulkan vs dibagikan") tidak diambil [TV].

## 8. CI/CD, rilis, ukuran APK/AAB, R8, perangkat nyata

### Takeaway
Staged rollout hanya untuk update (bukan rilis perdana) pada production/open/closed; dapat dihentikan. R8: Vitals mensyaratkan >=25% DEX teroptimasi untuk app >10 MB DEX (dampak Feb 2027).

### Cited Findings
- [V] Staged rollout: untuk update, tidak untuk publikasi pertama; persen naik manual lewat Manage rollout; pengguna dipilih acak; halt tidak menarik versi dari yang sudah menerima; perbaikan lewat rilis baru. Berlaku di production, open testing, closed testing. — [Play staged rollouts](https://support.google.com/googleplay/android-developer/answer/6346149)
- [V] Persyaratan DEX optimization (lihat bagian 1) dan R8 harus aktif di release (`isMinifyEnabled=true`) agar Startup Profile/DEX layout berfungsi. — [Android vitals](https://developer.android.com/topic/performance/vitals), [Baseline Profiles overview](https://developer.android.com/topic/performance/baselineprofiles/overview)
- [V] CI: Macrobenchmark bisa jalan di CI (dokumen "Benchmark in Continuous Integration") tetapi tidak di emulator untuk angka representatif. — [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview)

### Inferences
- Pipeline: unit+Robolectric tiap PR (cache Gradle, `gradle/actions/setup-gradle`) [K], lint, R8 release build, uji instrumentasi/benchmark hanya pada perangkat nyata/pool terkelola; rilis internal -> closed -> staged production (mis. 5-10-50-100%) [K, angka persen saran].

### Gaps
- Cache Gradle di GitHub Actions, matriks API, ukuran AAB/R8 (ukuran target, resource shrinking), Firebase Test Lab/Gradle Managed Devices, track internal/closed/open (syarat 12 penguji x 14 hari untuk akun pribadi baru) [TV], dan CI Now in Android [TV] tidak diverifikasi pada sesi ini.

## Core App Quality (checklist resmi)

### Cited Findings
- [V] Android quality: empat pilar (core value, user experience, technical quality, privacy & security); pedoman "Core app quality" untuk semua form factor, plus Large screens dan Android TV (perhatikan: pedoman TV untuk aplikasi di TV, bukan aplikasi remote di ponsel). Isi item checklist (mis. ID FUNC-*, PERF-*) tidak diambil. — [Android quality](https://developer.android.com/quality)

### Gaps
- Item checklist rinci Core App Quality tidak diverifikasi [TV]; halaman: https://developer.android.com/docs/quality-guidelines/core-app-quality
