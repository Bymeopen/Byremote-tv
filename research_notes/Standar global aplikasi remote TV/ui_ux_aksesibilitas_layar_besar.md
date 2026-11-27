# UI/UX dan aksesibilitas global untuk aplikasi Android (Material 3, WCAG 2.2, layar besar) - diterapkan ke Byremote TV

Tanggal acuan: 27 November 2026. Label: [V] = diverifikasi dengan membaca sumber primer pada sesi ini; [K] = pengetahuan umum/ingatan, belum diverifikasi sesi ini; [TV] = perlu diverifikasi sebelum dipakai sebagai klaim. Hanya butir berlabel [V] yang disertai sumber hasil fetch.

## 1. Persyaratan/rekomendasi layar besar Android terbaru (SDK 36/37) dan jalur ke kualitas Tier-3

### Takeaway
Untuk app yang menargetkan SDK 36, batasan orientasi/resizability/aspect ratio diabaikan pada layar sw>=600dp (opt-out sementara masih ada), dan untuk SDK 37 opt-out itu dihapus; edge-to-edge tidak bisa di-opt-out di SDK 36 dan predictive back sistem aktif default di SDK 36. Penamaan tier sekarang "Adaptive app quality": Tier 3 = Adaptive ready (baseline), Tier 2 = Adaptive optimized, Tier 1 = Adaptive differentiated (urutan terbalik dari istilah lama "Tier 1-3 / Large screen differentiated").

