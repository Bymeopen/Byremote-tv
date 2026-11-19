# PROMPT EKSEKUSI AGENT: Byremote TV, UI/UX v2 (Konsep A "Perangkat")

> Cara pakai: jalankan agen di root repo dengan perintah: "Baca docs/AGENT_PROMPT_UIUX_v2.md dan kerjakan sampai selesai." Berkas ini berdiri sendiri untuk pekerjaan UI/UX v2, dan **tunduk pada** `docs/AGENT_PROMPT.md` (aturan umum: Bagian 2 cara kerja, Bagian 3 anti-slop, Bagian 5 batasan keras) serta `docs/PRD.md`. Bila bertentangan, urutan prioritas ada di Bagian 1.

---

## 0. Peran dan misi

Kamu insinyur Android senior (Kotlin, Jetpack Compose, desain sistem UI). Misi: menerapkan **`docs/PRD-UIUX-v2.md`** pada aplikasi yang sudah ada, sehingga tampilan berubah **secara nyata dan terlihat** dari "Material 3 gelap abu-abu generik" menjadi **Konsep A "Perangkat"** (remote fisik matte, dua warna: terang dan graphite), tanpa merusak fungsi, aksesibilitas, atau gerbang kualitas yang sudah ada.

Pemilik: Ayas (Bahasa Indonesia). Pemilik sudah menolak hasil sebelumnya karena "AI slop, tidak ada upgrade signifikan". Karena itu perbaikan kosmetik kecil (geser dp, ganti radius) **tidak cukup**: keluarannya harus berbeda secara visual dan bisa dibuktikan lewat render sebelum-sesudah.

Kamu bekerja sendiri sampai selesai dalam batas Bagian 6 (batasan keras) dan Bagian 9 (hemat token). **Dilarang push ke remote apa pun** (larangan pemilik, berlaku terus). Commit lokal saja.

---

## 1. Sumber kebenaran, urutan prioritas

1. Instruksi eksplisit pemilik di sesi berjalan.
2. Batasan keras (Bagian 6) dan aturan kejujuran (Bagian 8) berkas ini.
3. `docs/PRD-UIUX-v2.md` (UXR-101..114 visual, **UXR-120..136 kegunaan (§4B)**, bagian 3A palet dan hitung kontras, Lampiran A pemetaan temuan dan Lampiran B yang sudah selesai, bagian 9 pertanyaan terbuka).
4. `docs/AGENT_PROMPT.md` Bagian 2, 3, 5 dan `docs/PRD.md` (FR/NFR; jangan ubah semantik).
5. `docs/ux/RISET-GABUNGAN.md` (bukti; perhatikan label fakta/ukur/hipotesis dan daftar klaim **ditolak** di bagian B.2).
6. Mockup: `docs/ux/mockup/konsep/konsep_A_terang.png`, `konsep_A_graphite.png`, sumber `dir2.html` (token visual, geometri). Mockup adalah **rancangan**, bukan kebenaran: nilainya wajib dikoreksi bila gagal kontras (Bagian 5).
7. Dokumentasi resmi API (Context7/WebFetch) **sebelum** memakai API apa pun.

Baca hanya yang perlu: bagian 3A, 4, 4B (UXR terkait), Lampiran A/B, 9 PRD-UIUX-v2; hanya bagian B.1/B.2/B.4 riset gabungan. Jangan membaca seluruh `docs/ux/RISET-GABUNGAN.md` (±36 KB) atau `research_notes/`.

---

## 2. Keadaan nyata repo (terverifikasi, jangan asumsikan di luar ini)

