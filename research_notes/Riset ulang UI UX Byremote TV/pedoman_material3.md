# Pedoman Material 3 dan M3 Expressive untuk Jetpack Compose

Catatan metode: halaman m3.material.io dirender dengan JavaScript sehingga WebFetch hanya mengembalikan judul. Nilai angka karena itu diambil dari sumber primer lain: kode sumber token resmi AndroidX (`androidx-main`, file `compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/*.kt`, yang dihasilkan dari spesifikasi desain Material) dan dokumentasi developer.android.com. Perhatikan bahwa `androidx-main` adalah cabang bergerak (diambil 2026-11-19), jadi nilai mencerminkan kode terbaru, bukan rilis tertentu.

## 1. Apa yang berubah antara M3 standar dan M3 Expressive (tahun, versi pustaka)

### Takeaway
M3 Expressive adalah perluasan M3 (diumumkan Mei 2025, selaras dengan gaya visual Android 16) yang menambah tema, komponen, gerak (motion scheme berbasis pegas), tipografi emphasized, dan bentuk yang bisa morphing. Di Compose ia datang lewat `androidx.compose.material3:material3`; API Expressive pertama kali terlihat di alpha 1.4.0 (Mei 2025) dan, menurut halaman rilis, banyak yang lulus ke stabil sepanjang siklus 1.5.0 (stabil 1.5.0 per 18 Nov 2026).

