# Review lanjutan: tema warna dan ikon (sejak fa63c81)

Reviewer independen, hanya baca. Kode sumber tidak diubah, tidak ada commit/push. Kontras dihitung dengan skrip WCAG 2.x sendiri (bukan memakai `Contrast` proyek), hasil dicocokkan ulang dengan dokumen.

Status tingkat: kritis / penting / minor. Status bukti: V = diverifikasi (baca kode / hitung / jalankan), D = dugaan.

## Ringkasan
Tidak ada temuan kritis. Angka dan rumus di `docs/ux/TEMA.md` benar-benar sama dengan kode (diperiksa otomatis, lihat bagian Dokumen). Masalah nyata ada di tiga tempat: (1) tombol teks di dialog gagal kontras 4,5:1 pada tiga tema terang baru, (2) pemilih tema memotong/memecah kata di layar 320 dp dan font besar, dan (3) `window_bg` memang tidak sama dengan palet seperti yang diklaim komentarnya sehingga ada kilatan saat start. `gen-icons.py --check` benar sinkron untuk berkas yang dihasilkan, tetapi tidak dipasang di CI.

Tes: `ThemesTest` 7/7, `IconsTest` 4/4, `SecondaryScreensTest` 41/41 lulus (dari berkas hasil tes). Catatan: `./gradlew test` saya sendiri gagal di tengah jalan dengan "Storage ... already registered" dan `NoSuchFileException ... in-progress-results-generic.bin`. Itu tabrakan karena ada build Gradle lain berjalan bersamaan di direktori build yang sama (daemon "3 busy"), bukan cacat kode. Hasil XML di atas adalah yang terakhir ditulis; saya tidak bisa menjamin semuanya dari satu run bersih. `python3 scripts/gen-icons.py --check` OK; `gen-strings.py --check` OK.

## Temuan

### 1. [penting, V hitung + baca kode] Tombol teks dialog gagal kontras pada tema terang baru
- Bukti: `Theme.kt:51` memetakan `surfaceContainerHigh = primaryContainer`. `AlertDialog` Material3 memakai `surfaceContainerHigh` sebagai latar, dan `TextButton` bawaan berwarna `primary`. Dialog ada di `Secondary.kt:296-301` (Hapus semua pasangan; tombol "Batal" tanpa warna eksplisit), `Secondary.kt:371`, `LogScreen.kt:121`, `ShortcutsScreen.kt:84,91`, `Onboarding.kt:221,327`.
- Hitungan primary / primaryContainer (ambang teks 4,5): BLUE_LIGHT 4,03; CREAM 4,24; EMERALD 4,31 (GAGAL). BLUE_DARK 5,28, DUSK 5,31 lulus. Tema lama Terang 12,88 (karena aksen = tinta), jadi ini regresi khas tema baru.
- Skenario: pengguna memilih Biru terang, membuka Pengaturan, Hapus semua pasangan; tombol "Batal" (labelLarge 13 sp) berkontras 4,03:1, di bawah standar proyek (`Contrast.TEXT_MIN`). Tidak ada tes yang menyentuh pasangan ini (`ThemesTest` hanya menguji `onPrimaryContainer/primaryContainer`).
- Saran: set `AlertDialog(containerColor = surface)` atau pakai `onPrimaryContainer` untuk tombol; tambahkan pasangan `primary/primaryContainer` ke `ThemesTest`.

### 2. [penting, V hitung kasar dari kode; D untuk lebar teks persis] ThemeChip memecah kata di 320 dp dan di font besar
- `Secondary.kt:222-236`. Lebar di layar 320 dp: 320 - 32 (padding Scaffold, `Scaffold.kt:37`) - 32 (padding GroupCard) = 256; tiap kotak (256-8)/2 = 124 dp. Dikurangi padding 16, swatch 44, jarak 8: sisa teks 56 dp bila tidak terpilih, dan hanya 30 dp bila terpilih (centang 18 dp + 1 jarak 8 dp ikut). `maxLines = 2` tanpa `overflow` dan tanpa pemecah baris yang aman.
- Skenario: di layar 320 dp, memilih "Zamrud" atau "Biru terang" membuat lebar teks turun dari 56 ke 30 dp, sehingga kata "Zamrud" (kira-kira 45 dp di 13 sp, estimasi) pecah di tengah kata dan baris bergeser saat dipilih (layout melompat). Di skala font 2x ("Graphite", "Biru terang") kata tidak muat di 56 dp dan terpotong tanpa elipsis karena batas 2 baris. Tidak ada tes lebar sempit atau font besar untuk ThemePicker (dokumen §10 mengakui "belum teruji" untuk skala font ekstrem).
- Saran: satu kolom bila lebar < ~360 dp atau fontScale > 1,3; atau pindahkan centang ke atas swatch / ganti jadi tumpukan vertikal; tambahkan tes `SizeMatrixTest` untuk layar Pengaturan.