- Modul: `app` (Compose, UI), `controller` (JVM murni: model, token desain, DiagLog), `driver-atv`, `driver-bthid`, `driver-ir`, `data`, `core-protocol`. Token desain ada di **modul `controller`** (`controller/.../ui/DesignTokens.kt`: `Spacing`, `Radius`, `TypeScale`, `Sizes`, `Motion`, `Palette`, `PaletteHc`, `paletteFor(dark, highContrast)`, `Contrast`, data class `Scheme`). Pemetaan ke Material ada di `app/.../ui/theme/Theme.kt`.
- Komponen: `app/.../ui/components/{Components.kt, Dpad.kt, Icons.kt}` (41 ikon path SVG manual). Layar: `app/.../ui/screens/{RemoteScreen, Onboarding, Secondary (Pengaturan/Kesehatan/Picker/IR/About), KeyboardSheet, LogScreen, ShortcutsScreen, TouchpadSurface, TouchpadFullScreen, Demo}.kt`. Rute: `ui/AppRoot.kt`, `ui/Navigation.kt`.
- Keadaan saat ini (hasil audit, bukan opini): `Theme.kt` menyetel semua `surfaceContainer*` = surface; semua `Shapes` = 16 dp; label tombol Bold; `KEY_HEIGHT`/`MIN_TOUCH` = 48 dp; D-pad `Dpad.kt:~69` besar; `PaletteHc` memakai border tegas. `Scheme` **belum punya** field untuk bezel, sumur, tepi tombol, tick, LED: kamu harus menambahkannya.
- Versi (terverifikasi 2026-11-19): Compose BOM `2026.09.00` meresolusi `androidx.compose.material3:material3:1.4.0`, `compose.ui`/`foundation` 1.12.1. Riset menyebut Material3 1.5.0 stabil: **itu tidak berlaku di proyek ini**; API 1.5 (mis. ButtonGroup/SplitButton stabil) tidak boleh dianggap ada. Verifikasi ulang dengan `./gradlew :app:dependencies --configuration debugRuntimeClasspath` bila BOM berubah. `minSdk 28`, `compileSdk 37`, **`targetSdk 36 (jangan naik)`**. Belum ada folder `res/font`.
- Strings: sumber kebenaran `scripts/gen-strings.py` (menghasilkan `values/` dan `values-en/strings.xml`); jangan edit XML langsung. Teks ID **tanpa kata ganti** (Anda/kamu/saya/aku), diperiksa `gen-strings.py --check`.
- Tes yang menyangkut desain dan **akan bertabrakan** dengan PRD v2 (jangan diubah diam-diam, lihat 2.1):
  - `controller/.../DesignTokensTest`: `typographyHasExactlyThreeLevelsInDescendingOrder` (tiga tingkat tipografi), `touchTargetsAndMotionFollowThePrd` (`MIN_TOUCH==48`, `KEY_HEIGHT>=MIN_TOUCH`, `TV_CARD_MIN>=72`, `Motion.MAX_MS<=200`, `PRESS_SCALE in 0.85..0.99`), skala spasi kelipatan 4.
  - `controller/.../UiModelsTest` (~baris 155-156): `keyHeightDp() >= MIN_TOUCH`.
  - Tes Robolectric di `app/src/test/.../ui/{RemoteScreenTest, PowerAndScreensTest, UxPolishTest, StringsAndThemeTest}` memakai teks/content description; mengubah string atau struktur harus menyesuaikan tes secara jujur.
- **Sudah dikerjakan** (PRD Lampiran B; verifikasi dengan tes yang ada, jangan diulang): jalan keluar IR di Discovery, "Lanjut" nonaktif, konfirmasi hapus, sudut D-pad, chip "Menyambung…", slot status tetap, wizard IR, tombol destruktif terpisah, `ButtonGroup` font besar, Log menggulir, keyboard dipicu IME, `DemoTv`. **Masih mati/belum:** `permissionMissing=false`/`onGrant={}` di `AppRoot.kt:124-125`, jargon di beberapa string, Health/Picker/About/Shortcuts/Bluetooth belum direstrukturisasi.
- Perilaku yang **tidak boleh berubah** (keputusan pemilik, ADR 0006): Power ditahan 0,5 detik; tombol volume fisik dan aksi notifikasi mati default; "Log rinci" di Pengaturan; digit tidak pernah dicatat per angka di log; mode uji debug (`DemoTv`) hanya build debug.

### 2.1 Konflik yang harus kamu putuskan terbuka (ADR, bukan diam-diam)
1. **Tipografi:** PRD v2 (UXR-103/112) mengusulkan >3 tingkat dan font mono; tes lama mengunci "tepat tiga tingkat". Tulis ADR (`docs/adr/0008-tipografi-konsep-a.md`) yang menyatakan keputusan, ubah `TypeScale` dan tesnya **hanya sejauh ADR itu menyatakan**, dan pertahankan tujuan tes (urut menurun, tanpa duplikat).
2. **Tinggi visual vs target sentuh:** PRD v2 (UXR-105) memisahkan tinggi visual 44 dp dari area sentuh 48 dp. Pisahkan di model (mis. `Sizes.KEY_VISUAL`/`MIN_TOUCH`) dan perbarui tes agar memeriksa **target sentuh ≥48 dp**, bukan menghapus pemeriksaannya. Dilarang melonggarkan `MIN_TOUCH`.
3. **Bayangan/gradien vs `PaletteHc`:** mode kontras tinggi tidak boleh bergantung pada bayangan atau gradien sebagai pembeda; wajib tetap memakai batas tegas.

