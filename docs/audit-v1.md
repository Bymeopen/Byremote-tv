# Audit v1 (M7)

Tanggal: 2026-11-18. Basis: commit lokal terakhir sebelum commit M7. Semua keluaran di bawah adalah hasil jalan nyata di sesi ini
(bukan ringkasan). Perintah build: `./gradlew test :app:lintDebug :app:assembleDebug :app:assembleRelease --no-daemon` → exit 0;
434 tes, 0 gagal (core-protocol 50, driver-atv 66, driver-ir 49, driver-bthid 60, controller 126, data 8, app 75).

**Batas yang harus dibaca dulu.** Audit ini statis dan berbasis JVM/Robolectric. Tidak ada perangkat atau TV: perilaku saat dijalankan
(R8 pada protobuf nyata, StrictMode, Keystore, FGS) berstatus PENDING-DEVICE dan tidak diklaim di sini.

## Ringkasan

| # | Butir M7 | Hasil | Bukti | Sisa |
|---|---|---|---|---|
| 1 | R8 tanpa obfuscation agresif; aman untuk protobuf-lite | LULUS (statis) | `check-r8-proto.py`; mutasi nyata: tanpa aturan keep, kelas pesan kehilangan field | Parse pesan nyata di rilis: PENDING-DEVICE |
| 2 | Ukuran APK + gerbang +10% | LULUS | `check-apk-size.sh` | Target final NFR-SIZE-01 belum diisi pemilik; baseline = ukuran M7 (lihat catatan) |
| 3 | Izin cocok PRD §11 | LULUS | `check-permissions.sh` pada APK rilis | - |
| 4 | Audit dependensi (nol SDK terlarang) + pindai lisensi + NOTICE | LULUS | `audit-deps.sh`, `check-licenses.py` | Teks BSD-3 protobuf belum dicocokkan dengan upstream |
| 5 | Redaksi log (FR-SEC-001) | LULUS setelah perbaikan | uji properti, `check-log-events.py` | - |
| 6 | Pengecualian backup dari manifest | LULUS | `check-manifest.py`, mutasi nyata | Perilaku backup di perangkat: PENDING-DEVICE |
| 7 | StrictMode | **Sebagian**: dipasang di debug, belum ada bukti bersih | `ByremoteApp.enableStrictModeInDebug` | Instrumentasi tidak bisa dijalankan: PENDING-DEVICE |
| 8 | INTERNET hanya untuk soket LAN | LULUS dan diperketat | tinjauan kode + `LanAddress` + tes | - |

## Temuan selama M7 dan perbaikannya

1. **Kebocoran redaksi log (nyata).** Uji properti acak menunjukkan IP/MAC/IPv6/hex panjang yang menempel pada huruf
   (`tv192.168.1.77`, `perangkatAA:BB:...`) lolos karena regex memakai `\b`; token pairing diawali garis bawah (`code_ABC123`) juga.
   Diperbaiki dengan batas yang tepat per pola; regresi di `DiagLogLeakPropertyTest.secretsGluedToLettersOrUnderscoresAreStillMasked`.
2. **IP manual publik bisa disambung.** Aplikasi memegang INTERNET; input IP manual tidak dibatasi. Kini semua koneksi keluar lewat
   `LanAddress.isLan` di dua pintu (`TlsConnector.connect`, `TcpProbe.isOpen`); `TlsConnector.open` bersifat `private`. UI menampilkan
   pesan jelas (`disc_probe_not_lan`). CGNAT 100.64/10 (VPN overlay) sengaja ditolak untuk v1.
3. **Aturan keep protobuf terbukti perlu.** Mutasi nyata (hapus `keepclassmembers`, bangun ulang) → `check-r8-proto.py` gagal karena R8
   membuang field seperti `RemoteAppLinkLaunchRequest.appLink_` (dan `RemoteDeviceInfo.model_`, `RemoteAppInfo.label_`). Aturan itu menopang beban, bukan hiasan.
4. **Positif palsu yang diperbaiki di pemeriksa R8**: field `value` pada enum protobuf dibuang R8 (diizinkan, enum tidak dibaca lewat
   refleksi); pemeriksaan dipersempit ke kelas yang mewarisi `GeneratedMessageLite`.
5. **Helper log dengan nama peristiwa dinamis** di `ByremoteApp` dihapus (nama kini literal dan terverifikasi statis).
6. **Gerbang debug**: `check-manifest.py` memang gagal pada APK debug (debuggable; `ComponentActivity` diekspor oleh `ui-test-manifest`).
   Gerbang hanya berlaku untuk APK rilis.

## 1. R8 dan protobuf-lite

