# Analisis celah UX dan dasar desain UI (M6)

Status: **usulan, belum diimplementasikan** (UI saat ini = 0; `MainActivity` hanya placeholder).
Bahan: riset pemilik (`Riset_UI_UX_Aplikasi_Remote_TV_dan_Usulan_Menu_Byremote_TV.md`), `docs/PRD.md`, kode M0–M5, dan riset tambahan 2026-11-18.
Label: **[Fakta]** terverifikasi ke sumber resmi · **[Komunitas]** laporan pihak ketiga · **[Opini]** rekomendasi saya · **[Belum diverifikasi]**.

## 1. Kesimpulan

1. Riset pemilik kuat untuk **pola** (satu layar remote, panel sesuai kebutuhan, status jujur berbasis kemampuan) dan sejalan dengan arsitektur kita: `Cap` + orkestrator + `Dispatch.channel` memang menyediakan data untuk UI berbasis kemampuan.
2. Ada **9 ketegangan** antara riset, PRD, dan kode yang harus diputuskan sebelum membangun (bagian 2); 4 butuh keputusan pemilik (bagian 7).
3. Ada **celah riset** yang belum tercakup: perilaku Android 16 (edge-to-edge, layar besar), pengujian aksesibilitas tanpa perangkat, tren IR blaster, nada bahasa Indonesia, keselamatan tombol Power, aksesibilitas touchpad (bagian 3).
4. Beberapa kontrol di riset **belum punya dasar di kode** (Guide, Input, Rewind/FF): perlu penambahan `RemoteKey` (bagian 4).

## 2. Ketegangan riset ↔ PRD ↔ kode

| # | Butir riset | PRD / kode saat ini | Rekomendasi [Opini] |
|---|---|---|---|
| 1 | Kontrol di notifikasi **default mati** (pola BT Remote) | FR-QS-001: notifikasi FGS wajib punya Vol±/Play/Putuskan; `ConnectionService` kini selalu memasang 4 aksi | Notifikasi FGS tetap ada (syarat Android); **tombol aksi** Vol/Play bisa dimatikan di Pengaturan, "Putuskan" selalu ada. Perlu ubah `ConnectionService`. |
| 2 | Kartu "Samsung/LG" → IR saja | Matriks §6: HID "terbatas" juga tersedia untuk Samsung/LG | Tawarkan **IR dan Bluetooth** bersama, urut sesuai kemampuan ponsel; teks jujur "Wi-Fi Samsung/LG belum didukung (v1.1)". |
| 3 | "Cari otomatis" kode IR (brute force, pola IR Finder / TV KILL) | FR-IR-003: wizard coba-kode berurutan per merek; tidak ada pencarian lintas merek | v1: wizard per merek saja. "Cari otomatis" **ditunda**; bila ditambah, hanya dalam merek terpilih dengan peringatan (risiko mematikan/menyalakan TV orang lain). |
| 4 | Ekspor/Impor konfigurasi TV | PRD: tanpa cloud; kredensial dikecualikan backup; kunci klien di Keystore **non-exportable** | Konfigurasi yang bisa diekspor **tanpa kunci/pin**; impor di perangkat lain berarti pair ulang. v1 cukup "Hapus semua pasangan" + ekspor log; ekspor konfigurasi = Could/v1.1. |
| 5 | Widget layar utama | FR-QS-003: Could, v1.1 | Tidak di v1. Tile (FR-QS-002) dan notifikasi tetap v1. |
| 6 | Mic **nonaktif** di luar saluran jaringan | FR-VOI-002: STT di ponsel → teks lewat HID | Mic aktif di HID dengan label "Ketik lewat suara" (bukan asisten TV); nonaktif di IR dengan alasan. |
| 7 | Layar Pemilih TV: "urutan prioritas saluran" bisa diubah | `ChannelConfig.priority` ada di Room, tetapi `RemoteController` memakai `DefaultPriorities` tetap | v1: **sakelar aktif/nonaktif per saluran** (kill switch sudah ada); urutan tetap. Urutan kustom = v1.1. |
| 8 | Kesehatan Koneksi: "subnet ponsel vs IP TV", baterai, izin | `RemoteServiceProbe` ada; cek subnet/baterai/izin **belum ada kodenya** (FR-HLT-001) | Tugas M6: `HealthChecks` murni di JVM (testable) + adaptor Android. |
| 9 | Tombol volume fisik ponsel = volume TV | Tidak ada di PRD | Tambahkan sebagai **Should**, hanya saat layar Remote terlihat (`onKeyDown` pada Activity; tidak merebut volume global). Default: pemilik memutuskan (Q3). |