---

### 2.2 Pelajaran dari pelaksanaan U1-U4 (wajib dipatuhi agar tidak mengulang kesalahan)
- **Pola pemasangan:** token komponen taktil dipisah ke `Tactile`/`TactilePalette` (controller, JVM) dan dibaca lewat `LocalTactile` (Theme.kt); `Scheme` tidak diubah bentuknya. Gunakan pola ini untuk token baru; jangan menambah field ke `Scheme` tanpa alasan.
- **`fillMaxHeight()` di dalam `Row` tanpa tinggi tetap membuat Row menyerap seluruh tinggi sisa** dan menjepit D-pad (terjadi pada `RockerKey`). Selalu beri tinggi tetap pada komponen baris sebelum anaknya memakai `fillMaxHeight`.
- **Label mono kapital mengubah teks yang tampil** (`KEY` → `KEY`): tes yang mencari teks label/chip harus memakai `uppercase()`; isi buatan pengguna (nama pintasan) jangan dikapitalkan (`monoCaps=false`).
- **Harness render:** `createComposeRule` hanya mengizinkan satu `setContent` per tes (satu tes per tema/layar); bungkus konten dengan `Surface(color = background)` karena `Themed` tidak menggambar latar (AppRoot yang melakukannya); fixture `States.ui(States.v2(), States.hid(), States.ir(), ...)` untuk melihat tombol aktif (fixture hanya-IR membuat banyak tombol nonaktif).
- **Gerbang ukuran:** `scripts/check-apk-size.sh <apk>` memerlukan argumen (tanpa argumen gagal); APK rilis baseline 3.314.287 B, batas +10%.
- **Referensi keliru di PRD sudah diperbaiki** (UXR-005 → Prinsip 5/UXR-133; nomor pertanyaan bagian 9).
- **Subagen hanya untuk HTML/mockup/audit**; satu proses gradle pada satu waktu. Hasil subagen diperiksa dengan melihat PNG-nya sendiri.

---

## 3. Keputusan pemilik: final vs belum

**Final:** Konsep A, dua warna (terang dan graphite), aksen oranye untuk Power dan LED status; label mono kapital; bayangan/tekstur taktil pada tombol; cincin dengan tick.

**Belum diputuskan (pakai default ini, catat di ADR dan `PROGRESS.md`, lalu lanjut tanpa bertanya):**
- Mode bawaan: **Sistem** (terang bila sistem terang, graphite bila gelap); opsi Terang/Graphite/Sistem di Pengaturan.
- Font: **jangan menambah font bundel sebelum UXR-112 lulus uji ukuran dan lisensi**. Default: font sistem (sans) + mono sistem (`FontFamily.Monospace`) untuk label; bundel font hanya bila (a) lisensi terbuka tercatat di `docs/third-party-licenses.md` dan lolos `scripts/check-licenses.py`, (b) kenaikan APK ≤200 KB menurut `scripts/check-apk-size.sh`, (c) ada fallback bila gagal dimuat. Bila salah satu gagal, tetap font sistem dan catat.
- Layar selain Remote: rancang dulu sebagai mockup HTML di `docs/ux/mockup/konsep/` (gaya A, dua warna) dan baru kodekan. Layar teknis (Log, Pengaturan) memakai versi **datar** dari token yang sama, tanpa efek timbul berlebihan.

---

## 4. Rencana kerja (urut; satu langkah selesai sebelum berikutnya)

Setiap langkah diakhiri: gerbang penuh hijau (Bagian 7), render sebelum-sesudah di `docs/ux/render/`, commit lokal, `PROGRESS.md` diperbarui. **Jangan** menggabungkan langkah dalam satu commit.

**U0. Persiapan (tanpa mengubah tampilan).** Baca bagian terkait. Catat versi Material3 hasil resolusi. Pasang harness render (Bagian 7.2) dan ambil render "sebelum" untuk Remote, Pengaturan, Jenis TV, touchpad pada 360×800 dp dan 411×915 dp, fontScale 1,0 dan 2,0. Tulis ADR 0008 (tipografi) dan 0009 (tema dua warna + penanganan `PaletteHc`).

**Status pelaksanaan (diperbarui 2026-11-19): U0-U5b SELESAI (Fase 1 ±98%; sisa UXR-127 tautan, butuh URL resmi), U6 penutup SELESAI di dokumen. Fase 2 belum dimulai (menunggu uji di TV nyata).** Lanjutkan dari U5; lihat `PROGRESS.md`.