Konfigurasi: `isMinifyEnabled`, `isShrinkResources`, `proguard-android-optimize.txt` + `app/proguard-rules.pro`
(`-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }`, `-dontobfuscate`).

`scripts/check-r8-proto.py` membandingkan APK debug (tanpa penyusutan) dengan rilis: untuk setiap kelas pesan `remote/*` dan
`com/google/polo/wire/protobuf/*` yang ada di rilis, semua field instans harus identik; kelas wajib (`RemoteMessage`, `RemoteKeyInject`,
`OuterMessage`, `PairingRequest`, `Secret`) harus ada; tidak ada field kelas pesan yang bertipe kelas protobuf yang dibuang; nama kelas
aplikasi tidak diaburkan. 59 dari 118 kelas protobuf dibuang utuh karena tidak dirujuk (Builder, enum, pesan tak terpakai).
Bukti statis saja: R8 tidak berpura-pura bisa menggantikan uji di perangkat (PENDING-DEVICE, bagian fase 0).

## 2. Ukuran APK

Universal, tanpa kode native, jadi tidak ada pemisahan per-ABI. Ukuran rilis tak bertanda tangan: 3.314.287 byte (apkanalyzer
`download-size` 1.504.304 byte). Gerbang: ≤ 8.000.000 byte (H-05) **dan** ≤ baseline +10%.
**Catatan jujur:** tidak pernah ada baseline sebelumnya (M0 68.007 B, M5 340.708 B, M6 ≈3,3 MB; lonjakan karena Compose), jadi baseline
`scripts/apk-size-baseline.txt` = ukuran M7 sendiri. Gerbang +10% hanya melindungi dari pertumbuhan setelah ini. Target final
NFR-SIZE-01 "diisi pemilik" dan belum ada. APK debug (33,9 MB) tidak dikirim: memuat sekitar 12.000 kelas Compose/Material3 tanpa R8.

## 3 dan 4. Izin, dependensi, lisensi

`audit-deps.sh`: nol dependensi analitik/iklan/crash-reporting. `check-licenses.py`: 110 dependensi runtime hasil resolusi
`releaseRuntimeClasspath` (109 Apache-2.0, 1 BSD-3-Clause: protobuf-javalite); dibaca dari POM di cache Gradle (induk bila perlu);
`docs/third-party-licenses.md` dihasilkan dan dijaga sinkron; NOTICE merujuknya; `LICENSES/protobuf-javalite-BSD-3-Clause.txt`
ditambahkan; setelah review ia diganti dengan salinan harfiah LICENSE protobuf tag v36.2 (versi sebelumnya tidak memuat paragraf tambahan resmi tentang kode hasil kompilator). Lisensi `polo.proto` (Q-17b) terjawab: repo AOSP memuat NOTICE Apache-2.0. Lisensi MIT IRDB identik dengan salinan di repo (lisensi per-berkas turunan basis pihak ketiga tetap tak terverifikasi). Berkas NOTICE milik dependensi Apache-2.0 tidak diperiksa satu per satu.

## 5. Redaksi log (FR-SEC-001)

Lapisan: (a) `DiagLog` mengganti nilai field bernama sensitif, menyamarkan IP/MAC/IPv6/hex panjang/token 6-hex pada nilai string,
mengganti karakter kontrol, dan tidak pernah memanggil `toString()` objek; (b) `check-log-events.py` memastikan nama peristiwa
literal valid dan tidak ada `.message`/`toString()`/stack trace mentah di pemanggilan log (57 pemanggilan, 53 nama);
(c) tes: `DiagLogTest` (11) dan `DiagLogLeakPropertyTest` (3: uji properti acak 300 putaran × 2 bentuk, objek non-string, regresi). Uji properti ini gagal pada kode lama dan lulus setelah perbaikan, jadi terbukti menangkap bug nyata.
Batas: redaksi best-effort; teks bebas milik pengguna tidak pernah dikirim ke log oleh kode ini, tetapi tidak ada jaminan formal.

## 6. Backup

`check-manifest.py` membaca manifest APK rilis: `allowBackup=false`; `dataExtractionRules` (cloud-backup dan device-transfer) dan
`fullBackupContent` mengecualikan `root, file, database, sharedpref, external`; tanpa `<include>`; tidak debuggable; komponen exported
hanya `MainActivity`, `RemoteTileService` (izin `BIND_QUICK_SETTINGS_TILE`) dan `androidx.profileinstaller.ProfileInstallReceiver`
(izin `DUMP`). Mutasi nyata (hapus `external` dari cloud-backup) → gagal.

## 7. StrictMode