### 3. [penting, V baca kode] `window_bg` tidak sama dengan palet; komentarnya salah; kilatan saat cold start
- `res/values/colors.xml:3-4` berkomentar "Sama dengan Palette.LIGHT.background" tetapi nilainya `#F6F8FB`, sedangkan `Palette.LIGHT.background = #E4E0D7` (`DesignTokens.kt:97`). `values-night/colors.xml:4` `#0F1014` vs `Palette.DARK.background = #1E1F22`. Ini sisa dari palet lama.
- Skenario: tema Graphite/Senja dipilih pada ponsel bermode terang. Jendela dasar (dan pelat splash Android 12+, yang memakai windowBackground) putih kebiruan `#F6F8FB` sampai frame Compose pertama; mata melihat kilatan putih sebelum layar gelap. Sebaliknya tema Krem di ponsel gelap kilat gelap. Dengan tema Sistem pun warnanya tidak sama dengan latar Krem/Graphite (kilat berganti nada).
- Karena tema sekarang dipilih lepas dari mode sistem (fitur baru), masalahnya jadi nyata; tidak mungkin diperbaiki hanya dengan `values-night` (windowBackground bergantung mode sistem, bukan tema aplikasi). Opsi: samakan minimal dengan Palette (perbaiki angka), atau `windowSplashScreenBackground` netral, atau buat jendela dasar transparan dan biarkan Compose yang menggambar.

### 4. [penting, V baca kode] `gen-icons.py --check` tidak dipasang di CI atau tes
- `grep` seluruh repo: `.github/workflows/ci.yml:21` hanya menjalankan `gen-strings.py --check`; `gen-icons.py` tidak dipanggil dari `ci.yml`, `scripts/*.sh`, maupun Gradle. Dokumen `docs/brand/README.md` menyebut `--check` sebagai pengaman, tetapi hanya berjalan bila orang ingat menjalankannya.
- Skenario: seseorang mengedit `ic_launcher_foreground.xml` tangan (header "jangan diedit tangan" mudah diabaikan) dan `IconsTest` tetap lulus selama warna dan zona aman benar; berkas menyimpang dari skrip tanpa ada yang tahu.
- Selain itu `--check` hanya membandingkan 11 berkas teks dalam `OUT`; `docs/brand/icon-512.png` dan `preview.png` (biner, dibuat manual) tidak tercakup, jadi bisa usang terhadap `icon.svg`. Saat ini keduanya satu commit (1ad7d02) dengan skrip, jadi masih sinkron (V).
- Saran: tambah langkah CI `python3 scripts/gen-icons.py --check` dan tes di `scripts/test-scripts.sh`.

### 5. [minor, V baca kode] Komentar dan docstring usang pada ikon
- `scripts/gen-icons.py:5`: "...datar dengan garis tepi graphite di atas latar krem." Desain sekarang latar hampir hitam `#15161A`, segmen krem, garis tepi sewarna latar (baris 21-23 skrip sendiri, `docs/brand/README.md`). Docstring bertentangan dengan kodenya sendiri.
- `gen-icons.py:69` `K = 24/108*1.55`, variabel `K` tidak dipakai di mana pun (V: tidak ada rujukan). Kode mati.
- `AppLogo` (`Components.kt:400`) berkomentar benar. `docs/ux/RISET-GABUNGAN.md` dan ADR 0009 berbicara palet "dua warna", tapi itu catatan historis (ADR); dokumen `PRD-UIUX-v2`/`AGENT_PROMPT_UIUX_v2.md:68` masih menulis "opsi Terang/Graphite/Sistem" padahal sekarang 8 tema (V grep). Minor, tetapi dokumen acuan itu tidak menyebut TEMA.md.