### Cited Findings
- Compose menyediakan implementasi Material You dan "Material 3 Expressive", yang dijelaskan sebagai perluasan Material Design 3 berisi pembaruan berbasis riset pada tema, komponen, gerak, tipografi; mendukung dynamic color; dan melengkapi gaya visual Android 16. Istilah "Material Design 3", "Material 3", "M3" bisa dipertukarkan. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Blog Android Developers (20 Mei 2025) menyebut Expressive sebagai "an expansion of the Material 3 design system", dan komponen Expressive dirilis di artefak alpha `androidx.compose.material3:material3:1.4.0-alpha10`. Contoh Androidify memakai `MaterialExpressiveTheme`, `MotionScheme.expressive()`, dan `MaterialShapes` (preset bentuk yang bisa morph; tombol kamera memakai bentuk cookie). — [Androidify: Building delightful UIs with Compose](https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html)
- Halaman rilis Compose Material3 (hasil baca WebFetch, hanya sebagian halaman terbaca, 100k dari 374k karakter): stabil 1.5.0 pada 18 Nov 2026; 1.5.0-rc01 4 Nov 2026; 1.5.0-beta02 21 Okt 2026; alpha terbaru 1.6.0-alpha01 18 Nov 2026. — [Compose Material3 release notes](https://developer.android.com/jetpack/androidx/releases/compose-material3)
- Dari halaman rilis yang sama: `FloatingActionButtonMenu` lulus dari Experimental Expressive di 1.5.0-alpha19 (6 Mei 2026); `SplitButton` lulus di 1.5.0-alpha20 (19 Mei 2026) dan `SplitButtonLayout` di-deprecate di alpha25 (29 Jul 2026); `ButtonGroup` dan `FloatingToolbar` (Expressive) lulus di 1.5.0-alpha22 (17 Jun 2026); opt-in `ExperimentalMaterial3ExpressiveApi` dihapus dari varian TopAppBar di alpha23 (1 Jul 2026); `LocalMotionScheme` dihapus di alpha27 (26 Agu 2026) demi `MaterialTheme.motionScheme`; promosi `LoadingIndicator` ke stabil dibatalkan (reverted) di alpha19, artinya `LoadingIndicator` masih dapat berstatus eksperimental. Ringkasan ini dari model perangkum halaman, bukan kutipan langsung; verifikasi ulang per-API sebelum bergantung.
- `MaterialTheme(colorScheme, motionScheme, shapes, typography, content)` memiliki parameter `motionScheme`; `MotionScheme.expressive()` dideskripsikan sebagai skema gerak yang direkomendasikan Material untuk elemen menonjol dan interaksi "hero", dengan nuansa gerak yang menarik. — [MotionScheme API (via Context7 dari developer.android.com)](https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme)
- Komponen M3 Expressive yang punya token/kode di AndroidX: ukuran tombol XS/S/M/L/XL (`ButtonXSmallTokens` ... `ButtonXLargeTokens`), `SplitButtonDefaults`, FAB medium (`FabMediumTokens`), app bar flexible (`AppBarMediumFlexibleTokens`, `AppBarLargeFlexibleTokens`), `ListTokens` dengan `ItemContainerExpressiveShape`, tipografi emphasized. — [androidx tokens](https://github.com/androidx/androidx/tree/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens)

### Inferences
- Untuk proyek Byremote TV pada Nov 2026, Material3 1.5.0 stabil memuat sebagian besar komponen Expressive; yang masih berlabel eksperimental (mis. `LoadingIndicator`, kemungkinan `WideNavigationRail`) memerlukan `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`. Konfirmasi dengan kompilasi.

### Gaps
- Halaman m3.material.io (blog "Building with M3 Expressive", daftar komponen baru, riset yang dikutip) tidak terbaca (JS). Klaim riset resmi (mis. kecepatan menemukan elemen utama) tidak tersedia di catatan ini.
- Versi pasti saat setiap API Expressive pertama muncul di alpha 1.4.x/1.5.0-alpha01..18 tidak terbaca (halaman terpotong). Hanya 1.4.0-alpha10 (Mei 2025) yang terkonfirmasi secara langsung.

## 2. Ukuran default resmi (tinggi tombol, ikon, list item, switch, chip, top app bar, radius)

### Takeaway
Tombol Expressive punya lima ukuran (32/40/56/96/136dp), ukuran S (40dp) adalah yang baku untuk UI padat, chip 32dp, list item 56/72/88dp, switch track 52x32dp, nav bar 64dp, top app bar kecil 64dp. Skala radius: 4/8/12/16/20/28/32/48dp plus penuh (bulat).

### Cited Findings
Semua nilai di bawah dari token AndroidX (`androidx-main`) pada 2026-11-19 kecuali dinyatakan lain.

Tombol (ukuran Expressive) — [ButtonXSmallTokens..ButtonXLargeTokens](https://github.com/androidx/androidx/tree/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens):
| Ukuran | Tinggi | Ikon | Padding awal/akhir | Jarak ikon-label | Bentuk bulat | Bentuk kotak | Bentuk ditekan | Outline (outlined) |
|---|---|---|---|---|---|---|---|---|
| XS | 32dp | 20dp | 16dp | 8dp | Full | Medium (12dp) | Small (8dp) | 1dp |
| S | 40dp | 20dp | 16dp | 8dp | Full | Medium (12dp) | Small (8dp) | 1dp |
| M | 56dp | 24dp | 24dp | 8dp | Full | Large (16dp) | Medium (12dp) | 1dp |
| L | 96dp | 32dp | 48dp | 12dp | Full | ExtraLarge (28dp) | Large (16dp) | 2dp |
| XL | 136dp | 40dp | 64dp | 16dp | Full | ExtraLarge (28dp) | Large (16dp) | 3dp |
- `ButtonDefaults` mengekspos `ExtraSmallContainerHeight`, `MediumContainerHeight`, `LargeContainerHeight`, dan (di `SplitButtonDefaults`) `ExtraLargeContainerHeight`. — [ButtonDefaults](https://developer.android.com/reference/kotlin/androidx/compose/material3/ButtonDefaults) (via Context7)
- Icon button kecil: tinggi 40dp, ikon 24dp, bentuk bulat Full / kotak Medium, bentuk ditekan Small, padding default 8dp (sempit 4dp, lebar 14dp). — SmallIconButtonTokens (url token di atas)
- Pengamatan non-resmi: paket Flutter pihak ketiga menyebut ukuran icon button 32/40/56/96/136dp, dan XS/S menjaga target sentuh minimal 48x48dp; ini konsisten dengan angka tombol tetapi bukan spesifikasi resmi. — [icon_button_m3e README](https://git.federated.nexus/Nexus/material_3_expressive/raw/branch/main/packages/icon_button_m3e/README.md)
- Chip (Assist dan Filter): tinggi 32dp, bentuk Small (8dp), ikon 18dp, label LabelLarge; outline datar tak-terpilih 1dp berwarna `outlineVariant`, terpilih tanpa outline (0dp) dengan container `secondaryContainer`; versi elevated memakai `surfaceContainerLow`. — AssistChipTokens, FilterChipTokens
- List item: satu baris 56dp, dua baris 72dp, tiga baris 88dp; ikon leading/trailing 24dp; padding awal/akhir 16dp; avatar leading 40dp (bentuk Full, `primaryContainer`); label BodyLarge; container warna `surface`, bentuk default tanpa sudut (CornerNone), bentuk Expressive `CornerExtraSmall` (4dp) dengan `ItemBetweenSpace` 12dp, dan bentuk saat drag/fokus Large. Kode `ListItem.kt` memakai padding vertikal 8dp (12dp untuk tiga baris) dan padding horizontal 16dp. — ListTokens, [ListItem.kt](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/ListItem.kt)
- Switch: track 52x32dp, bentuk Full, handle 16dp (mati) / 24dp (hidup) / 28dp (ditekan), ikon terpilih 16dp, state layer 40dp, outline track 2dp; track hidup `primary`, track mati `surfaceContainerHighest` dengan outline `outline`. — SwitchTokens
- Top app bar: kecil 64dp (`AppBarSmallTokens`); varian flexible: medium 112dp (136dp dengan dua baris/besar), large 120dp (152dp). — AppBarSmallTokens, AppBarMediumFlexibleTokens, AppBarLargeFlexibleTokens
- Navigation bar: tinggi 64dp (tall 80dp), container `surfaceContainer`, elevasi Level2, indikator aktif `secondaryContainer` bentuk Full, label LabelMedium, jarak ikon-label 4dp. — NavigationBarTokens
- FAB: baseline 56x56dp, ikon 24dp, bentuk Large (16dp); medium 80x80dp, ikon 28dp; large 96x96dp, ikon 32dp, bentuk ExtraLarge (28dp). — FabBaselineTokens, FabMediumTokens, FabLargeTokens
- Kartu: elevated memakai `surfaceContainerLow` + elevasi Level1; filled memakai `surfaceContainerHighest` + Level0; outlined memakai `surface` + outline 1dp `outlineVariant`; semuanya bentuk Medium (12dp), ikon 24dp. — ElevatedCardTokens, FilledCardTokens, OutlinedCardTokens
- Text field: outlined tinggi 56dp, bentuk ExtraSmall (4dp), outline fokus 2dp `primary`; filled memakai `surfaceContainerHighest`, indikator aktif 1dp (2dp saat fokus). — OutlinedTextFieldTokens, FilledTextFieldTokens
- Skala radius (ShapeTokens): ExtraSmall 4dp, Small 8dp, Medium 12dp, Large 16dp, LargeIncreased 20dp, ExtraLarge 28dp, ExtraLargeIncreased 32dp, ExtraExtraLarge 48dp, Full (CircleShape), None (RectangleShape). — ShapeTokens (url token di atas). Dokumen Compose lama menyebut default `Shapes` M3 ExtraSmall..ExtraLarge dan contoh nilai 4/8/12/16/24dp (itu contoh Reply, bukan default). — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Elevasi (ElevationTokens): Level0 0dp, Level1 1dp, Level2 3dp, Level3 6dp, Level4 8dp, Level5 12dp. — ElevationTokens

### Inferences
- Untuk antarmuka remote TV yang "terasa besar", ukuran S (40dp) / XS (32dp) untuk tombol utilitas dan chip 32dp adalah ukuran baku Material; ukuran M (56dp) ke atas ditujukan untuk aksi hero. Target sentuh tetap perlu minimal 48dp (lihat bagian 6) meski visual lebih kecil.

### Gaps
- Tinggi top app bar 64dp (small) vs. varian flexible: token `AppBarSmallFlexibleTokens` tidak terbaca; tinggi small flexible tidak terkonfirmasi.
- Token `HorizontalFloatingToolbarTokens`, `ButtonGroupTokens`, dan LoadingIndicator tidak ditemukan dengan nama yang saya coba; ukuran toolbar/button group/loading indicator tidak dikutip.
- Ukuran default tombol `Button()` bawaan (non-Expressive) di Compose 1.5.0 tidak diverifikasi langsung; di M3 klasik tinggi 40dp (dari pengetahuan umum, tidak dikutip dari sumber di sesi ini).

## 3. Tipografi, dan kesalahan yang membuat UI kaku/jadul

### Takeaway
Skala tipe M3 punya 15 gaya (display/headline/title/body/label x large/medium/small), mayoritas Regular dengan title kecil dan label berbobot Medium; M3 Expressive menambah varian "emphasized" (Medium atau Bold) untuk penekanan, bukan menebalkan semuanya.

### Cited Findings
- Skala tipe default (ukuran/tinggi baris dalam sp): displayLarge 57/64, displayMedium 45/52, displaySmall 36/44, headlineLarge 32/40, headlineMedium 28/36, headlineSmall 24/32, titleLarge 22/28, titleMedium 16/24, titleSmall 14/20, bodyLarge 16/24, bodyMedium 14/20, bodySmall 12/16, labelLarge 14/20, labelMedium 12/16, labelSmall 11/16. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3); cocok dengan `TypeScaleTokens`.
- Bobot dan tracking dari `TypeScaleTokens` (androidx-main): display/headline/titleLarge = Regular (tracking display large -0.2sp, lainnya 0); titleMedium Medium 0.2sp; titleSmall Medium 0.1sp; bodyLarge Regular 0.5sp; bodyMedium Regular 0.2sp; bodySmall Regular 0.4sp; labelLarge Medium 0.1sp; labelMedium dan labelSmall Medium 0.5sp. Catatan: dokumen developer.android.com menandai titleLarge sebagai "Roboto Medium", tetapi token terbaru menyetel titleLarge ke Regular, sehingga sumber ini tidak sepenuhnya cocok (kemungkinan dokumen lama).
- Varian emphasized (ukuran sama): body, display, headline, titleLarge = Medium; label (L/M/S), titleMedium, titleSmall = Bold. — TypeScaleTokens (`*Emphasized*`)
- Default font: kelompok brand (display/headline/titleLarge) memakai `TypefaceTokens.Brand`, sisanya `Plain`. — TypeScaleTokens
- Penekanan di M3 dicapai dengan dua cara: kombinasi warna netral (surface + on-surface-variant, surface-variant + on-surface) dan bobot font berbeda; aplikasi biasanya tidak memerlukan semua 15 gaya (contoh Reply memakai 5 ukuran). — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Pedoman aksesibilitas: kontras ditangani lewat pasangan peran warna (on-primary di atas primary, dst.); contoh buruk resmi: tertiaryContainer sebagai container dengan primaryContainer sebagai konten. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)

### Inferences
- Kesalahan umum (inferensi dari token, bukan kutipan pedoman): (a) menebalkan semua teks padahal default body/headline Regular dan hanya title kecil/label Medium; hierarki seharusnya dari ukuran + warna (`onSurface` vs `onSurfaceVariant`); (b) memakai outline tebal di tempat yang oleh token ditiadakan (chip terpilih 0dp, tombol filled tanpa outline; outlined hanya 1dp, `outlineVariant` untuk chip/kartu); (c) satu warna container datar tanpa lapisan `surfaceContainer*`; (d) ukuran tombol L/XL untuk aksi biasa.

### Gaps
- Tidak ada kutipan resmi eksplisit tentang "kesalahan umum yang membuat UI jadul"; daftar di atas adalah sintesis dari token. Halaman "Applying type" M3 tidak terbaca.

## 4. Tonal surface, container hierarchy, outlineVariant, warna dinamis, elevasi

### Takeaway
M3 mengganti bayangan/outline tebal dengan lapisan nada: `surface` dan `surfaceContainerLowest..Highest` untuk kedalaman, dan `outlineVariant` untuk pemisah/kontur halus; dynamic color tersedia di Android 12+.

### Cited Findings
- Warna dinamis berasal dari wallpaper dan tersedia di Android 12+; gunakan `dynamicLightColorScheme/dynamicDarkColorScheme(context)` dengan fallback ke skema kustom. Skema warna berbasis lima key color, masing-masing dengan palet tonal 13 nada. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Elevasi di M3 terutama diwakili oleh overlay warna tonal (nada lebih menonjol = elevasi lebih tinggi), selain bayangan; `Surface` mendukung `tonalElevation` dan `shadowElevation`. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3). Catatan: dokumen ini memakai terminologi lama; komponen terbaru memetakan peran container tetap (di bawah).
- Pemetaan peran di token: NavigationBar container = `surfaceContainer`; kartu elevated = `surfaceContainerLow`; kartu filled = `surfaceContainerHighest`; text field filled = `surfaceContainerHighest`; track switch mati = `surfaceContainerHighest`; chip elevated tak-terpilih = `surfaceContainerLow`; chip dan kartu outlined memakai `outlineVariant` 1dp, sedangkan `outline` dipakai untuk outline switch mati dan outline text field (non-variant). — token AndroidX (lihat bagian 2)
- Penggunaan warna: primary untuk komponen utama, secondary untuk elemen kurang menonjol (mis. filter chip), tertiary untuk aksen kontras; contoh: onPrimaryContainer di atas primaryContainer untuk item terpilih; FAB memakai tertiary-container pada contoh Reply. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Hierarki emphasis tombol: FAB/Extended FAB (tertinggi), Button terisi (tinggi), TextButton (rendah). — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)

### Inferences
- Pengganti outline tebal: gunakan container `surfaceContainerLow/Container/High` di atas `surface`, dan sisakan `outlineVariant` 1dp hanya bila perlu pemisah.

### Gaps
- Pedoman tekstual resmi tentang urutan `surfaceContainerLowest..Highest` dan `surfaceBright/Dim` (halaman m3.material.io color roles) tidak terbaca.

## 5. Komponen baru dan gerak

### Takeaway
M3 Expressive menambah button group, split button, FAB menu, floating toolbar, loading indicator, wide navigation rail, serta skema gerak pegas (spatial vs effects) yang dapat diakses lewat `MaterialTheme.motionScheme`.

### Cited Findings
- Daftar API yang menandai kelulusan/komponen: `ButtonGroup`, `SplitButton`, `FloatingActionButtonMenu`, `HorizontalFloatingToolbar` / `FloatingToolbar`, `LoadingIndicator`, `WideNavigationRail`, `MotionScheme`. — [release notes](https://developer.android.com/jetpack/androidx/releases/compose-material3) (lihat bagian 1 untuk caveat)
- Dokumentasi Material Components Android menyatakan button group bekerja dengan semua ukuran tombol XS, S, M, L, XL. — [ButtonGroup.md](https://github.com/material-components/material-components-android/blob/master/docs/components/ButtonGroup.md) (hanya muncul sebagai hasil pencarian; isi tidak dibuka)
- Pegas MotionScheme dari kode (`ExpressiveMotionTokens` vs `StandardMotionTokens`): 
  - Expressive: spatial default damping 0.8 / stiffness 380; spatial fast 0.6 / 800; spatial slow 0.8 / 200; effects default 1.0 / 1600; effects fast 1.0 / 3800; effects slow 1.0 / 800.
  - Standard: spatial default 0.9 / 700; spatial fast 0.9 / 1400; spatial slow 0.9 / 300; effects sama dengan Expressive (1.0 / 1600, 3800, 800).
  — [MotionScheme.kt](https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/MotionScheme.kt) dan token gerak
- Aturan pemakaian: spec spatial untuk animasi yang mengubah bentuk/batas; spec effects untuk animasi non-spasial seperti warna/alpha. — [MotionScheme API](https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme)
- Shape morphing: tombol punya bentuk bulat (Full), kotak (Medium/Large/ExtraLarge sesuai ukuran), dan bentuk ditekan yang lebih kecil (Small/Medium/Large) sehingga bentuk berubah saat ditekan/dipilih; tombol terpilih (toggle) beralih antara bentuk bulat dan kotak. `MaterialShapes` menyediakan preset bentuk yang dapat morph. — token AndroidX tombol; [Androidify blog](https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html)

### Inferences
- Untuk UI padat/remote, gerak Standard (damping 0.9, tanpa pantulan besar) lebih tenang; Expressive (damping 0.6 pada spatial fast) lebih memantul dan disarankan resmi hanya untuk elemen menonjol/hero.

### Gaps
- Tidak ditemukan nilai ukuran/spesifikasi untuk button group, FAB menu, floating toolbar, loading indicator. Panduan kapan memakai tiap komponen tidak terbaca.

## 6. Density, grid 4/8dp, layout adaptif, dan kapan "besar" salah

### Takeaway
Sumber primer yang terbaca hanya memberi panduan adaptif (window size class, bukan ukuran fisik perangkat). Panduan resmi tentang grid 4/8dp, density compact, dan "kapan terlalu besar" tidak berhasil diambil.

### Cited Findings
- Jangan memakai nilai perangkat keras fisik untuk keputusan layout; gunakan metrik jendela (WindowManager) dan konversi ke window size class; untuk komposabel bukan-konten-level gunakan lebar yang benar-benar diberikan (`BoxWithConstraints`), bukan ukuran layar. — [Support different display sizes](https://developer.android.com/develop/ui/compose/layouts/adaptive/support-different-display-sizes)
- `currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true)` tersedia, dan `WindowSizeClass.isHeightAtLeastBreakpoint(HEIGHT_DP_MEDIUM_LOWER_BOUND)` dipakai untuk memutuskan menampilkan top app bar. — [Support different display sizes](https://developer.android.com/develop/ui/compose/layouts/adaptive/support-different-display-sizes)
- Untuk target Android 16 (API 36), sistem mengabaikan batasan orientasi/rasio/resizability pada perangkat dengan lebar terkecil >= 600dp. — [Support different display sizes](https://developer.android.com/develop/ui/compose/layouts/adaptive/support-different-display-sizes)
- Pemilihan navigasi: `NavigationBar` untuk perangkat compact dengan 5 tujuan atau kurang; `NavigationRail` untuk tablet kecil-menengah atau ponsel landscape; `NavigationDrawer` untuk tablet menengah-besar. — [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Dari nilai token (bukan pedoman): padding horizontal list item 16dp, padding tombol 16dp (S) hingga 24dp (M), jarak ikon-label 8dp, jarak vertikal list 8dp/10dp/12dp; semuanya kelipatan 2dp/4dp, konsisten dengan ritme 4dp/8dp, tetapi kelipatan itu tidak dinyatakan sebagai aturan di sumber yang terbaca. — ListTokens, ButtonXSmall..XLargeTokens

### Inferences
- "Besar salah" bila: tombol L/XL (96/136dp) dipakai untuk aksi rutin, chip lebih tinggi dari 32dp, list item satu baris melebihi 56dp, atau teks di atas ukuran body padahal bukan judul. Ini inferensi dari ukuran default, bukan pedoman eksplisit.

### Gaps
- Tidak ditemukan sumber resmi untuk: grid layout 4/8dp sebagai aturan; breakpoint window size class dalam dp (compact <600, medium 600-840, expanded >=840 adalah pengetahuan umum yang tidak dikutip di sesi ini, jangan dipakai tanpa verifikasi); batas minimum target sentuh 48dp pada halaman M3; panduan "density" M3 (-1/-2/-3) dan kapan memakai compact; pedoman Expressive resmi tentang kapan ukuran besar dianggap keliru.
- Disarankan pembaca/penulis laporan memverifikasi halaman m3.material.io (foundations/layout, components/buttons, styles/shape) dengan browser sebenarnya.