Selaras tanpa konflik: bottom sheet 3 posisi dengan tombol eksplisit untuk TalkBack (FR-KBD-001), tanpa akun/iklan/paywall, 48 dp, kontras 4,5:1, daftar TV tanpa duplikat (kita dedup per instance mDNS; PRD menyebut sidik jari, lihat PROGRESS), pairing hex 6 karakter (jangan batasi angka).

## 3. Celah riset dan hasil riset tambahan

| Topik | Temuan | Dampak desain |
|---|---|---|
| Aplikasi resmi Google | Remote Android TV kini juga di **Google Home** (v2.46): menurut Android Central tanpa tombol volume/mute dan sulit ditemukan [Komunitas, pelaporan 2025; kondisi 2026 **belum diverifikasi**]. Google I/O 2026 menekankan *pointer remote* [Komunitas]. | Diferensiasi: **volume/mute selalu satu ketukan**, tanpa menyelam menu. Touchpad-pointer tetap "terbatas" (PRD). |
| Android 16 (targetSdk 36) | Edge-to-edge **wajib tanpa opt-out**; predictive back aktif default; batasan orientasi/resizable/aspect **diabaikan di layar ≥600 dp** [Fakta, Android Developers: behavior changes 16]. | Layout **adaptif** (HP, lipat, tablet, landscape) sejak awal; `enableEdgeToEdge`, inset pada bilah atas/bawah, `BackHandler`; tes lebar 360/600/840 dp. |
| Distribusi Android di Indonesia | StatCounter 2026: Android 11–16 masing-masing sekitar 10–33% bergantung bulan; **angka antar-halaman tidak konsisten** [Komunitas]. | `minSdk 28` tepat; uji API 28 dan 36 (izin Bluetooth beda di 31+). Baca StatCounter langsung sebelum menetapkan target uji. |
| IR blaster | Flagship (Samsung, Pixel, iPhone) umumnya tanpa IR; tersisa di Xiaomi/Redmi/Poco kelas menengah [Komunitas, sumber ritel]. **Tidak ada angka pangsa Indonesia** (perlu IDC/Counterpoint). | Jangan menjadikan IR jalur utama. Onboarding harus cepat menyatakan "ponsel ini tanpa IR" dan menawarkan Wi-Fi/Bluetooth. |
| Haptik | Compose: `HapticFeedbackType.Confirm/Reject` [Fakta, dokumentasi Compose]. Level API dan status deprecation platform **tidak konsisten antar sumber** [Belum diverifikasi]. Prinsip resmi: "lebih baik tanpa haptik daripada haptik buzzy" (riset pemilik). | Pakai API Compose, satu pola per aksi (tekan = tajam, ditolak = `Reject`), sakelar "Getar" di Pengaturan, uji di perangkat. |
| Bahasa UI | Tidak ada aturan baku Google untuk Indonesia; "Anda" vs "kamu" bergantung nada merek [Komunitas, artikel UX writer]. Kalimat pendek lebih baik: "Hapus barang dari keranjang?" ketimbang versi panjang [Komunitas]. | Putuskan nada (Q1). Kalimat pendek, menyebut apa yang terjadi + tindakan; teks galat wajib PRD §10 dipakai apa adanya. |
| Pengujian aksesibilitas tanpa perangkat | Compose test v2 (`createComposeRule(ComposeUiTestConfig)`) tersedia [Fakta, dokumentasi Compose]. `enableAccessibilityChecks` di **Robolectric**: sumber pihak ketiga menyebut hasilnya tidak meyakinkan [**Belum diverifikasi**]. | Jangan mengandalkan ATF di Robolectric. Rencana: (a) tes Compose Robolectric untuk **semantik** (`contentDescription`, role) dan **ukuran** (`assertHeightIsAtLeast(48.dp)`); (b) **kontras dihitung** dari token di tes JVM murni; (c) Accessibility Scanner + TalkBack di perangkat = lembar S-16. |
| Bottom sheet | Dokumentasi Compose memakai `ModalBottomSheet` + `skipPartiallyExpanded` [Fakta]. PRD mensyaratkan sheet **persisten non-modal**. Detail `BottomSheetScaffold`/`skipHiddenState` **belum diverifikasi** di sesi ini. | Model state sheet ditulis sendiri di JVM (`Hidden/Peek/Expanded`, aturan seret hanya dari handle, putaran saat diketuk) dan diuji; UI Compose tipis di atasnya. Verifikasi API saat implementasi. |
| Keselamatan tombol Power | Riset tidak membahas; tidak ada sumber yang saya temukan. | [Opini] Power **terpisah visual** dari D-pad, jarak ≥8 dp, di luar zona jempol utama. Tap langsung vs tahan: Q2. |
| TalkBack dan touchpad | Gesture sapuan bentrok dengan penjelajahan TalkBack [Opini; API standar, belum dicek di sesi ini]. | Bila TalkBack aktif: mode D-pad default dan touchpad menyediakan `customActions`/tombol arah; sudah selaras FR-KBD-001. |
| Skala font 200% dan layar kecil | Tidak dibahas riset. | Layar Remote harus tetap memuat kontrol inti; baris sekunder boleh bergulir; tes `fontScale` 1,0/1,3/2,0. |
| Ukuran APK | APK rilis sekarang 340 KB tanpa UI (belum termasuk aset `ir-db`). Compose + Material 3 menambah ukuran. | Ukur setelah UI; gerbang H-05 (≤8 MB per-ABI) dilaporkan jujur. |
| Keadaan galat belum punya layar | FR-SEC-002 dialog "identitas TV berubah — pair ulang?", peringatan non-ASCII HID, konflik `registerApp`, profil HID tidak tersedia, izin ditolak. | Daftar keadaan → komponen di bagian 5. |