### 6. [minor, V hitung] Garis tepi kolom ketik saat fokus di bawah 3:1 pada Krem dan Zamrud
- `KeyboardSheet.kt:176-181`: `focusedBorderColor = colorScheme.outline` di atas isi `tactile.field`. Hasil: CREAM 2,99:1, EMERALD 2,96:1 (di bawah 3:1 untuk indikator fokus); BLUE_LIGHT 3,10 lulus tipis; gelap 3,75-4,08. `ThemesTest` menguji `outline/ground`, bukan `outline/field`, jadi lolos. Kolom tak-fokus berbatas transparan, sehingga penanda fokus hanya garis ini (plus kursor primary 3,5:1 pada terang).

### 7. [minor, V hitung] Tombol bahaya tonal pada Krem di atas latar
- `Components.kt:286-288` `DangerAction`: konten `error` di atas `error@14%`. Hitung: CREAM di atas background 4,10:1 (gagal 4,5), di atas surface 4,66 lulus. Tema lama Terang juga gagal (4,44 di surface, 4,01 di background), jadi ini bukan regresi murni. `DangerAction` dipakai di `Secondary.kt:294` pada latar halaman (bukan kartu), jadi kasus Krem dan Terang nyata. Teks 13 sp Medium.

### 8. [minor, V hitung] Kontras komponen lain yang tidak diuji
- Batas kotak tema tak terpilih (`outlineVariant` = outline 45%) terhadap surface: 1,64-1,75:1 di semua tema. Kotak tak terpilih hampir tanpa bingkai; yang menjaga keterbacaan hanya swatch dan teks, jadi tidak melanggar teks, tetapi tampak "melayang".
- Bulatan sakelar mati (`outline`) di atas trek (`surfaceContainerHighest` = primaryContainer): BLUE_DARK 2,97; DUSK 2,74 (<3). Tema Graphite lama 2,44, jadi bukan regresi. Batas trek (`outline` vs surface) 3,17-4,26 lulus.
- Pembatas `Divider` (outline 40%) 1,56-1,62 di semua tema, tema lama sama.
- Lulus (dihitung, semua tema): error/success/warning di atas surface (>=5,2), `onSurface` dan `onSurfaceVariant` di atas primaryContainer (>=4,72, terendah Graphite lama), snackbar (`inverseSurface`=onSurface, `inverseOnSurface`=surface; >=12,3), `onError/error`, slider aktif vs nonaktif (>=4,0).
- Teks `onSurfaceVariant` di atas `tactile.field` dan sumur: >=4,7.

### 9. [minor, V baca kode] Pemetaan peran Material sengaja sederhana tetapi punya efek samping
- `Theme.kt:44-53`: `surfaceVariant = background`, `errorContainer = background`, `surfaceContainer = surface`. Menu tarik-turun (`DropdownMenu`, `Secondary.kt:361`) memakai `surfaceContainer` = warna kartu yang ada di bawahnya, sehingga tepi menu hanya dibedakan bayangan; dialog/sheet memakai `surfaceContainerHigh`/`Low`. `scrim = Color.Black` aman. Tidak ada warna ungu bawaan Material yang bocor: semua peran yang saya periksa terisi. `secondary`/`tertiary` = primary membuat chip filter/tab yang kelak dipakai tidak berbeda dari tombol utama (hanya catatan).

### 10. [minor, V baca kode] Aksesibilitas ThemePicker
- `Secondary.kt:228`: `Role.RadioButton` + `selectable` bagus, `Modifier.selectable` menyampaikan status terpilih (tes `assertIsSelected` lulus), centang `contentDescription = null` benar. Kekurangan: kolom `ThemePicker` (`:210`) tidak memakai `Modifier.selectableGroup()`, sehingga TalkBack tidak mengumumkan "1 dari 8" dan tidak menganggapnya satu kelompok radio. Swatch tanpa deskripsi, wajar karena nama tema ada di teks.
- Saat Kontras tinggi aktif, pemilih tema tetap interaktif tetapi tidak berefek (`Themes.scheme` mengembalikan HC lebih dulu). Pengguna memilih Senja, tampilan tidak berubah. Perlu catatan atau menonaktifkan pemilih.
- RTL (D): swatch digambar dengan koordinat absolut (`Canvas`), jadi urutan bulatan tidak dibalik; harmless. Baris dan centang mengikuti layout. Tidak ada tes RTL.

