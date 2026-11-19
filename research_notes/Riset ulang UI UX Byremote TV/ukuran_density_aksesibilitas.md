# Ukuran target sentuh, density, skala font, aksesibilitas Android, dan keseimbangan "ringkas-modern" vs "mudah disentuh"

Catatan: halaman spesifikasi komponen m3.material.io (button, list, switch, top app bar) dan Apple HIG dirender JavaScript sehingga isinya TIDAK terambil; angka tinggi komponen M3 dan 44pt Apple tidak dikutip sebagai fakta bersumber (lihat Gaps).

## 1. Batas keras vs rekomendasi lunak untuk ukuran sentuh; bisakah visual lebih kecil dari area sentuh?

### Takeaway
Tidak ada "hukum" yang mengikat untuk aplikasi Android; 48dp (Google/Material) adalah pedoman aksesibilitas, WCAG 2.2 AA hanya 24x24 CSS px (dengan pengecualian spasi), 44px adalah AAA. Visual boleh lebih kecil dari area sentuh: Compose melebarkan area sentuh dan `minimumInteractiveComponentSize` menyisakan ruang layout 48dp sementara gambar tetap kecil.

### Cited Findings
- Android: elemen interaktif sebaiknya berukuran "at least 48dp" lebar dan tinggi, dipisah "8dp of space or more"; ada kasus tombol sangat kecil dan berdekatan yang tak bisa diperbesar tanpa tumpang tindih — [Android Accessibility Help](https://support.google.com/accessibility/android/answer/7101858)
- Dokumentasi Compose: "set the minimum size to 48dp"; Checkbox/RadioButton/Switch/Slider/Surface menetapkan ukuran minimum ini secara internal, hanya bila komponen dapat menerima aksi (mis. `onCheckedChange` non-null) — [Compose API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)
- Bila composable clickable lebih kecil dari minimum, Compose tetap memperbesar area sentuh ke luar batas composable; namun untuk mencegah tumpang tindih antar area sentuh, gunakan ukuran minimum yang cukup (`sizeIn(48.dp)`) — [Compose API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)
- "If the element must keep a smaller visible size, use the `minimumInteractiveComponentSize` modifier": mencadangkan minimal 48dp ruang layout per dimensi dan memusatkan elemen, sehingga elemen sekitar bergeser memberi ruang; modifier ini tidak memperluas touch target sendiri, ia menyisakan ruang untuk perluasan; ditaruh sebelum modifier ukuran — [Compose API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)
- Contoh bawaan: `Button` MinHeight 36dp + padding vertikal 8dp = 48dp — [Codelab Compose accessibility](https://developer.android.com/codelabs/jetpack-compose-accessibility)
- Codelab: Accessibility Scanner mencari masalah seperti ukuran touch target tetapi "doesn't catch all issues", uji manual tetap wajib — [Codelab](https://developer.android.com/codelabs/jetpack-compose-accessibility)
- WCAG 2.2 SC 2.5.8 Target Size (Minimum), Level AA: target pointer minimal 24x24 CSS px; pengecualian: Spacing (lingkaran 24px di tengah target tidak memotong target lain), Equivalent, Inline, User agent control, Essential — [W3C Understanding 2.5.8](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html)
- WCAG SC 2.5.5 Target Size (Enhanced), Level AAA: 44x44 CSS px, dengan pengecualian equivalent/inline/user agent/essential — [W3C Understanding 2.5.5](https://www.w3.org/WAI/WCAG22/Understanding/target-size-enhanced.html)
- NN/g: target minimal 1cm x 1cm (0.4in) sebagai ukuran fisik, bukan piksel; ujung jari ~1.6-2cm, area dampak jempol rata-rata ~2.5cm; jarak sekitar 2mm antar target lazim direkomendasikan tetapi tidak mengompensasi target terlalu kecil; CTA utama pantas lebih besar (tombol search/scan Target ~2cm x 2cm), konteks bergerak dan pengguna anak/lansia butuh lebih besar — [NN/g Touch Target Size](https://www.nngroup.com/articles/touch-target-size/)

### Inferences
- Hierarki: WCAG 24px (lantai hukum/AA) < 44px (AAA, juga angka Apple yang belum bisa diverifikasi di sini) < 48dp (pedoman Android). Untuk Android, target praktis adalah 48dp area sentuh, bukan 48dp visual.
- Ikon/kontrol visual 24-40dp dengan area sentuh 48dp adalah pola resmi, bukan pelanggaran. Yang dihindari: dua area 48dp saling tumpang tindih (jarak antar pusat < 48dp).
- Tombol remote TV yang sering ditekan berulang (volume, D-pad) layak lebih besar dari lantai karena NN/g menyebut konteks penggunaan dan kebutuhan CTA.

### Gaps
- Kutipan langsung Apple HIG 44x44pt gagal diambil (halaman JS). Angka 44pt hanya dari instruksi tugas, belum diverifikasi di sini.
- Tidak ditemukan sumber yang menyatakan 48dp "wajib" secara hukum untuk app Android; hanya pedoman Google dan acuan WCAG.

## 2. Rentang tinggi tombol/list item/switch/top bar (Google Settings/Home/Keep, Material default)

### Takeaway
Hanya sebagian kecil terverifikasi: Button Material default 36dp konten + 8dp padding = 48dp area. Angka tinggi list item, switch, top bar, dan ukuran aplikasi Google tidak berhasil diambil dari sumber primer.

### Cited Findings
- Button Compose: MinHeight 36dp + padding vertikal 8dp = 48dp — [Codelab](https://developer.android.com/codelabs/jetpack-compose-accessibility)
- Skala tipografi M3 default (ukuran/line-height sp): bodyLarge 16/24, bodyMedium 14/20, bodySmall 12/16, titleLarge 22/28, titleMedium 16/24, titleSmall 14/20, labelLarge 14/20, labelMedium 12/16, labelSmall 11/16, headlineSmall 24/32 — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Skala bentuk M3 contoh: extraSmall 4dp, small 8dp, medium 12dp, large 16dp, extraLarge 24dp; `Card` memakai shape medium — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Tidak semua 15 gaya tipografi dibutuhkan; contoh Reply memakai set 5 ukuran — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
- Sumber menyatakan NavigationBar untuk perangkat compact dengan 5 destinasi atau kurang — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)

### Inferences
- Pola "visual ~40dp, area 48dp" ada di Material sendiri (mis. Button 36dp+padding), jadi tombol visual lebih ramping dari 48dp itu normal.
- Teks body 14sp/16sp dengan line-height 20/24 adalah default Material; memakai teks di atas ini untuk isi umum akan terasa "besar".

### Gaps
- Tinggi spesifik list item (56/72/88dp), switch (track), top app bar (64dp), tombol 40dp: halaman M3 tidak terbaca; JANGAN dikutip dari catatan ini. Perlu pengukuran langsung (mis. baca source `material3` di GitHub androidx atau cek di Layout Inspector pada Settings/Home/Keep).
- Ukuran aktual di aplikasi Google Settings/Home/Keep: tidak ditemukan sumber.

## 3. Kepadatan informasi dan whitespace vs persepsi "modern" vs "besar"

### Takeaway
Tidak ada sumber yang saya ambil yang secara langsung mengukur persepsi "jadul vs modern"; yang terverifikasi adalah prinsip bahwa ukuran dan spasi harus seimbang dan bahwa hierarki bisa dibuat dengan warna/bobot, bukan hanya ukuran/border.

### Cited Findings
- NN/g: ukuran dan spasi bekerja bersama; spasi tidak mengompensasi target yang terlalu kecil — [NN/g](https://www.nngroup.com/articles/touch-target-size/)
- Android: gunakan isyarat selain warna (bentuk, ukuran, teks, pola, haptik) untuk membedakan elemen — [Android accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles)
- Material 3: emphasis dibuat lewat kombinasi warna surface/surface-variant dengan on-surface/on-surface-variant dan lewat bobot font; elevasi utama lewat tonal overlay, bukan hanya bayangan — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
- WCAG 1.4.11: border kontrol hanya wajib 3:1 bila kontrol tidak punya cara visual lain untuk dikenali (mis. teks/ikon berkontras cukup) — [W3C Understanding 1.4.11](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html)

### Inferences
- Border tebal pada semua tombol tidak diwajibkan oleh WCAG bila ada label teks/ikon berkontras; membedakan tombol lewat tonal fill (container color) dan hierarki emphasis (filled/tonal/text) memenuhi tujuan tanpa border berat. Ini inferensi dari sumber di atas, bukan klaim riset langsung.
- Penyebab kesan "jadul dan besar" yang masuk akal: tinggi tombol/baris melebihi default, padding seragam besar, border tebal seragam (tak ada hierarki), teks body di atas 14-16sp. Perlu validasi lewat sumber NN/g/Baymard yang tidak sempat diambil.

### Gaps
- Tidak ada kutipan NN/g, Baymard, atau Material tentang density dan whitespace terhadap persepsi "modern"; tidak diambil. Perlu pencarian lanjut.
- Tidak ada data bahwa border tebal = "jadul"; hanya inferensi.

## 4. Remote/kontroler di ponsel: jangkauan jempol, zona nyaman, tombol di bawah

### Takeaway
Satu-tangan/jempol umum, dan aksi sering dipakai sebaiknya di zona mudah dijangkau; tombol primer pantas lebih besar daripada lantai minimum.

### Cited Findings
- Riset Steven Hoober (via Smashing): 49% orang memegang ponsel satu tangan dengan jempol; peta jangkauan membagi area mudah/sulit/menengah dijangkau; aturan umum artikel: "keep frequently used links in the easy-to-reach zone", contoh menu bawah Airbnb. Artikel tidak mengaitkan "aksi sering di bawah" langsung ke Hoober — [Smashing Magazine](https://www.smashingmagazine.com/2016/09/the-thumb-zone-designing-for-mobile-users/)
- NN/g: CTA primer layak target lebih besar (~2cm); target yang dipakai sambil bergerak butuh ruang kesalahan lebih besar — [NN/g](https://www.nngroup.com/articles/touch-target-size/)

### Inferences
- Untuk remote TV: D-pad/volume/power di bawah-tengah layar, dipakai tanpa melihat; tombol berulang (volume, channel) sebaiknya lebih besar dan berjarak (>= 8dp) agar tidak salah tekan.
- Data 49% berasal dari 2013-an (artikel 2016); layar ponsel kini lebih besar, jadi proporsi dan zona kemungkinan bergeser (tidak terverifikasi).

### Gaps
- Angka zona jempol per ukuran layar modern dan sumber primer Hoober tidak diambil.

## 5. Penskalaan font, display size, kontras

### Takeaway
Android 14 mendukung font hingga 200% dengan kurva nonlinear; teks wajib sp, tetapi jangan memakai sp untuk padding/tinggi; kontras WCAG 4.5:1 teks normal, 3:1 teks besar dan komponen non-teks.

### Cited Findings
- Android 14: font scaling hingga 200%; kurva nonlinear agar teks besar tidak tumbuh sama cepat dengan teks kecil, menjaga hierarki proporsional dan mengurangi teks terpotong — [Android 14 features](https://developer.android.com/about/versions/14/features)
- Jika memakai sp, peningkatan ini otomatis; tetap uji dengan font maksimum 200% (Settings > Accessibility > Display size and text > Font size) — [Android 14 features](https://developer.android.com/about/versions/14/features)
- "Don't use sp units for padding or define view heights assuming implicit padding": dengan skala nonlinear, 4sp + 20sp mungkin tidak sama dengan 24sp — [Android 14 features](https://developer.android.com/about/versions/14/features)
- Jangan hardcode rumus dengan `Configuration.fontScale` atau `DisplayMetrics.scaledDensity`; `fontScale` hanya informasional; gunakan `TypedValue.applyDimension()` / `deriveDimension()` — [Android 14 features](https://developer.android.com/about/versions/14/features)
- `lineHeight` harus dalam sp agar ikut skala, jika tidak teks tampak sempit — [Android 14 features](https://developer.android.com/about/versions/14/features)
- WCAG 1.4.3 (AA): teks 4.5:1; teks besar (>=18pt atau >=14pt bold, ~24px / 18.5px) 3:1; ambang tidak dibulatkan; teks komponen nonaktif dikecualikan — [W3C Understanding 1.4.3](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)
- WCAG 1.4.11 (AA): komponen UI dan objek grafis yang dibutuhkan 3:1 terhadap warna sekitar; komponen inaktif dikecualikan — [W3C Understanding 1.4.11](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html)
- Palet tonal M3 dirancang memenuhi kontras bila memakai pasangan peran yang benar (on-primary di atas primary, dst.); mencampur peran (mis. primaryContainer di atas tertiaryContainer) menghasilkan kontras buruk — [Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)

### Inferences
- Karena tinggi kontrol dalam dp tidak ikut skala, pada fontScale 2.0 teks di dalam tombol tinggi tetap harus muat: gunakan `heightIn(min=...)` bukan `height(...)` tetap, dan izinkan baris membungkus.
- Label teks pada tombol remote kecil sebaiknya diuji pada 200% atau diganti ikon dengan contentDescription.

### Gaps
- Nilai pasti fontScale yang dipakai pengaturan sistem ("hingga 2.0") dan batas display size besar (densityDpi): tidak diambil dari sumber; "200%" hanya dari halaman Android 14.
- Perilaku layar kecil (mis. 360x640dp) dan display size terbesar tidak ditemukan sumbernya.

## 6. Pengujian ukuran di Compose (preview multi-fontScale, Robolectric)

### Takeaway
Sumber resmi yang terambil hanya mendukung uji manual dengan TalkBack/Accessibility Scanner dan font 200%; halaman uji Compose resmi dan dokumen preview fontScale gagal diambil (404).

### Cited Findings
- Uji manual dengan TalkBack dan layanan lain (mis. Switch Access); Accessibility Scanner untuk ukuran touch target, bukan pengganti uji manual — [Codelab](https://developer.android.com/codelabs/jetpack-compose-accessibility)
- Uji dengan font maksimum 200% di pengaturan perangkat — [Android 14 features](https://developer.android.com/about/versions/14/features)

### Inferences
- Pengetahuan umum (tidak diverifikasi di sini): `@Preview(fontScale = 2.0f)`, `@PreviewFontScale`, dan `enableAccessibilityChecks()` di Compose test ada; verifikasi via dokumentasi sebelum dipakai.

### Gaps
- URL developer.android.com/develop/ui/compose/testing/accessibility mengembalikan 404; tidak ada sumber terverifikasi untuk preview multi-fontScale, Robolectric dengan `@Config(qualifiers = "...")`/fontScale, atau ATF checks di Compose. Perlu pencarian lanjut (Context7 untuk androidx compose bisa dipakai).