## 4. Pemetaan kemampuan → UI (sesuai kode)

| Kontrol UI | `Cap` | Saluran yang bisa | Alasan bila nonaktif (teks) |
|---|---|---|---|
| D-pad, OK | NAV | V2, HID (panah/Enter), IR | "Belum ada saluran terhubung" |
| Back, Home, Menu | NAV | V2, HID (consumer), IR bila kode ada | idem; IR: "Kode IR tombol ini belum ada" |
| Volume, Mute | VOLUME | V2, HID, IR | idem |
| Bilah level volume | STATUS | **hanya V2** | disembunyikan (bukan nonaktif); level tidak diketahui di HID/IR |
| Power | POWER_OFF + POWER_ON | V2 (+6465 eksperimental), HID (terbatas), IR | "Menyalakan lewat Wi-Fi tidak tersedia; gunakan IR atau remote fisik" |
| Angka 0–9 | NAV (`DIGIT_*`) | V2, HID, IR | — |
| Kanal +/− | NAV | V2, IR; **HID tidak** (`HidKeyMap` null) | "Kanal tidak tersedia lewat Bluetooth" |
| Keyboard | TEXT | V2, HID; IR **tidak** | "IR tidak mendukung teks"; V2 tanpa kolom aktif: "TV belum meminta teks. Pilih kolom pencarian di TV dulu" |
| Mic | VOICE (V2 via `ControlSession`) / STT→TEXT (HID) | V2, HID | IR: "Suara tidak tersedia lewat IR" |
| Aplikasi | APP_LAUNCH | **hanya V2** | "Peluncur aplikasi hanya lewat Wi-Fi" |
| Mouse/touchpad-pointer | MOUSE | **hanya HID** | "Mode mouse butuh Bluetooth HID" |
| Media: Play/Jeda, ⏮, ⏭ | NAV | V2, HID (consumer), IR | — |
| Media: ⏪, ⏩; Guide; Input; Info | — | **belum ada `RemoteKey`**; keycode V2 tersedia (`MEDIA_REWIND`, `MEDIA_FAST_FORWARD`, `GUIDE`, `TV_INPUT`, `INFO`, `SETTINGS`, `CAPTIONS`, `PROG_*`); HID tidak punya usage; IR bergantung berkas | Tambah `RemoteKey` (V2 + IR); HID: "tidak tersedia lewat Bluetooth" |

Prinsip render: kontrol tidak didukung → **nonaktif + alasan saat diketuk** (snackbar), kecuali seluruh grup tak relevan. Alasan berasal dari tabel ini, bukan dari `if` tersebar di Composable.