### Cited Findings
- [V] Android 16 (targetSdk 36): orientation, resizability, dan aspect ratio restrictions tidak berlaku di display smallest width >= 600dp; app mengisi seluruh jendela, tanpa pillarbox. Atribut/API yang diabaikan: screenOrientation, resizeableActivity, minAspectRatio, maxAspectRatio, setRequestedOrientation()/getRequestedOrientation() (nilai portrait/landscape dan variannya). Pengecualian: game (android:appCategory), pengguna memilih perilaku default app di setelan rasio aspek, layar < sw600dp. — [Behavior changes: Android 16](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Opt-out sementara via `android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY` (per activity atau per application); tidak berlaku saat targetSdk 37. Uji lewat compat flag `UNIVERSAL_RESIZABLE_BY_DEFAULT`. Rotasi memicu lebih banyak activity re-creation sehingga state harus dipertahankan. — [Behavior changes: Android 16](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Android 17 (targetSdk 37): opt-out di atas "no longer available"; pembatasan orientasi/resizability/aspect ratio diabaikan di >= sw600dp. — [Behavior changes: Android 17](https://developer.android.com/about/versions/17/behavior-changes-17)
- [V] Edge-to-edge: Android 15 memaksanya untuk targetSdk 35 (opt-out `windowOptOutEdgeToEdgeEnforcement` masih ada); untuk targetSdk 36 atribut itu deprecated dan dinonaktifkan di Android 16 (di Android 15 tetap berfungsi). — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Predictive back: untuk targetSdk 36 di Android 16+, animasi sistem (back-to-home, cross-task, cross-activity) aktif default; `onBackPressed` tidak dipanggil dan `KEYCODE_BACK` tidak dikirim; opt-out sementara `android:enableOnBackInvokedCallback="false"`. Di Compose gunakan `BackHandler`/`PredictiveBackHandler` (activity-compose >= 1.8.0); callback dengan PRIORITY_DEFAULT/OVERLAY mematikan animasi prediktif sehingga hanya dipasang saat benar-benar ada state yang perlu dicegat (mis. dialog konfirmasi); Android 16+ menyediakan `PRIORITY_SYSTEM_NAVIGATION_OBSERVER` untuk logging tanpa mengonsumsi event. — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16); [Predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- [V] Android 16 elegantTextHeight deprecated/diabaikan (relevan untuk aksara kompleks; bukan Latin/Indonesia). — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Local network permission: opt-in di Android 16; Android 17 memperkenalkan runtime permission `ACCESS_LOCAL_NETWORK` (grup NEARBY_DEVICES) yang wajib untuk app targetSdk 37; alternatif: device picker sistem. Sangat relevan untuk remote TV (komunikasi LAN) walau di luar lingkup UI. — [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17); [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Panduan mutu "Adaptive app quality": Tier 3 (basic, Adaptive ready) = app mengisi layar/jendela penuh, tidak letterbox/compat mode, menangani perubahan konfigurasi dan mempertahankan state (scroll, teks, playback), kombinasi perubahan konfigurasi, fungsional di multi-window + multi-resume, dukungan dasar keyboard eksternal (beralih fisik/virtual tanpa relaunch), mouse/trackpad (klik, pilih, scroll), stylus dasar. Tier 2 (better, Adaptive optimized) = optimasi layout semua ukuran + dukungan input eksternal lebih baik. Tier 1 (best, Adaptive differentiated) = pengalaman khusus perangkat, multitasking, postur foldable, drag-and-drop, stylus. Tier 3 adalah baseline di Google Play; Tier 2 dan Tier 1 untuk promosi/badge. — [Adaptive app quality](https://developer.android.com/docs/quality-guidelines/large-screen-app-quality); [Tier 3](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-3)
- [V] ID panduan Tier 3: Config_Changes, Config_Combinations, Multi-Window_Functionality, Multi-Resume, Camera_Preview, Media_Projection, Keyboard_Input, Mouse_Trackpad_Basic, Stylus_Basic, Stylus_Text_Input. Panduan lama (large screen app quality, 2026-01-21) diganti; ada arsip dan "ID map". — [Tier 3](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-3); [Overview](https://developer.android.com/docs/quality-guidelines/large-screen-app-quality)
- [V] Perangkat/emulator uji yang disarankan: Googlebook 160ppi, foldable 1:1 (802x802dp), foldable 4:3 (1024x768dp), tablet 8" (1024x640dp), tablet 10.5" (1280x800dp), Chromebook 13" (1600x900dp); emulator Foldable 1:1, Foldable 4:3, Pixel Fold, Medium Tablet, Desktop (Preview, butuh Studio Canary); plus resizable emulator. Disarankan screenshot Play untuk 1:1 dan 4:3. — [Overview](https://developer.android.com/docs/quality-guidelines/large-screen-app-quality)
- [V] WindowSizeClass: lebar compact <600dp, medium 600-<840, expanded 840-<1200, large 1200-<1600, extra-large >=1600; tinggi compact <480, medium 480-<900, expanded >=900. Dihitung dengan `currentWindowAdaptiveInfo()` (library androidx.compose.material3.adaptive); parameter `supportLargeAndXLargeWidth = true` untuk breakpoint large/XL. Jangan logika "isTablet"; kelas bisa berubah saat app berjalan; untuk HP landscape lebar medium tapi tinggi compact sehingga dua panel tidak praktis. — [Use window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes)

### Inferences
- Pendekatan Byremote TV yang memakai LocalConfiguration (lebar/tinggi dp) kemungkinan lolos fungsional tetapi bukan jalur yang direkomendasikan; migrasi ke `currentWindowAdaptiveInfo()` menambah akurasi di multi-window/desktop windowing/foldable (LocalConfiguration bisa tidak mencerminkan jendela aktual pada multi-window pada beberapa kondisi [TV]). Kriteria dua-panel sebaiknya memakai lebar DAN tinggi (HP landscape: tinggi compact).
- Jika manifest Byremote TV memakai screenOrientation=portrait: di sw>=600dp dengan targetSdk 36 hal ini diabaikan, jadi UI HARUS aman di landscape/ukuran bebas; di targetSdk 37 opt-out hilang. Jalur Tier-3: hapus kunci orientasi, `resizeableActivity` tidak "false", state aman di recreate (rememberSaveable/ViewModel), uji resizable emulator, dukungan keyboard (Tab/Enter/panah, ini juga selaras dengan fungsi remote) dan mouse/trackpad (klik semua kontrol; hover/pointer pada D-pad cincin).
- Kontrol "tekan-tahan ulang" dan D-pad cincin harus dites dengan mouse (klik-tahan) dan stylus, karena Tier 3 menguji klik dan scroll dasar.

### Gaps
- Tanggal rilis stabil Android 17 dan kapan Google Play mewajibkan targetSdk 37 tidak diverifikasi sesi ini [TV]. Halaman rinci "ff-restrictions-ignored" Android 17 tidak dibuka. Isi Tier 2/Tier 1 rinci tidak dibaca (hanya ringkasan dari halaman induk).
- Persyaratan Play untuk app "large screen differentiated" lama vs istilah baru: hanya penamaan baru terverifikasi; pemetaan eksak ke program lama dilihat dari "ID map" (tidak dibuka).

## 2. Kriteria WCAG 2.2 AA yang berpotensi gagal pada UI remote berbasis kontrol kustom

### Takeaway
WCAG 2.2 adalah standar web, tetapi W3C/WAI dan Google memakainya sebagai acuan UI mobile. Risiko terbesar untuk remote: gestur geser/path-based (touchpad, swipe volume) memerlukan alternatif tombol (2.5.1 A, 2.5.7 AA), target kecil pada kluster tombol (2.5.8 AA), kontras komponen non-teks pada tombol timbul/tema (1.4.11 AA), dan batas waktu pada pop up (2.2.1 A).

### Cited Findings
- [V] 1.4.3 Contrast (Minimum), AA: teks 4.5:1, teks besar 3:1 (logotype/incidental dikecualikan). — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 1.4.11 Non-text Contrast, AA: komponen UI dan status yang dibutuhkan untuk mengenali kontrol serta grafik penting harus 3:1 terhadap warna di sekitarnya. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.5.8 Target Size (Minimum), AA, baru di 2.2: target pointer minimal 24x24 CSS px, kecuali: Spacing (lingkaran 24px berpusat di tiap target tidak berpotongan dengan target lain), Equivalent (fungsi sama tersedia di kontrol lain yang memenuhi), Inline, User agent control, Essential. — [Understanding 2.5.8](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html)
- [V] 2.5.5 Target Size (Enhanced) adalah Level AAA: 44x44 CSS px, pengecualian Equivalent/Inline/User agent/Essential. (Bukan AA; di WCAG 2.2 2.5.5 bukan syarat AA.) — [Understanding 2.5.5](https://www.w3.org/WAI/WCAG22/Understanding/target-size-enhanced.html)
- [V] 2.5.7 Dragging Movements, AA, baru di 2.2: semua fungsi yang memakai gerakan menyeret harus bisa dicapai dengan satu pointer tanpa menyeret, kecuali drag esensial atau fungsi ditentukan user agent. Alternatif tidak boleh bertumpu pada gestur berbasis jalur seperti swipe/flick (itu gagal 2.5.1). 2.5.7 mencakup menggenggam elemen dan memindahkannya (arah tidak penting); 2.5.1 mencakup gestur berbasis jalur (arah penting); slider yang harus diikuti persis bisa gagal keduanya. — [Understanding 2.5.7](https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html)
- [V] 2.5.1 Pointer Gestures, A: fungsi dengan gestur multi-titik atau berbasis jalur harus tersedia dengan satu pointer (tap/klik), kecuali esensial. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.5.4 Motion Actuation, A: fungsi yang dioperasikan lewat gerak perangkat harus ada alternatif UI dan bisa dimatikan (relevan bila ada goyang-untuk-sesuatu). — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.4.11 Focus Not Obscured (Minimum), AA, baru: komponen yang menerima fokus keyboard tidak boleh sepenuhnya tertutup konten buatan author (mis. Snackbar/bottom bar yang menutup tombol fokus). — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.4.13 Focus Appearance adalah Level AAA (bukan AA): indikator fokus >= 2 CSS px tebal dengan kontras 3:1 antara fokus/tak fokus. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 3.2.6 Consistent Help = A; 3.3.7 Redundant Entry = A; 3.3.8 Accessible Authentication (Minimum) = AA (semuanya baru di 2.2). 3.3.9 juga baru (Enhanced, AAA). Teks normatifnya tidak terbaca di fetch ini; isi di bawah ([K]) hanya ringkasan: Consistent Help = mekanisme bantuan yang diulang di halaman berurutan ditempatkan konsisten; Redundant Entry = jangan minta data yang sudah dimasukkan dalam proses yang sama; Accessible Authentication = tidak mengandalkan uji fungsi kognitif (ingat/transkripsi) tanpa alternatif. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.2.1 Timing Adjustable, A: untuk batas waktu yang ditetapkan konten, pengguna dapat mematikan, menyesuaikan, atau memperpanjang dengan peringatan (pengecualian real-time/esensial/>20 jam). 2.2.2 Pause, Stop, Hide, A: konten bergerak/berkedip/auto-scroll > 5 detik dan auto-updating harus bisa dijeda/dihentikan/disembunyikan. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 1.4.4 Resize Text (AA): hingga 200% tanpa AT tanpa kehilangan konten/fungsi. 1.4.10 Reflow (AA): 320 CSS px tanpa scroll dua dimensi. 1.3.4 Orientation (AA): jangan kunci orientasi kecuali esensial. 4.1.3 Status Messages: perlu dibaca di sumber (level tidak terbaca di fetch) [TV]; dalam WCAG 2.1 levelnya AA [K]. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] Panduan Android: target sentuh minimum 48dp x 48dp dengan jarak minimal 8dp antar target; target boleh melebihi batas visual (padding ikon 48dp); di Compose `Modifier.sizeIn`, `clickable` yang menggandakan area; Accessibility Scanner mendeteksi target kecil. — [Android accessibility: touch targets](https://support.google.com/accessibility/android/answer/7101858)
- [V] Compose: untuk gestur kompleks (swipe-to-dismiss, drag-and-drop) sediakan `customActions` (CustomAccessibilityAction) pada semantics sehingga muncul di menu aksi TalkBack/Switch Access/Voice Access; pindahkan aksi anak ke aksi kontainer dengan `clearAndSetSemantics {}` pada anak bila ingin traversal lebih ringkas. — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)

### Inferences
- D-pad cincin: jika empat sektor (atas/bawah/kiri/kanan) + OK dipetakan satu composable dengan hit-test manual, TalkBack hanya akan melihat satu node sehingga fungsi tidak bisa diakses. Perlu node semantics per sektor (Role.Button, label "Atas/Bawah/Kiri/Kanan/OK") atau `customActions`; fokus keyboard/D-pad perangkat fisik juga perlu bekerja (Tier 3 keyboard input, 2.1.1 [K]).
- Touchpad/swipe: gestur geser menjadi tombol panah (alternatif satu-pointer sesuai 2.5.1/2.5.7). Slider volume yang diseret perlu tombol Vol+/Vol- (sudah umum di remote) dan `progressBarRangeInfo`/aksi set progress.
- Tombol tekan-tahan-ulang: tahan lama adalah satu pointer, bukan drag; tetapi harus punya alternatif tap berulang dan TalkBack custom action "ulangi"; hindari long-press sebagai satu-satunya jalur (2.5.1 tidak mewajibkan, tetapi Voice Access/Switch Access sulit melakukan tahan) [K]. Tahan bukan gestur path-based sehingga tidak gagal 2.5.1 langsung [inferensi].
- 2.5.8 AA hanya 24px; Android 48dp sudah jauh melampaui. Tombol dengan spasi kecil tetap lolos jika 48dp; risiko ada di ikon kecil di dalam baris (mis. toolbar log/pengaturan).
- 1.4.11 relevan bagi tombol timbul (neumorphic): batas/ bayangan lembut tipis sering <3:1 terhadap latar. Tema 8 pilihan: validasi rasio kontras semua tema, tidak hanya tema "kontras tinggi".
- 3.3.8 dan 3.3.7: pairing TV (PIN/kode) bukan "uji fungsi kognitif" bila kode bisa di-paste/autofill; jangan blokir paste. Jangan minta input ulang IP/nama TV yang sudah ada.
- 3.2.6 Consistent Help: letakkan "Bantuan/Panduan sambungan" di posisi konsisten pada layar pairing/error.

### Gaps
- Teks normatif 3.2.6, 3.3.7, 3.3.8, 4.1.3 tidak terbaca penuh; ringkasan bertanda [K]. Panduan resmi W3C mobile (Mobile Accessibility Mapping) tidak dibuka. Tidak ada sumber yang menyatakan apakah long-press-ulang gagal kriteria tertentu; analisis di atas adalah inferensi.

## 3. Apakah Material 3 Expressive sudah stabil dan perlu diadopsi?

### Takeaway
Per 18 November 2026, Compose Material3 1.5.0 stabil (rilis 18 Nov 2026), dan sebagian besar komponen Expressive sudah stabil, tetapi beberapa API masih eksperimental (LoadingIndicator, MaterialShapes, AppBarWithSearch, carouselParallax, standalone bottom sheet). Catatan: 1.4.0 disebut sebagai stabil sebelumnya; pertanyaan awal menyebut 1.4 - fakta terkini adalah 1.5.0 stabil.

### Cited Findings
- [V] Halaman rilis Compose Material3: Stable 1.5.0 (18 Nov 2026), latest alpha 1.6.0-alpha01 (18 Nov 2026), 1.5.0-rc01 pada 4 Nov 2026, 1.5.0-beta02 pada 21 Okt 2026. — [Compose Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3)
- [V] Catatan 1.5.0: semua di bawah "New Material Design 3 Components" stabil kecuali daftar "Remaining experimental APIs". Stabil: ButtonGroup, ToggleButton family, SplitButton, FloatingToolbar/HorizontalFloatingToolbar, FAB dan FAB menu, menu expressive (SelectableDropdownMenuItem, CheckableDropdownMenuItem), list item expressive, top app bars (TopAppBar, MediumFlexible, Large, TwoRows), BottomAppBar, WavyLinearProgressIndicator/WavyCircularProgressIndicator, theming expressive (`expressiveLightColorScheme`, `materialExpressTheme`), `MaterialTheme.motionScheme` (LocalMotionScheme deprecated lalu dihapus di alpha27). Masih eksperimental: LoadingIndicator/ContainedLoadingIndicator (promosi dikembalikan di alpha19), MaterialShapes/toShape/toPath (dikembalikan di alpha19), AppBarWithSearch (@ExperimentalMaterial3Api ditambahkan lagi di alpha24), Modifier.carouselParallaxScrollEffect, BottomSheet/Sheet standalone. — [Compose Material 3 releases](https://developer.android.com/jetpack/androidx/releases/compose-material3) (hanya 100.000 karakter pertama halaman dibaca; catatan 1.4.0 tidak terbaca)
- [V] Wear Compose Material 3 1.5.0 stabil (27 Agu 2025) mendukung M3 Expressive (ButtonGroup shape-morph) - hanya Wear OS, bukan relevan untuk ponsel. — hasil pencarian [Wear Compose Material 3](https://developer.android.com/jetpack/androidx/releases/wear-compose-m3)
- [V] Komponen Material Compose menyediakan semantics bawaan (role, state), jadi mengadopsi komponen standar mengurangi pekerjaan aksesibilitas; komponen kustom wajib menyediakan semantics manual. — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)

### Inferences
- Adopsi Expressive tidak wajib untuk kualitas Tier-3 maupun WCAG. Pertimbangan untuk Byremote TV: motion scheme (spring) dan shape morph bagus untuk umpan balik tombol, tetapi komponen taktil kustom (tombol timbul, D-pad cincin) kemungkinan tetap kustom; manfaat langsung: ButtonGroup/ToggleButton (mode/input), FloatingToolbar, `MotionScheme` untuk animasi konsisten. Hindari komponen yang masih eksperimental (LoadingIndicator, MaterialShapes) atau pakai dengan opt-in dan siap perubahan API.
- Jika proyek memakai versi di bawah 1.5.0, memperbarui ke 1.5.0 berarti memeriksa deprecation (mis. LocalMotionScheme dihapus) [inferensi dari catatan rilis].

### Gaps
- Isi blog resmi M3 Expressive (m3.material.io) tidak terbaca (halaman kosong); riset kegunaan Expressive (klaim bahwa lebih mudah ditemukan, dst.) tidak diverifikasi [TV]. Status eksak M3 Expressive "kebijakan tipografi/emphasized type" tidak diverifikasi. Catatan rilis 1.4.0 tidak terbaca sehingga tidak bisa dipastikan apa yang masuk 1.4.0 vs 1.5.0.

## 4. Pop up sementara (Snackbar), batas waktu, dan aksesibilitas

### Takeaway
Snackbar 1 detik terlalu singkat untuk dibaca oleh sebagian besar pengguna dan bertentangan dengan 2.2.1 jika memuat informasi/aksi penting; pakai durasi yang menghormati setelan "Time to take action" Android, atau tampilkan umpan balik non-waktu (state di UI), dan umumkan via live region.

### Cited Findings
- [V] Compose `SnackbarDuration`: Indefinite (sampai dismiss/aksi), Long, Short (nilai milidetik tidak tercantum di referensi). — [SnackbarDuration](https://developer.android.com/reference/kotlin/androidx/compose/material3/SnackbarDuration)
- [V] API: `AccessibilityManager.getRecommendedTimeoutMillis(originalTimeout, flags)` (framework) dan di Compose `calculateRecommendedTimeoutMillis(originalTimeoutMillis, containsIcons, containsText, containsControls)`; contoh AOSP memakai 2000 ms dengan flag teks pada snackbar kustom. Sebuah buletin pengembang menyatakan komponen kustom yang menghilang karena timeout harus mendukung setelan "Time to take action" sendiri. — hasil pencarian [AccessibilityManager (Compose)](https://developer.android.com/reference/kotlin/androidx/compose/ui/platform/AccessibilityManager); [Inclusive Android Apps](https://buttondown.com/inclusive-android-apps/archive/inclusive-android-apps-4-the-problem-of-time-based-actions) (sekunder; isi lengkap tidak dibuka)
- [V] Semantics untuk pop up: tandai komponen mirip alert dengan `liveRegion = LiveRegionMode.Polite` (Assertive hanya jarang untuk hal kritis dan waktu-sensitif); jangan live region pada konten sering berubah (mis. timer hitung mundur); jendela-seperti pakai `paneTitle`; error dengan `error("...")`; `stateDescription` untuk status toggle. — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- [V] 2.2.1 Timing Adjustable (A) dan 4.1.3 Status Messages ([K] level AA) berlaku. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] 2.4.11: Snackbar tidak boleh sepenuhnya menutup komponen yang sedang fokus. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [K] Material Snackbar: Short default 4 detik, Long 10 detik di Compose, dan `SnackbarHostState.showSnackbar` memakai accessibility manager untuk menyesuaikan durasi bila ada aksi (`calculateRecommendedTimeoutMillis`) [TV: verifikasi di sumber androidx SnackbarHost.kt]. Pedoman Material: snackbar singkat, satu aksi, tidak menutup FAB/aksi penting.

### Inferences
- 1 detik cukup untuk konfirmasi non-kritis yang sudah terlihat di UI (mis. "Terkirim" pada tombol yang menampilkan state), tetapi bukan untuk pesan error atau pesan dengan aksi (Coba lagi/Urungkan). Rekomendasi: (a) pesan informasi non-aksi: >= 4 detik via `calculateRecommendedTimeoutMillis`; (b) error koneksi: persisten (Indefinite) atau banner di layar dengan aksi "Sambungkan ulang"; (c) selalu duplikat di semantics (live region Polite) dan sediakan jalur melihat ulang (log).
- Untuk remote yang sering ditekan, hindari snackbar per ketukan (spam dan pengumuman TalkBack berulang); gunakan haptik + perubahan visual pada tombol, dan umumkan hanya perubahan status (tersambung/terputus).

### Gaps
- Tidak ada sumber primer yang terbaca untuk nilai ms Short/Long dan perilaku otomatis Material3 terhadap setelan aksesibilitas; tidak ada halaman dukungan Google yang terbaca tentang "Time to take action" (URL 7101858 hanya berisi panduan target sentuh) [TV].

## 5. Ukuran dan jarak target sentuh untuk kontrol yang ditekan tanpa melihat

### Takeaway
Minimum resmi Android 48dp dengan jarak >= 8dp antar target; WCAG hanya mensyaratkan 24 CSS px (AA) / 44 (AAA). Untuk remote "eyes-free", gunakan target lebih besar dari minimum untuk kontrol berfrekuensi tinggi (inferensi), spasi konsisten, dan umpan balik haptik/ suara.

### Cited Findings
- [V] 48dp x 48dp minimum, 8dp spasi; target bisa diperbesar tanpa memperbesar ikon visual. — [Android accessibility: touch targets](https://support.google.com/accessibility/android/answer/7101858)
- [V] WCAG 2.5.8 AA = 24 px (dengan pengecualian spacing); 2.5.5 AAA = 44 px. — [2.5.8](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html); [2.5.5](https://www.w3.org/WAI/WCAG22/Understanding/target-size-enhanced.html)
- [K] Material Design: target 48dp, spasi 8dp; ukuran lebih besar membantu tremor/gerak motorik terbatas. Angka 7-10 mm fisik sering dikutip (MIT Touch Lab ~10 mm jari) [TV, tidak diverifikasi].
- [K] Haptic di Compose: `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.…)`; tipe tambahan modern (mis. Confirm, Reject, ToggleOn/ToggleOff, SegmentTick, ContextClick, GestureEnd, LongPress, TextHandleMove) tersedia di versi Compose UI terbaru [TV: URL dokumentasi haptics di sesi ini 404, sehingga daftar tipe dan API level tidak terverifikasi].

### Inferences
- Kontrol berfrekuensi tinggi (Vol+/-, kanal, panah, OK, Back) sebaiknya >= 56-64dp dengan jarak >= 8-12dp; jaga posisi tetap (muscle memory) dan hindari menggeser tata letak saat ukuran font/tema berubah.
- Pada D-pad cincin, sektor diagonal/sudut kecil mudah salah tekan: pastikan zona mati antar sektor, area tengah OK >= 48dp, dan haptik berbeda untuk OK vs arah (mis. Confirm vs tick) agar bisa dikenali tanpa melihat.
- Tombol tekan-tahan ulang: umpan balik haptik di tiap pengulangan (atau pola awal-berulang-lepas), batas kecepatan ulang, dan opsi memperlambat; hormati setelan haptik sistem (jangan paksa lewat flag yang mengabaikan setelan pengguna) [K].

### Gaps
- Tidak ada penelitian ergonomi remote TV mobile yang ditemukan/dibaca; angka >56dp adalah rekomendasi desain, bukan standar.

## 6. Font scaling, Display size, RTL, dan lokalisasi

### Takeaway
Android mengizinkan skala font hingga 200% (nonlinear scaling di Android 14+) [K]; WCAG 1.4.4 menuntut 200% tanpa kehilangan fungsi. RTL belum diuji, dan dukungan Indonesia/Inggris perlu pluralisasi yang benar (Indonesia tidak punya bentuk jamak gramatikal).

### Cited Findings
- [V] WCAG 1.4.4 Resize Text (200%), 1.4.10 Reflow, 1.3.4 Orientation. — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [V] Android 16: `elegantTextHeight` dihapus, relevan untuk aksara kompleks (bukan Latin). — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [K] Android 14 menambah nonlinear font scaling hingga 200% (pengaturan font diperbesar proporsional lebih kecil untuk teks yang sudah besar); gunakan sp untuk teks, dp untuk kontainer; hindari tinggi tetap pada teks; uji `fontScale` 1.3/2.0 dan Display size terbesar [TV: tidak diambil dari sumber sesi ini].
- [K] RTL: Compose otomatis menukar Start/End dan `LayoutDirection`; gunakan `start/end`, bukan `left/right`; ikon arah (back, panah) perlu `autoMirror`; kontrol arah fisik remote (D-pad) TIDAK boleh dicerminkan (atas/bawah/kiri/kanan harus mengikuti arah fisik TV), tetapi kontrol navigasi UI (back) dicerminkan [inferensi desain; TV]. Android 16 `supportsRtl` default di manifest [K, TV]. Indonesia/Inggris keduanya LTR; RTL hanya perlu bila menambah Arab/Ibrani.
- [K] Pluralisasi: Indonesian (id) hanya kategori "other" di CLDR; Inggris one/other. Gunakan `pluralStringResource`; hindari menggabung string; format tanggal/angka lewat `java.time`/`NumberFormat` dengan Locale, bukan string tetap [TV].

### Inferences
- Pada font 200%, tata letak remote tidak boleh memotong label tombol: gunakan label ikon + teks pendek, `maxLines`, dan izinkan layar Remote scroll vertikal untuk tombol sekunder sementara tombol utama (D-pad, vol, kanal) tetap terlihat; uji kombinasi font 200% x Display size terbesar x layar kecil. Ini selaras dengan catatan "dukungan font besar sebagian".

### Gaps
- Tidak ada sumber primer dibuka untuk font scaling/RTL/plural di sesi ini; semuanya [K]/[TV]. Perlu menambahkan sumber dari developer.android.com/guide/topics/resources/localization dan CLDR plural rules.

## 7. Aksesibilitas Android (TalkBack, Switch Access, Voice Access, urutan fokus, semantics)

### Takeaway
Compose menyediakan API semantics lengkap; komponen kustom wajib memberi semantics manual. Perlu node per kontrol dengan role, label bahasa pengguna, stateDescription, heading, live region untuk status koneksi.

### Cited Findings
- [V] `Modifier.semantics { heading() }` untuk heading; `stateDescription` untuk status; `liveRegion` Polite/Assertive; `paneTitle`; `error()`; `progressBarRangeInfo`; `collectionInfo`/`collectionItemInfo`; `customActions`; `clearAndSetSemantics`; `mergeDescendants`; `Role`. Layanan aksesibilitas memakai pohon semantics yang tidak digabung; testing memakai pohon gabungan; inspeksi dengan `printToLog` dan Layout Inspector. — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- [V] Komponen kustom low-level (Canvas/Layout) tanpa semantics tidak memberi layanan aksesibilitas informasi yang cukup (contoh kalender). — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- [V] Android 17: API baru AccessibilityEvent `setTextChangeTypes` (CJKV IME) dan TextAttribute; TextView standar otomatis; relevan hanya bila ada custom InputConnection (mis. field kirim teks ke TV). — [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)
- [K] Urutan fokus/traversal: `Modifier.semantics { traversalIndex = ...; isTraversalGroup = true }`; `contentDescription` untuk ikon (null untuk dekoratif); `onClickLabel` pada `clickable` (mis. "Naikkan volume"); `Role.Button`; Accessibility Scanner dan TalkBack untuk uji; Switch Access butuh semua fungsi bisa dijangkau fokus linear; Voice Access memakai label teks yang terlihat (label tombol harus sesuai contentDescription agar "ketuk Volume naik" bekerja) [TV: sumber developer.android.com/develop/ui/compose/accessibility/* tidak dibuka kecuali halaman semantics].

### Inferences
- Tombol berikon saja di remote (power, mute, home) wajib punya contentDescription dan, bila toggle (mute), stateDescription ("Bisu aktif"). Status koneksi TV: heading "Sambungan" + live region Polite pada teks status; jangan live region pada nilai volume yang berubah cepat.
- Setelan "kontras tinggi" kustom aplikasi sebaiknya juga menghormati setelan sistem "High contrast text"/"Remove animations" [K, TV].

### Gaps
- Panduan resmi Switch Access/Voice Access (support.google.com) tidak dibuka; perilaku rinci TalkBack untuk komponen sentuh kustom tidak diverifikasi.

## 8. Layout adaptif Material (NavigationSuiteScaffold, ListDetailPaneScaffold, SupportingPaneScaffold)

### Takeaway
Library `androidx.compose.material3.adaptive` ada dan menjadi jalur resmi (currentWindowAdaptiveInfo terverifikasi); halaman dokumentasi scaffold spesifik tidak terbaca (404), sehingga status stabil masing-masing perlu diverifikasi.

### Cited Findings
- [V] `currentWindowAdaptiveInfo()` ada di paket androidx.compose.material3.adaptive dan mengembalikan `WindowAdaptiveInfo.windowSizeClass`. — [Window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes)
- [V] Panduan: bila punya layout compact, optimalkan expanded dahulu lalu medium; untuk HP landscape dua panel tidak praktis (tinggi compact). — [Window size classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes)
- [K] NavigationSuiteScaffold memilih bottom bar/rail/drawer menurut window size; ListDetailPaneScaffold dan SupportingPaneScaffold adalah canonical layout (list-detail, supporting pane) dari library adaptive yang sudah stabil sejak 1.0 (Des 2024) [TV].

### Inferences
- Untuk Byremote TV (remote satu fungsi utama), pola yang paling pas: Remote sebagai pane utama + supporting pane (pengaturan/daftar aplikasi/log) pada >= expanded; kompak: satu panel + navigasi. Jangan memaksa ListDetail bila tidak ada hubungan daftar-detail.

### Gaps
- URL navigation-suite-scaffold 404 pada fetch; status stabil dan perilaku tepat tidak terverifikasi.

## 9. Edge-to-edge, status/nav bar, predictive back, haptik

### Takeaway
Edge-to-edge sudah wajib bagi targetSdk 35 dan tidak bisa di-opt-out di 36; pastikan insets (system bars, cutout, IME) ditangani dan kontras ikon bar diatur. Predictive back sistem aktif default di targetSdk 36.

### Cited Findings
- [V] Lihat bagian 1 untuk edge-to-edge/predictive back. Panduan insets Compose dan Views ditautkan dari catatan Android 16. — [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [V] Predictive back: `OnBackPressedCallback` tetap dipanggil terlepas dari flag manifest; callback hanya dipasang sesuai state (observable); jangan memakai untuk logging bisnis. — [Predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- [K] `enableEdgeToEdge()` (activity-compose) dengan `SystemBarStyle` mengatur warna/kontras ikon bar; Android 15+ nav bar 3 tombol punya scrim kontras (`isNavigationBarContrastEnforced`) [TV].

### Inferences
- Periksa bahwa tombol terbawah remote tidak tertutup gesture/nav bar (pakai `WindowInsets.safeDrawing`/`systemGestures`), dan gestur sistem swipe-dari-tepi tidak bertabrakan dengan D-pad/slider di tepi layar (mandatory system gesture insets) [K].
- Predictive back: bila ada `BackHandler` yang selalu aktif (enabled=true) pada layar Remote, animasi prediktif mati; aktifkan hanya saat ada state yang perlu dicegat.

### Gaps
- Daftar `HapticFeedbackType` terbaru dan API level tidak terverifikasi (URL 404). Detail status/nav bar contrast tidak terverifikasi.

## 10. Notifikasi dan Quick Settings Tile

### Takeaway
Tile hanya untuk aksi yang sering/butuh cepat; maksimal 2 tile per app; ikon 24dp putih vektor; label <= 18 karakter; gunakan mode aktif dan `requestAddTileService` dalam konteks.

### Cited Findings
- [V] Rekomendasi: tile untuk fungsi yang sering diakses/butuh akses cepat; hindari tile untuk meluncurkan app, aksi sekali, terlalu banyak tile (maks 2), atau tampilan info non-interaktif (gunakan shortcut, notifikasi, widget). — [Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)
- [V] Ikon: putih solid transparan latar, 24x24dp VectorDrawable; label manifest maks 18 karakter; permission `BIND_QUICK_SETTINGS_TILE`; state ACTIVE/INACTIVE/UNAVAILABLE; set `contentDescription`/`stateDescription`/`subtitle`; panggil `updateTile()`. — [Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)
- [V] Mode aktif (`META_DATA_ACTIVE_TILE`) direkomendasikan; `TOGGLEABLE_TILE` untuk tile dua-state (membantu aksesibilitas); kategori `TILE_CATEGORY`; `requestAddTileService()` (Android 13+) dipanggil in-context; long-press ke ACTION_QS_TILE_PREFERENCES; `unlockAndRun` untuk aksi tidak aman saat terkunci, `isSecure()`. — [Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)
- [V] `startActivityAndCollapse` memerlukan FLAG_ACTIVITY_NEW_TASK pada API 28+; aksi cepat lebih baik dialog/toggle daripada activity. — [Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)
- [K] Notifikasi: kanal terpisah per tujuan, notifikasi persisten FGS remote ringkas dengan aksi Vol+/-/Mute (maks 3 aksi tampil ringkas), teks bisa dibaca TalkBack, tidak menutupi setelan DND [TV: panduan notifikasi tidak dibuka].

### Inferences
- Tile untuk Byremote TV: "Remote" tile toggle (misal mute/power) hanya jika benar sering dipakai; jika hanya membuka app, gunakan shortcut (sesuai rekomendasi). Pastikan stateDescription ("Tersambung ke <TV>") dan UNAVAILABLE saat tidak ada TV.

### Gaps
- Panduan notifikasi (kanal, aksi, kategori) tidak dibuka sesi ini.

## 11. Onboarding, empty/error state, copywriting, micro-interaction, reduce motion, dark/kontras tinggi, dynamic color

### Takeaway
Bagian ini tidak diverifikasi dengan sumber primer pada sesi ini (keterbatasan jumlah panggilan); semua butir di bawah bertanda [K]/[TV] dan harus diverifikasi sebelum dikutip sebagai standar.

### Cited Findings
- [V] Compose semantics `error()` untuk pesan error terstruktur; `liveRegion` untuk perubahan status. — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- [V] WCAG 2.2.2 (pause/stop/hide untuk gerak > 5 detik) dan 2.5.4 (motion actuation). — [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [K] Material 3: durasi transisi ~100-300 ms untuk umpan balik kecil, easing standar/emphasized; Compose `animate*AsState` tidak otomatis menghormati "Remove animations" - sistem men-set `Settings.Global.ANIMATOR_DURATION_SCALE` = 0 dan `ValueAnimator` mengikuti; animasi Compose berbasis `MotionScheme`/`Animatable` perlu dicek manual (di Compose, durasi diskalakan oleh `MotionDurationScale`) [TV].
- [K] Dynamic color (Material You): `dynamicLightColorScheme/dynamicDarkColorScheme` (Android 12+/API 31). Tawarkan sebagai opsi (bukan default) bila identitas merek/tema kustom penting; kontras warna dinamis tidak dijamin 4.5:1 pada setiap kombinasi komponen kustom, sehingga tema kontras tinggi harus tetap tersedia [K, TV].
- [K] Pola empty state: ikon/ilustrasi + satu kalimat penjelasan + satu aksi (mis. "Belum ada TV. Cari TV di jaringan Wi-Fi yang sama." + tombol "Cari TV"). Error: jelaskan apa yang terjadi, mengapa (bila diketahui), apa yang bisa dilakukan; hindari kode teknis; nada sopan konsisten (Google Writing for UX, Material writing) [TV: sumber material.io/m3.material.io tidak dibuka].
- [K] Dark theme: jangan hitam murni di semua permukaan; jaga rasio kontras sama; gambar/ikon sesuai tema.

### Inferences
- Karena Byremote TV punya 8 tema termasuk kontras tinggi: rancang pemeriksa kontras otomatis (uji unit menghitung rasio semua pasangan teks/latar dan komponen/latar di tiap tema) untuk memenuhi 1.4.3 (4.5:1) dan 1.4.11 (3:1).
- Pesan error koneksi perlu tindakan jelas: "Tidak bisa terhubung ke <TV>. Pastikan ponsel dan TV di Wi-Fi yang sama." + "Coba lagi" + "Bantuan" (konsisten, sesuai 3.2.6).

### Gaps
- Semua butir [K] di bagian ini: sumber primer (m3.material.io untuk motion/durasi/dynamic color, Google Writing for UX, developer.android.com untuk dynamic color dan animator scale) tidak dibuka. Pelaporan akhir sebaiknya tidak mengutip angka 100-300 ms atau aturan dynamic color sebagai terverifikasi.