### 11. [minor, V baca kode] Ikon status bar dan edge-to-edge
- `Theme.kt:89-93` mengubah `isAppearanceLightStatusBars` dan `...NavigationBars` mengikuti tema terpilih, bukan sistem: benar untuk tema eksplisit (Graphite di ponsel terang tidak lagi gelap-di-atas-gelap). `MainActivity.kt:33` memanggil `enableEdgeToEdge()` (gaya auto, ikut sistem) sebelum Compose; SideEffect menimpanya setelah komposisi pertama. Jadi ada satu-dua frame di awal dengan ikon sesuai sistem (kilatan kecil, D; terkait temuan 3).
- Tema SYSTEM saat sistem berganti mode gelap: `MainActivity` tidak mendeklarasikan `configChanges` (V: manifest tanpa `configChanges`), jadi activity dibuat ulang dan `isSystemInDarkTheme` dihitung ulang; berjalan benar. Android 15+: bilah status transparan penuh, scrim bilah navigasi dipilih sistem menurut flag terang/gelap yang sama, konsisten. Tidak ada kode yang membaca `statusBarColor` (yang di-nonaktifkan di API 35). Tidak ditemukan bug.
- Dialog/ModalBottomSheet memakai jendela sendiri dan tidak terkena SideEffect; ikon bilah di jendela itu ikut tema jendela dasar (sistem). D, tidak diverifikasi di perangkat.

### 12. [minor, V baca kode] Persistensi enum tanpa tes
- `SettingsStore.kt:18-19`: `enumOf` mencari nama, jatuh ke bawaan bila tidak ada, sesuai klaim dokumen (nama tak dikenal jatuh ke `SYSTEM`). Kode benar. Tetapi `SettingsStoreTest.kt` tidak menguji tema sama sekali (hanya pintasan dan verboseLog); klaim ini tak terlindungi tes. Skenario regresi: seseorang mengganti `enumOf` memakai `valueOf` dan aplikasi crash pada nilai lama.

### 13. [minor, D] Ikon peluncur dan monokrom
- Geometri diperiksa dari XML: batas luar 30,5 + setengah garis 2,1 = 32,6 dp < 33 dp (zona aman 66 dp) dan `IconsTest` menguji dengan toleransi 0,5 dp; jarak aman tipis tetapi benar. Lapisan monokrom: lubang segitiga lewat `fillType="evenOdd"` pada satu path berisi lingkaran + segitiga (benar, lingkaran jari-jari 15,6, segitiga di dalamnya); celah antara segmen (tepi dalam 21-2,1=18,9) dan cincin 15,6 adalah 3,3 dp. `fillType` dan `strokeLineJoin` didukung sejak API 24, `minSdk = 28`, tidak ada gradien: aman di API 28-33. Lapisan `<monochrome>` hanya dipakai Android 13+; di bawah itu memakai latar+depan biasa.
- Tebal segmen krem yang terlihat hanya ~5,3 dp dari 108 (selisih jari-jari 9,5 dikurangi garis 4,2): pada ukuran launcher 48 dp kira-kira 2,4 px, tipis tetapi terbaca di `docs/brand/preview.png` (saya lihat gambarnya). Preferensi desain, bukan bug.
- Ikon status kecil `ic_stat_remote.xml`: lubang segitiga skala 0,36 sekitar 4,3 dp dari 24 dp, di status bar 16-18 dp jadi ~3 px; terbaca. Ikon notifikasi di API 28: `setSmallIcon` dengan vektor didukung sejak API 21 (render di sisi sistem), `evenOdd` API 24, jadi valid di API 28 (bukan hanya 34) (V baca kode; tidak dijalankan di API 28). Aksi notifikasi memakai `Icon.createWithResource` dan ikonnya hanya tampil di API <31; di 31+ ikon aksi tidak ditampilkan sistem (perilaku sistem), jadi `ic_action_*` hanya berguna di API 28-30.
- `IconsTest` jalan hanya di `sdk = [34]` (V `@Config(sdk=[34])`), tidak menguji API 28, jadi klaim "valid di 28" tidak dijaga tes.
- Ubin Pengaturan Cepat memakai `ic_stat_remote` lewat `android:icon` (`AndroidManifest.xml:58`); ikon putih monokrom sesuai syarat. `ic_launcher.xml` drawable lama dihapus, manifest memakai `@mipmap/ic_launcher` dan `_round` dengan XML identik; tidak ada sisa rujukan ke `@drawable/ic_launcher` (V grep).
- `AppLogo` (`Components.kt:402-411`): memotong tengah 72/108 lalu membulatkan 24%; dekoratif (contentDescription null) benar. Di tema gelap latar logo `#15161A` nyaris sama dengan latar halaman (Graphite `#1E1F22`, Biru gelap `#0E1014`), sehingga yang terlihat hanya busur krem tanpa kotak (estetika, minor).
- Ukuran APK: perubahan ikon hanya vektor XML kecil, tidak ada PNG baru di `res`; tidak menjalankan `check-apk-size.sh` (D).