Terpasang hanya di build debug (`detectAll`, `penaltyListener`): pelanggaran dicatat ke log lokal sebagai WARN (tipe + frame, tanpa pesan)
dan terlihat di layar Log; tidak pernah mematikan proses. **Tidak ada klaim bersih**: tes instrumentasi tidak bisa dijalankan tanpa
perangkat, dan Robolectric tidak menghasilkan pelanggaran StrictMode nyata. Titik rawan dari tinjauan kode yang perlu dilihat di perangkat:
pembacaan `SharedPreferences` saat start (`SettingsStore`), pembuatan direktori `filesDir/logs` pada pemakaian pertama `AppLog`.
Penulisan berkas log, bagikan log, dan pembacaan log lama sudah di luar thread utama.

## 8. INTERNET hanya untuk soket LAN (tinjauan kode)

Izin INTERNET diperlukan Android untuk soket TCP/TLS ke TV. Tinjauan:

```
$ grep -rnE "HttpURLConnection|java\.net\.URL\b|URL\(|OkHttp|WebView|DownloadManager|HttpClient|InetAddress\.getBy|openConnection|DatagramSocket|ServerSocket" --include=*.kt  <semua src/main produksi>
core-protocol/src/main/kotlin/id/byremote/tv/protocol/LanAddress.kt:30:    /** Hanya literal IP; `InetAddress.getByName` tidak pernah dipanggil dengan
core-protocol/src/main/kotlin/id/byremote/tv/protocol/LanAddress.kt:35:            return if (octets.all { it <= 255 }) InetAddress.getByAddress(ByteA
core-protocol/src/main/kotlin/id/byremote/tv/protocol/LanAddress.kt:37:        if (':' in h && IPV6_CHARS.matches(h)) return try { InetAddress.getByNa
(keluaran: hanya LanAddress.kt yang memakai InetAddress.getByName, dan hanya untuk literal IP)

$ grep -rnE "\bSocket\(|\.connect\(" --include=*.kt  <src/main produksi>
app/src/main/kotlin/id/byremote/tv/TvSessionManager.kt:64:        if (hidAddress != null) { c.hidManager.start(); c.hidManager.connect(hidAddress) }
app/src/main/kotlin/id/byremote/tv/android/HidPlatformAdapter.kt:80:    override fun connect(address: String): Boolean = guarded("connect") { hid?.con
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/PairingSession.kt:41:            TlsConnector.connect(host, port, identity, trust, RESPONSE_TIMEO
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/Tls.kt:174:        val raw = Socket()
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/Tls.kt:177:            raw.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/Discovery.kt:42:                Socket().use { it.connect(InetSocketAddress(host, port), timeoutM
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/Discovery.kt:109:            TlsConnector.connect(host, wakePort, identity, PinningTrustManager(p
driver-atv/src/main/kotlin/id/byremote/tv/driver/atv/ControlSession.kt:113:            TlsConnector.connect(host, port, identity, PinningTrustManager(
driver-bthid/src/main/kotlin/id/byremote/tv/driver/bthid/BtHidManager.kt:157:        if (!platform.connect(address)) onConnectFailed()
```

Tidak ada HTTP/URL/WebView/unduhan/DNS. Soket keluar hanya di `TlsConnector` (pairing, kontrol, wake) dan `TcpProbe` (probe port),
keduanya dijaga `LanAddress.isLan` (privat IPv4, link-local, loopback, ULA IPv6; ditolak: publik, nama host, CGNAT). Discovery memakai
`NsdManager` (mDNS) dan menghasilkan IP literal. Tes: `LanAddressTest`, `TlsTest.tlsConnectorRefusesPublicAndNameHostsBeforeAnyConnectionAttempt`,
`TlsTest.tcpProbeRefusesPublicHostsImmediatelyButStillReachesLanPorts` (kontrol positif ke 127.0.0.1).

## Keluaran nyata gerbang

