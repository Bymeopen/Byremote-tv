# Review lanjutan: kualitas tes dan logika inti

Metode: baca kode, `./gradlew test --offline` di pohon utama (BUILD SUCCESSFUL), dan mutasi manual di salinan `/tmp/claude-0/-home-user-Byremote-tv/f67111fa-b4d4-5014-a739-f2e3c7c85918/scratchpad/wt` memakai `scripts/mutate.py --root ... --file ...` (berkas mutasi di luar repo). Pohon utama tidak diubah.

## 1. Jumlah tes per modul (hasil XML, 0 gagal, 0 dilewati)
| Modul | Tes |
|---|---|
| controller | 187 |
| app (Robolectric) | 143 |
| driver-atv | 80 |
| driver-bthid | 71 |
| driver-ir | 53 |
| core-protocol | 51 |
| data | 8 |
| ir-db | tidak ada modul/tes di pohon ini |

## 2. Hasil mutasi (tertangkap = tes gagal = bagus; LOLOS = celah tes). Semua diverifikasi dengan menjalankan tes.
| Mutan | Hasil |
|---|---|
| Themes.isDark: DUSK jadi terang | tertangkap |
| Themes.scheme: kontras tinggi selalu LIGHT | tertangkap |
| Themes.isDark: SYSTEM mengabaikan systemDark | tertangkap |
| ThemePalettes.mix: t terbalik | tertangkap |
| DiscoveryDiagnosis: FOUND pakai targetFound | tertangkap |
| DiscoveryDiagnosis: nilai bawaan probeUsable | tertangkap |
| DiscoveryDiagnosis: MIN_CONCLUSIVE_MS 80 ms | tertangkap |
| KeyboardSheet: kirim lewat tombol IME tanpa cek `text.enabled` | tertangkap |
| KeyboardSheet: ikon kirim kompak tanpa cek `text.enabled` | tertangkap |
| **Themes.tactile: kontras tinggi gelap selalu HC_LIGHT** | **LOLOS (di modul controller)** |
| **Themes.tactile: EMERALD memakai palet taktil CREAM** | **LOLOS** |
| **ThemePalettes.mix: kanal R dan G tertukar** | **LOLOS** |
| **Themes.preview: latar dan permukaan tertukar** | **LOLOS** |
| **DiscoveryDiagnosis: urutan TOO_SHORT vs RESOLVE_PROBLEM ditukar** | **LOLOS** |
| **DiscoveryDiagnosis: urutan `!probeUsable` vs `probeFound>0` ditukar** | **LOLOS** |
| **SettingsStore: tema selalu disimpan sebagai "SYSTEM"** | **LOLOS (seluruh :app test hijau)** |
| **NsdDiscovery: `probeUsable = true` permanen** | **LOLOS** |
| **NsdDiscovery: multicast lock tidak dilepas di awaitClose** | **LOLOS** |
| **NsdDiscovery: pemilihan IPv4 dihapus** | **LOLOS** |
| **Manifest: android:roundIcon dihapus** | **LOLOS (IconsTest tetap hijau)** |

## 3. Temuan