## Dokumen: klaim angka dan rumus
Diperiksa dengan skrip (porting `mix`, `tactileFrom`, dan rasio):
- Semua heksa tabel "Warna inti" dan "Warna taktil turunan" lima tema cocok dengan kode. Heksa yang tidak ada di kode (`#777C85`, `#0E9F6E`, `#D4582B`, `#D9501C`) hanya muncul di catatan "mockup memakai ... " atau warna Power; bukan salah angka.
- Semua rasio pada tabel "Kontras terukur" (14 baris x 5 tema) dan §8 "Perbandingan lintas tema" sama sampai 2 desimal dengan hitungan saya.
- Tabel rumus §9 cocok dengan `tactileFrom` (terang dan gelap).
- Klaim "Saya memverifikasi bahwa tes itu menangkap pelanggaran dengan sengaja merusak satu warna" tidak bisa saya buktikan dari repo (tidak ada jejak). Klaim "nama tak dikenal jatuh ke SYSTEM" benar di kode tetapi tidak dites (temuan 12).
- §10 butir (d) jujur bahwa tabel peran Material tidak semua dipakai; temuan 1, 6, 7, 8 menunjukkan pasangan di luar yang diuji `ThemesTest`.
- Judul: "lima tema ditambahkan 24 November 2026" tanggal tidak bisa saya cocokkan dengan riwayat git (D); tidak penting.

## Hal yang diperiksa dan bersih
- `Themes.isDark/scheme/tactile` memakai `when` lengkap; `ThemesTest` memeriksa konsistensi gelap/terang, HC menimpa semua tema, dan palet unik.
- Pemetaan `toMaterial` mengisi semua peran warna yang saya bandingkan dengan `ColorScheme` Material 3 (tidak ada sisa warna dasar ungu).
- `ThemeChip`: area sentuh minimal 48 dp (`Sizes.MIN_TOUCH`), status terpilih dan nama tersedia untuk TalkBack, tes tema memilih tiap tema dan mempertahankan pengaturan lain.
- `ic_stat_remote`/`ic_action_*` tidak kosong, kode `ConnectionService` memakai id yang ada.

## Prioritas perbaikan yang disarankan
1. Dialog `containerColor` atau warna tombol teks (temuan 1) dan tambah pasangan ke `ThemesTest`.
2. Perbaiki ThemePicker untuk 320 dp dan font besar (temuan 2) dengan tes `SizeMatrixTest`.
3. Samakan `window_bg` atau netralkan splash (temuan 3) dan koreksi komentarnya.
4. Pasang `gen-icons.py --check` di CI (temuan 4); rapikan docstring dan variabel `K` (temuan 5).
5. Tes persistensi tema dan nama tak dikenal (temuan 12); `selectableGroup` dan penanganan HC pada pemilih (temuan 10).