```
$ bash scripts/test-scripts.sh
OK: 78 skenario skrip lulus.

$ python3 scripts/check-test-counts.py
OK: semua @Test dijalankan.

$ bash scripts/audit-forbidden-patterns.sh
OK: tidak ada pola terlarang di 77 berkas produksi.

$ bash scripts/audit-deps.sh
OK: tidak ada dependensi analitik/iklan/crash-reporting (14 berkas dipindai).

$ python3 scripts/check-log-events.py
OK: 57 pemanggilan log, 53 nama peristiwa literal dan valid, 0 peringatan.

$ python3 scripts/check-ir-provenance.py
OK: provenance lengkap untuk /home/user/Byremote-tv/ir-db

$ python3 scripts/gen-strings.py --check
OK: 248 string ID+EN, tanpa kata ganti pada teks ID.

$ apkanalyzer apk file-size app/build/outputs/apk/release/app-release-unsigned.apk
3314287
$ apkanalyzer apk download-size app/build/outputs/apk/release/app-release-unsigned.apk
1504304
$ aapt2 dump permissions app/build/outputs/apk/release/app-release-unsigned.apk
package: id.byremote.tv
uses-permission: name='android.permission.INTERNET'
uses-permission: name='android.permission.ACCESS_NETWORK_STATE'
uses-permission: name='android.permission.ACCESS_WIFI_STATE'
uses-permission: name='android.permission.CHANGE_WIFI_MULTICAST_STATE'
uses-permission: name='android.permission.BLUETOOTH_CONNECT'
uses-permission: name='android.permission.BLUETOOTH' maxSdkVersion='30'
uses-permission: name='android.permission.BLUETOOTH_ADMIN' maxSdkVersion='30'
uses-permission: name='android.permission.TRANSMIT_IR'
uses-permission: name='android.permission.RECORD_AUDIO'
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
permission: id.byremote.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
uses-permission: name='id.byremote.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
$ bash scripts/audit-release.sh
== Izin APK rilis cocok PRD §11
$ /home/user/Byremote-tv/scripts/check-permissions.sh /home/user/Byremote-tv/scripts/../app/build/outputs/apk/release/app-release-unsigned.apk
Izin pada APK:
  android.permission.ACCESS_NETWORK_STATE
  android.permission.ACCESS_WIFI_STATE
  android.permission.BLUETOOTH
  android.permission.BLUETOOTH_ADMIN
  android.permission.BLUETOOTH_CONNECT
  android.permission.CHANGE_WIFI_MULTICAST_STATE
  android.permission.FOREGROUND_SERVICE
  android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE
  android.permission.INTERNET
  android.permission.POST_NOTIFICATIONS
  android.permission.RECORD_AUDIO
  android.permission.TRANSMIT_IR
  id.byremote.tv.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
OK: semua izin ada di daftar.
-> LULUS

== Manifest: backup dikecualikan, tidak debuggable, komponen exported
$ python3 /home/user/Byremote-tv/scripts/check-manifest.py /home/user/Byremote-tv/scripts/../app/build/outputs/apk/release/app-release-unsigned.apk
OK: backup dikecualikan penuh (allowBackup=false + aturan ekstraksi/backup), tidak debuggable, 3 komponen exported sesuai daftar izin.
-> LULUS

== R8 tidak membuang field protobuf; nama tidak diaburkan
$ python3 /home/user/Byremote-tv/scripts/check-r8-proto.py /home/user/Byremote-tv/scripts/../app/build/outputs/apk/debug/app-debug.apk /home/user/Byremote-tv/scripts/../app/build/outputs/apk/release/app-release-unsigned.apk
OK: 59 dari 118 kelas protobuf bertahan di rilis dengan field identik; 59 dibuang utuh (tidak dipakai).
-> LULUS

== Ukuran APK rilis (batas keras 8 MB dan baseline +10%)
$ /home/user/Byremote-tv/scripts/check-apk-size.sh /home/user/Byremote-tv/scripts/../app/build/outputs/apk/release/app-release-unsigned.apk
ukuran=3314287 baseline=3314287 batas+10%=3645715 batas_keras=8000000
OK: ukuran dalam batas.
-> LULUS

== Lisensi dependensi runtime + NOTICE
$ python3 /home/user/Byremote-tv/scripts/check-licenses.py
OK: 110 dependensi runtime, semua berlisensi diizinkan {'Apache-2.0': 109, 'BSD-3-Clause': 1}; dokumen dan NOTICE sinkron.
-> LULUS

```

## Cara mengulang

```
./gradlew test :app:lintDebug :app:assembleDebug :app:assembleRelease --no-daemon
bash scripts/test-scripts.sh && python3 scripts/check-test-counts.py && bash scripts/audit-forbidden-patterns.sh \
  && bash scripts/audit-deps.sh && python3 scripts/check-log-events.py && python3 scripts/check-ir-provenance.py \
  && python3 scripts/gen-strings.py --check && bash scripts/audit-release.sh
```
Memperbarui lisensi bila dependensi berubah: `python3 scripts/check-licenses.py --write`. Memperbarui baseline ukuran: ubah
`scripts/apk-size-baseline.txt` di commit terpisah dengan alasan tertulis.

## Yang belum bisa dibuktikan (PENDING-DEVICE)

R8 vs protobuf saat dijalankan; StrictMode bersih; Keystore untuk sertifikat klien TLS (Q-16); FGS/notifikasi/tile; perilaku backup di
perangkat; penulisan berkas log di perangkat; ukuran log pada pemakaian panjang.