## 5. Spesifikasi desain (penyesuaian atas usulan riset)

**Token** (satu berkas `ui/theme/Tokens.kt`): skala spasi 4/8/12/16/24/32/48 dp; radius 8/16/penuh; tipografi 3 tingkat (judul 22 sp, isi 16 sp, label 12 sp tebal); warna dari benih teal gelap `#0F4C5C` (sama dengan ikon), terang/gelap/ikuti sistem, tanpa ungu bawaan template, tanpa gradien; ikon vektor monokrom; animasi ≤200 ms hanya sebagai umpan balik dan tetap berfungsi pada animator scale 0.

**Layar Remote** (atas → bawah): bilah (nama TV ▾ · chip saluran · Power) → baris info app aktif (hanya V2) → area navigasi ≈45% tinggi (D-pad cincin atau touchpad) → Back/Home/Mic → Vol−/Mute/Vol+ (+ bilah level bila V2) → handle sheet "Panel lainnya".
- **Chip saluran** dari `RemoteController.activeChannel(cap)` dan `Dispatch.fallback` (FR-FB-002): "Wi-Fi", "Bluetooth", "IR", "Terputus". Fallback diberi ikon + log, tanpa antre diam-diam.
- **Banner terputus** (satu baris, aksi utama "Sambungkan ulang", sekunder "Pakai IR" bila ada). TV tidur: "TV tidak terjangkau. Nyalakan dengan remote fisik atau IR."
- **D-pad** komponen kustom (Canvas) dengan 4 segmen ≥64 dp dan OK ≥72 dp, tiap segmen punya `semantics` ("Atas", "OK", …); tekan-tahan = `holdKey`.
- **Panel keyboard**: model state di JVM; tab ⌨/123/▶/▦; teks mengikuti §4; `imePadding()`; drag hanya lewat handle; ketukan handle memutar Hidden→Peek→Expanded; draf lokal tersimpan (FR-KBD-004).
- **Onboarding** ≤3 langkah: jenis TV (4 kartu ≥72 dp; Samsung/LG menawarkan IR + Bluetooth) → penemuan (satu entri per instance, badge "Sudah dipasangkan", IP manual) → pairing (keypad **hex** 6 karakter, kode salah ditolak lokal, "kode tidak cocok").
- **Kesehatan Koneksi**: daftar hijau/kuning/merah + satu tombol perbaikan per baris; wizard OEM; "Uji koneksi" (20 ping, rata-rata/p95); "Salin laporan" memakai `DiagLog` (sudah terredaksi).
- **Pengaturan**: tema, bahasa, getar, ukuran tombol, tekan-tahan, volume fisik, aksi notifikasi, kill switch per saluran, "Hapus semua pasangan". **Tentang**: penafian merek, lisensi (NOTICE), privasi.
- **Aksesibilitas bawaan**: target ≥48 dp dan jarak ≥8 dp; `contentDescription` bermakna; urutan fokus; tombol eksplisit untuk gesture; kontras ≥4,5:1 (teks) dan ≥3:1 (ikon) diuji dari token.

## 6. Rencana implementasi M6 dan cara memverifikasi tanpa perangkat

| Langkah | Isi | Bukti |
|---|---|---|
| 6a | Dependensi Compose/Material 3/activity-compose (versi dari metadata Maven), tema + token | tes JVM kontras per pasangan warna; `assembleRelease` + ukuran |
| 6b | `RemoteUiState` (JVM): kemampuan → status kontrol + alasan, dari `RemoteController`/health driver | tes JVM tabel §4 per kombinasi saluran |
| 6c | Tambah `RemoteKey` (Rewind, FastForward, Guide, Input, Info) + peta V2/IR | tes peta kunci |
| 6d | `KeyboardSheetModel` (JVM) + UI | tes: Peek→Hidden lewat handle, seret dari touchpad tidak menggeser, putaran ketukan |
| 6e | Layar Remote + D-pad + panel | tes Compose Robolectric: semantik, ukuran ≥48 dp, state terputus |
| 6f | Onboarding, penemuan, keypad hex, pairing | tes ViewModel (kode salah/benar/batal), tes semantik |
| 6g | Kesehatan, Pengaturan, Tentang, string ID+EN, pseudo-locale | lint tanpa string keras; tes rotasi/tema/locale (S-17) |
| 6h | Lembar uji perangkat S-16/S-17 | **PENDING-DEVICE**: TalkBack, Accessibility Scanner, haptik, latensi |