### A. Celah tes
1. **Penting, diverifikasi (mutasi S1).** Tema pilihan pengguna tidak diuji persistensinya. `SettingsStoreTest` (app/src/test/kotlin/id/byremote/tv/SettingsStoreTest.kt, 2 tes, nol sebut tema) tidak menyentuh `theme`. Skenario: `SettingsStore.kt:36` berhenti menyimpan `theme` atau `enumOf("theme", ...)` di baris 24 salah, pengguna memilih Zamrud, menutup aplikasi, tema kembali ke bawaan, semua tes hijau. `pickingEachThemeUpdatesSelectionAndKeepsOtherSettings` hanya menguji state di memori.
2. **Penting, diverifikasi (mutasi T3).** `ThemesTest.highContrastOverridesAnyTheme` (controller/.../ThemesTest.kt) memeriksa `Tactile.raised == false`, padahal HC_LIGHT dan HC_DARK sama-sama tidak timbul, sehingga bagian taktil mode kontras tinggi gelap bisa memakai palet terang tanpa terdeteksi. Perbaikan: `assertEquals(TactilePalette.HC_DARK, ...)`.
3. **Penting, diverifikasi (mutasi T4).** `everyThemeHasUniqueSchemeExceptDefaultsAndIsNotHighContrast` hanya membandingkan `Scheme`, bukan `Tactile`. Pemetaan `Themes.tactile` yang salah untuk satu tema (EMERALD memakai CREAM) lolos. Nama tes juga keliru: ia tidak menguji "bukan kontras tinggi" dan `.raised` selalu true untuk semua palet non-HC (asersi nyaris vakuous).
4. **Minor, diverifikasi (T5).** `mixBlendsChannels` memakai hitam dan putih (kanal sama), jadi pertukaran kanal tidak terdeteksi. Pakai warna berkanal berbeda (mis. 0xFF102030 dan 0xFF908070).
5. **Minor, diverifikasi (T6).** `Themes.preview` (Themes.kt, fungsi `preview`) tidak diuji sama sekali, padahal dipakai pemilih tema.
6. **Penting, diverifikasi (D1, D2).** `DiscoveryDiagnosisTest` hanya menguji satu kondisi per tes dan tidak menguji tabrakan prioritas. Contoh: tidak ada tes `verdict(false, found=1, resolved=0, probe=0, ms=500)`. Perilaku saat ini adalah RESOLVE_PROBLEM walau pengguna baru keluar setelah 0,5 detik (resolve butuh sampai 5 dtk), jadi diagnosis menyesatkan, tetapi tes tidak mengikat perilaku mana pun. Begitu pula `probeUsable=false` bersama `probeFound>0`.
7. **Penting, diverifikasi (N1-N3).** `NsdDiscovery.kt` tidak punya satu pun tes (grep: 0 berkas tes menyebutnya). Mutan berikut semuanya lolos: kebocoran multicast lock (baris 110), verdict dengan probeUsable salah (106), pemilihan IPv4 (69-70). Itu tepat bagian yang diubah sejak fa63c81 (diagnose, probe, AtomicBoolean, urutan penutupan). Robolectric menyediakan `ShadowNsdManager` dan `ShadowWifiManager` (lock), jadi tes lock dan urutan stop dapat dibuat. Pemilihan IPv4 pada API 34+ dapat diuji dengan mengekstrak fungsi murni `pickHost(candidates)`.
8. **Minor, diverifikasi.** `IconsTest.launcherIconIsAdaptiveWithThemedLayer`: helper `roundIconResIdCompat` (IconsTest.kt, sekitar baris 46) mengabaikan penerimanya dan hanya `getIdentifier("ic_launcher_round")`, jadi selalu bukan nol selama file mipmap ada. Menghapus `android:roundIcon` dari AndroidManifest.xml tetap hijau. Pakai `ctx.applicationInfo.roundIcon` (API 31+) atau `PackageManager.getApplicationInfo(...).roundIcon` yang sebenarnya.
9. **Minor, dugaan.** `SizeMatrixFont2Test` (SizeMatrixTest.kt, bagian akhir) hanya `assertExists()` pada content description tab. `KeyButton` selalu memasang `description = label` (KeyboardSheet.kt:146) walau label visual dihapus, jadi asersi ini lolos baik label terpotong maupun tidak. Nilai tes ada di `check(120)` (batas tinggi/area sentuh), bukan asersi tambahan.
10. **Minor, diverifikasi.** `textFieldIsUsableWhileDisconnectedButSendingStaysLocked` baik (mutan K1 dan K2 tertangkap). Belum diuji: tombol Kirim panel tidak-kompak (KeyboardSheet.kt:203) memanggil `sendText` tanpa cek `text.enabled` di dalam lambda (hanya `enabled=` yang menjaga), dan tombol OK/Enter saat terputus.
11. **Kerapuhan Robolectric, dugaan.** `pickingEachThemeUpdatesSelectionAndKeepsOtherSettings` mengandalkan `performScrollTo()` pada layar dengan 8 chip dan `waitForIdle` per iterasi. Stabil saat ini (lolos), tetapi memutus asumsi urutan `ThemeMode.entries.chunked(2)` bila tema ditambah. `themePickerListsEveryThemeAndMarksTheCurrentOne` bernilai: ia memaksa tema baru punya nama.