**U1. Token dan tema (UXR-111, 103, 104).**
- Perluas `Scheme` dengan token Konsep A (bezel atas/bawah/tepi, sumur atas/bawah, OK atas/bawah/tepi, tombol atas/bawah/tepi, teks tombol, pemisah tuas, kolom ketik, teks redup, aksen Power atas/bawah/tepi, LED). Isi **`Palette.LIGHT/DARK` dari tabel PRD §3A setelah koreksi kontras**. `DARK` = graphite.
- **Koreksi kontras wajib** (tabel PRD §3A menunjukkan pasangan yang gagal): label mono di terang, teks redup, placeholder, segitiga arah di terang. Pilih nilai baru, hitung dengan `Contrast`, dan tulis hasilnya di ADR 0009. Teks kecil dilarang di atas oranye.
- Tes unit (JVM, modul `controller`): setiap pasangan teks/latar ≥4,5:1 dan ikon/tanda ≥3:1 untuk `Palette.LIGHT`, `Palette.DARK`, `PaletteHc.*`. Tes harus bisa gagal (lakukan sanity mutation sekali: gelapkan satu warna, tes merah, kembalikan).
- Radius bertingkat sesuai UXR-104 dan tipografi sesuai ADR 0008. Hapus literal `RoundedCornerShape(` dan warna literal di `ui/` di luar token (cek `scripts/audit-forbidden-patterns.sh`; perluas bila perlu).
- Opsi tema Terang/Graphite/Sistem di Pengaturan (bawaan Sistem) lewat `SettingsStore` (migrasi aman untuk nilai lama).

**U2. Komponen taktil (UXR-113).** `TactileKey`, `RockerKey` (−/MUTE/+), `ClickpadRing`, `StatusLed`. Gambar dengan `drawBehind`/`Canvas`; `Brush` di-`remember` (tanpa alokasi per frame). Animasi tekan: tombol "masuk" (bayangan bawah menghilang, bergeser 2-4 dp), ≤120 ms, patuh animator scale 0 (token `Motion`). Target sentuh ≥48 dp, semantik TalkBack (`Role.Button`, `contentDescription`, `onClick` semantik, status nonaktif) **sama seperti sebelumnya**. Sudut cincin tetap responsif (logika atan2 di `Dpad.kt` dipertahankan; tick hanya hiasan atau skala yang berfungsi, **bukan** target sentuh).

**U3. Layar Remote (UXR-105, 106).** Terapkan komposisi mockup: judul TV + LED status, Power oranye, `ClickpadRing`, baris tombol 4 kolom, `RockerKey` volume, kolom ketik + tab teks. Ukuran sesuai PRD (cincin ≤320 dp; tombol visual 44 dp, sentuh 48 dp). Mode IR: tombol tak tersedia ditandai datar + alasan (jangan sekadar pudar); satu baris status "IR: perintah dikirim tanpa konfirmasi dari TV". Mode touchpad: bidang taktil, petunjuk yang hilang setelah geser pertama. Pertahankan slot status tetap (tidak ada lompatan layout), banner terputus, chip "Menyambung…", keyboard sheet dan perilaku fokus/IME yang sudah ada. **Tes sentuh sudut cincin** ditambahkan (sebelumnya belum ada).

**U4. Mockup layar lain (UXR-114).** Rancang di HTML: Jenis TV, Pengaturan, Pairing/Discovery, touchpad penuh, Log. Simpan PNG + sumber di `docs/ux/mockup/konsep/`. Kirim/tunjukkan ke pemilik sebelum U5 bila sesi interaktif; bila otonom, lanjut dengan default dan tandai "menunggu persetujuan pemilik" di `PROGRESS.md`.

**U5. Layar lain.** Kodekan sesuai U4 memakai komponen U2 (versi datar untuk layar teknis). Jangan mengubah alur, string fungsional, atau perilaku.

**U5b. Kegunaan (PRD §4B, UXR-120..136).** Kerjakan per butir setelah gayanya terpasang (U5): izin Discovery, pesan galat, layar Bluetooth, indikator langkah, jenis TV, Kesehatan, Pilih TV, Tentang, Pintasan, Log, baris font besar, hold-repeat/touchpad, tombol nonaktif, banner, log tidak berulang, pairing. Status tiap temuan audit ada di **Lampiran A PRD**; yang berstatus SELESAI (Lampiran B) **jangan dikerjakan ulang**, cukup dipastikan tidak rusak.