Perubahan non-UI yang diperlukan: `ConnectionService` (aksi notifikasi opsional), pembaca pengaturan (SharedPreferences, tanpa dependensi baru), penanganan tombol volume fisik, `HealthChecks`.

## 7. Keputusan

**Diputuskan pemilik:** (1) **tanpa kata ganti** pada teks UI; kalimat pendek: apa yang terjadi + apa yang dilakukan.

**Default yang saya pakai karena belum dijawab (mudah diubah; beri tahu bila ingin lain):**
2. Power: tap langsung kirim; tombol dipisah visual dari D-pad, jarak ≥8 dp, di luar zona jempol utama.
3. Volume fisik ponsel → TV: aktif hanya saat layar Remote terlihat; sakelar di Pengaturan.
4. M6: irisan inti dulu (Remote, Keyboard, Onboarding/Pairing); sisanya iteratif.
5. Aksi di notifikasi (Vol±/Play): tampil (sesuai FR-QS-001); sakelar untuk menyembunyikan; "Putuskan" selalu ada.

Pertanyaan asli (untuk arsip):

1. ~~**Nada bahasa**~~ → tanpa kata ganti: "Anda" (netral, formal) atau "kamu" (santai)? Atau hindari kata ganti bila bisa.
2. **Tombol Power**: tap langsung kirim (cepat) atau tahan 0,5 detik / konfirmasi (aman dari salah tekan)?
3. **Volume fisik ponsel → TV** saat layar Remote terbuka: aktif default atau mati default?
4. **Cakupan M6 pertama**: (a) irisan inti dulu (Remote + Keyboard + Onboarding/Pairing), sisanya iteratif; atau (b) semua 9 layar sekaligus.
5. **Aksi tombol di notifikasi**: tampil default atau mati default (pola BT Remote)?

## 8. Sumber

- Riset pemilik: `Riset_UI_UX_Aplikasi_Remote_TV_dan_Usulan_Menu_Byremote_TV.md` (sumber primernya tercantum di sana).
- Android Developers, perubahan perilaku Android 16: <https://developer.android.com/about/versions/16/behavior-changes-16>
- Android Developers Blog, rilis Android 16: <https://android-developers.googleblog.com/2025/06/android-16-is-here.html>
- Android Central, remote Android TV di Google Home: <https://www.androidcentral.com/google-tv-android-remote-google-home-app> · 9to5Google, pointer remote 2026: <https://9to5google.com/2026/05/19/google-tv-pointer-remote-updates/>
- StatCounter Indonesia (Android): <https://gs.statcounter.com/android-version-market-share/mobile-tablet/indonesia>
- Compose `HapticFeedbackType`: <https://developer.android.com/reference/kotlin/androidx/compose/ui/hapticfeedback/HapticFeedbackType> · `HapticFeedbackConstants`: <https://developer.android.com/reference/android/view/HapticFeedbackConstants>
- Compose testing v2 (`ComposeUiTestConfig`): <https://developer.android.com/develop/ui/compose/testing/migrate-v2> · Robolectric `AccessibilityChecks`: <https://robolectric.org/javadoc/4.3/org/robolectric/annotation/AccessibilityChecks.html>
- Compose bottom sheets: <https://developer.android.com/develop/ui/compose/components/bottom-sheets>
- UX writing Indonesia: Codelab Material (ID): <https://codelabs.developers.google.com/codelabs/material-communication-guidance?hl=id> · artikel UX writer: <https://uxdesign.cc/the-importance-of-copywriting-in-ux-design-a-ux-writer-story-fe6afe91405d>
- IR blaster 2026 (sumber ritel, indikatif): <https://smartprix.com/mobiles/with-ir_blaster> · <https://gadgetspecs.my/best-phones-with-ir-blaster-for-remote-control-di-malaysia-2025/>

Batas riset ini: halaman pencarian sebagian ringkasan mesin pencari, bukan dibuka penuh; pangsa IR Indonesia, kondisi Google Home 2026, API haptik per level, dan perilaku ATF di Robolectric **belum terverifikasi**.