### B. Logika inti
12. **Penting, bukti dari pembacaan deterministik.** `DiscoveryDiagnosis.verdict` (DiscoveryDiagnosis.kt, urutan `when`): `targetFound > 0` dievaluasi sebelum `elapsedMs < MIN_CONCLUSIVE_MS`, jadi `verdict(false,1,0,0,500)` = RESOLVE_PROBLEM. Skenario: layanan terlihat, resolve masih berjalan (sampai 5 dtk), pengguna keluar layar, log `nsd_closed` mencatat `seen_but_unresolved` (tuduhan palsu terhadap NsdManager). Ubah urutan: TOO_SHORT sebelum RESOLVE_PROBLEM (mutan D1 membuktikan tes tidak akan menahan).
13. **Minor, pembacaan.** NsdDiscovery.kt:66 menaikkan `resolvedCount` sebelum alamat dipilih. Bila `candidates` kosong atau `hostAddress` null (baris 70-71), flow `return@launch` tanpa log dan tanpa emisi, sedangkan verdict menjadi FOUND. TV tampak "ditemukan" di log namun tidak muncul di daftar.
14. **Penting untuk API 34+, dugaan (perlu perangkat).** Baris 69 memakai `resolved.hostAddresses` hanya saat SDK >= 34, tanpa jatuh balik ke `resolved.host` bila daftarnya kosong. Bila `resolveService` yang dideprekasi tidak mengisi `hostAddresses` pada sebagian OEM, TV hilang diam-diam hanya di Android 14+. Saran: `candidates = hostAddresses.ifEmpty { listOfNotNull(host) }`. Cabang API 28-33 benar-benar hanya mengandalkan `host` (satu alamat), sehingga preferensi IPv4 di baris 70 tidak berfungsi di sana (tidak ada pilihan).
15. **Minor, pembacaan.** NsdDiscovery.kt:41 mencatat `"probe" to PROBE_TYPE` pada `nsd_diag_start` walau `diagnose=false` (jalur TvSessionManager.kt:131 dan AppViewModel.kt:821). Log menyesatkan: tidak ada probe berjalan.
16. **Minor, pembacaan.** Penutupan (baris 104-111): `stopServiceDiscovery` hanya menangkap `IllegalArgumentException`. Bila `stopServiceDiscovery(probe)` melempar jenis lain (mis. IllegalStateException pada sebagian OEM), `listener` tidak dihentikan dan `lock.release()` terlewat: multicast lock bocor sampai proses mati. Pembungkus `try/finally` untuk `lock.release()` lebih aman. Urutan saat ini (probe, listener, lock) sudah benar bila tidak ada pengecualian.
17. **Minor, pembacaan.** Resolve yang kehabisan waktu (5 dtk, baris 44) tidak dapat dibatalkan di NsdManager API <34; resolve berikutnya akan dapat `FAILURE_ALREADY_ACTIVE` sampai callback lama kembali, lalu TV dibuang (baris 65 `nsd_resolve_none`) tanpa percobaan ulang. Mutex per flow tidak melindungi dari flow lain yang berjalan bersamaan (health-check AppViewModel.kt:821 plus layar pencarian atau reconnect TvSessionManager.kt:131).
18. **Dicek, tidak ditemukan bug.** `AtomicBoolean/AtomicInteger` aman untuk akses dari callback binder dan coroutine. `probeStarted` (var tertangkap) hanya ditulis di thread pembuat flow sebelum `awaitClose`; kondisi balapan hanya bila callback gagal-mulai probe tiba sebelum penugasan, dan itu ditangani oleh `catch IAE`. Jalur gagal-mulai (88-93) melepas lock dengan benar. `close()` dari `onStartDiscoveryFailed` menghasilkan penutupan normal tanpa galat ke UI (AppViewModel hanya menampilkan "tidak ada TV" lewat timeout; pengguna tidak diberi tahu bahwa mulai-pencarian gagal) — UX minor.

## 4. Cakupan: modul/jalur paling lemah (tanpa menulis tes)
- Tidak punya tes sama sekali (grep di `*/src/test`): `TvSessionManager` (reconnect, penentuan IP lama vs mDNS, baris 120-145), `NsdDiscovery`, `AppViewModel` (pairing UI, startDiscovery, probeIp, kesehatan), `HidPlatformAdapter`, `IrTransmitterAdapter` (jalur kirim IR nyata ke ConsumerIrManager), `AndroidCredentialStore` (penyimpanan sertifikat/pin hasil pairing), `service/ConnectionService` dan `RemoteTileService`. Ini jalur kritis: pairing end-to-end di sisi Android, reconnect, dan IR nyata hanya diuji di lapisan driver dengan palsu.
- Pairing: `PairingSessionTest` (8) dan `PairingEngineTest` (10) kuat di lapisan protokol, tetapi sambungan ke penyimpanan kredensial dan UI hanya lewat tes layar.
- Reconnect: `ReconnectTest` (6) di driver-atv; logika pemilihan IP versus mDNS di TvSessionManager tanpa tes.
- IR: `IrSenderTest` (10), `IrEncoderRealDataTest` (13), `IrTvDriverTest` (8) cukup untuk enkoder; adapter ke perangkat keras nol.
- HID: `BtHidManagerTest` (31) kuat untuk mesin status; adapter platform nol.
- `data`: hanya 8 tes (AppDatabaseTest), tanpa tes migrasi (periksa bila skema berubah).
- `ir-db`: modul tidak ada; basis kode IR berasal dari skrip, bukan modul bertes.

## 5. Status pohon kerja
`git status` hanya menunjukkan berkas laporan tidak terlacak (milik reviewer lain dan laporan ini). Tidak ada perubahan pada sumber atau tes; mutasi hanya di salinan di scratchpad.