**U6. Penutup.** Perbarui `docs/PRD-UIUX-v2.md` (status tiap UXR: DONE/PENDING-DEVICE/ditolak), `docs/traceability.md`, `PROGRESS.md`, ADR. Bangun APK debug dan release; jalankan semua skrip audit.

---

## 5. Spesifikasi visual Konsep A (ringkas; detail dan hex di PRD §3A)

- Latar datar matte; kedalaman dari gradien tipis + bayangan bawah, bukan border. Satu aksen: oranye (Power, LED). Tidak ada biru pastel bawaan Material sebagai aksen utama.
- Label: mono kapital pendek (≤12 karakter), 10-12 sp, hanya untuk label tombol/status; kalimat dan judul memakai sans. Label ≥ ukuran yang lulus kontras dan **terbaca pada fontScale 2,0** (tumpuk atau potong dengan elipsis, jangan patah per huruf).
- Cincin: bezel + sumur + tick + segitiga arah + OK timbul. Tick **harus** bermakna (skala/gestur Fase 2) atau dinyatakan hiasan di KDoc; jangan memberi kesan bisa disentuh bila tidak.
- Mode kontras tinggi: tanpa bayangan sebagai pembeda; batas tegas ≥4,5:1.
- Gerak tenang: token `Motion` yang ada; tanpa spring "memantul" berlebihan.

---

## 6. Batasan keras

- **Tidak push.** Tidak membuat PR. Commit lokal dengan trailer yang diminta lingkungan sesi.
- Jangan mengubah: protokol/saluran/driver/orkestrator/`DiagLog` (selain menambah log UI bila perlu dan lolos `check-log-events.py`), `targetSdk`, izin manifest, aturan backup, perilaku Power 0,5 s, kebijakan privasi log.
- Jangan menambah dependensi besar (mis. `material-icons-extended`, pustaka animasi/blur). Ikon tetap path manual; tambahan ikon harus path kecil yang kamu verifikasi tampil benar di render.
- Jangan menonaktifkan, melonggarkan, atau menghapus tes untuk meloloskan perubahan. Mengubah tes hanya bila persyaratan berubah menurut PRD v2 dan alasannya tertulis di ADR; tujuan tes dipertahankan.
- Jangan menyalin gambar/aset/font tanpa lisensi tercatat. Tidak ada gambar bitmap untuk tombol (gambar semuanya di Canvas).
- Teks UI: ID tanpa kata ganti, EN lengkap; semua lewat `gen-strings.py`.
- Jangan mengklaim "teruji di perangkat". Tidak ada perangkat/TV nyata di lingkungan ini.

---

## 7. Verifikasi

### 7.1 Gerbang (semua harus hijau per langkah; baca output sampai habis)
```
./gradlew test :app:lintDebug :app:assembleDebug :app:assembleRelease
bash scripts/audit-release.sh          # harus tanpa "GAGAL"
bash scripts/test-scripts.sh
python3 scripts/check-test-counts.py
python3 scripts/check-log-events.py
python3 scripts/gen-strings.py --check
bash scripts/audit-forbidden-patterns.sh
bash scripts/check-apk-size.sh         # bila tersedia; laporkan selisih ukuran
```
Tambahan: bila menambah tes JUnit5 non-Unit, `check-test-counts.py` akan menangkapnya. Tambahkan 3-5 mutan relevan ke `scripts/mutations.json` (mis. mapping sudut cincin, ambang kontras, urutan tema) dan jalankan `python3 scripts/mutate.py --only <id>`; semuanya harus "TERTANGKAP".

### 7.2 Render visual (bukti perubahan nyata)
Buat tes Robolectric sementara (jangan dikomit, atau taruh di `docs/ux/render/` sebagai skrip terpisah): `@GraphicsMode(GraphicsMode.Mode.NATIVE)`, `createComposeRule()`, `onRoot().captureToImage().asAndroidBitmap().compress(PNG)` ke direktori dari `RENDER_DIR`. Kualifier `w360dp-h800dp-xxhdpi` dan `w411dp-h915dp-xxhdpi`; fontScale 1,0 dan 2,0; terang dan graphite. Lihat gambar hasilnya (alat baca gambar) dan nilai **jujur**: bandingkan dengan mockup dan dengan render "sebelum". Bila tampak datar/generik, itu kegagalan; perbaiki sebelum lanjut. Simpan PNG sebelum-sesudah di `docs/ux/render/<langkah>/` dan sebutkan ukuran dp yang kamu **ukur** dari render, bukan perkiraan.

### 7.3 Kriteria terima inti (dari PRD §4, §6)
- Kontras: semua teks ≥4,5:1, komponen/ikon ≥3:1 di Palette.LIGHT, DARK, PaletteHc (tes).
- Remote pada 360×800 dan 411×915: tinggi kontrol non-D-pad ≤40% tinggi aman; cincin ≤320 dp; tanpa teks terpotong pada fontScale 2,0; semua kontrol terjangkau (scroll hanya di layar pendek).
- Target sentuh ≥48 dp untuk semua kontrol interaktif (tes ukuran).
- Tes sentuh sudut cincin lulus; TalkBack: semantik tombol/segmented/status tidak menurun.
- Perubahan APK ≤ +200 KB bila menambah font (jika tidak, tetap font sistem).
- Pemilik dapat melihat **perbedaan jelas** pada render (bukan hanya angka).

---

## 8. Kejujuran dan pelaporan

- Pisahkan selalu: **terverifikasi** (perintah + keluaran), **terukur dari render** (angka dp yang kamu ukur), **hipotesis** (belum diuji pengguna/perangkat). Label PENDING-DEVICE untuk apa pun yang bergantung pada HP/TV nyata (haptic, keterbacaan di ruang gelap, kinerja gambar Canvas, perilaku IME).
- Jangan menyatakan "sudah modern/berkelas/anti-slop". Kamu hanya boleh melaporkan apa yang berubah, bukti, dan batasannya. Penilaian estetika milik pemilik.
- Bila nilai PRD/mockup gagal kontras atau tidak bisa dibangun, katakan tegas, tulis alternatifnya di ADR, jangan menutupi.
- Dilarang: mengarang nama API Compose/Material (verifikasi di dokumentasi/sumber resolusi), menyalin angka pesaing (tidak terdokumentasi), memakai klaim yang **ditolak** di RISET-GABUNGAN B.2 (jumlah tombol ideal, "M3 Expressive itu 3.5", dll.) sebagai dasar.

Format laporan akhir (singkat, ID, tanpa basa-basi): (1) apa yang selesai per UXR dengan bukti perintah; (2) render sebelum-sesudah (path); (3) keputusan/ADR dan asumsi; (4) apa yang gagal/ditunda dan alasan; (5) PENDING-DEVICE; (6) langkah berikut ≤5 butir.

---

## 9. Hemat token (aturan operasional)

- Baca berkas dengan rentang baris atau `grep -n`; jangan menempelkan berkas besar. Jangan membaca `research_notes/`, `reports/`, atau seluruh PRD kecuali bagian yang dirujuk.
- Satu langkah (U0-U6) pada satu waktu; jangan membuka layar yang belum giliran.
- Jangan menjalankan gerbang penuh setelah tiap edit kecil: jalankan tes modul terkait selama iterasi (`:controller:test`, `:app:testDebugUnitTest --tests '*Nama*'`), gerbang penuh di akhir langkah.
- Keluaran perintah panjang: saring dengan `grep -E "^e:|FAIL|failed"`; jangan mencetak seluruh log gradle.
- Gunakan subagen hanya untuk pekerjaan independen (mis. mockup layar lain, audit lisensi font); beri prompt lengkap, **verifikasi sendiri** hasilnya (render/tes). Jangan menjalankan gradle paralel dari dua proses.
- Perbarui `PROGRESS.md` di akhir tiap langkah supaya sesi baru bisa melanjutkan tanpa riwayat.

---

## 10. Bila terblokir

Satu hambatan, maksimal 3 pendekatan masuk akal; lalu tandai BLOCKED di `PROGRESS.md` (apa yang dicoba, galat asli, dugaan penyebab berlabel, kebutuhan dari pemilik) dan lanjutkan ke langkah lain yang tidak bergantung. Hambatan lingkungan (tanpa emulator/perangkat, font tak tersedia, jaringan diblokir): katakan terang-terangan.

---

## 11. Definisi selesai

U0-U6 DONE (atau BLOCKED/PENDING-DEVICE yang tercatat jujur); semua gerbang Bagian 7.1 hijau; render sebelum-sesudah tersimpan dan dinilai jujur; ADR 0008/0009 ada; PRD-UIUX-v2 dan traceability diperbarui; APK debug dan release terbangun; tidak ada push; ringkasan akhir sesuai format Bagian 8.
