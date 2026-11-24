# Lima tema warna Byremote TV

Dokumen ini menjelaskan lima tema yang ditambahkan pada 24 November 2026: **Biru terang, Biru gelap, Krem, Zamrud, Senja**. Semua angka warna dan rasio kontras di bawah diekspor langsung dari kode (`controller/.../ui/Themes.kt`), bukan disalin dari mockup. Bagian bertanda **[Opini]** adalah penilaian saya, bukan data terukur.

## 1. Ringkasan

| Tema | Mode | Latar | Kartu | Aksen | Karakter |
|---|---|---|---|---|---|
| **Biru terang** (`BLUE_LIGHT`) | Terang | `#F2F3F5` | `#FFFFFF` | `#1B6EF3` | Bersih dan netral dengan aksen biru; paling dekat dengan gaya aplikasi pengaturan modern. |
| **Biru gelap** (`BLUE_DARK`) | Gelap | `#0E1014` | `#1A1D24` | `#5C9DFF` | Hitam kebiruan dengan kartu abu-biru gelap dan aksen biru muda; kedalaman dibuat oleh selisih nada, bukan bayangan. |
| **Krem** (`CREAM`) | Terang | `#E9E2D3` | `#F6F1E6` | `#B8431A` | Krem hangat dengan aksen terakota; paling dekat dengan nuansa remote fisik Konsep A (krem + tombol daya oranye). |
| **Zamrud** (`EMERALD`) | Terang | `#EBF3EE` | `#FFFFFF` | `#0B7F58` | Hijau kebiruan sejuk di atas latar putih kehijauan; terasa segar dan tenang. |
| **Senja** (`DUSK`) | Gelap | `#14111D` | `#211C30` | `#A98BFF` | Ungu tua keunguan dengan aksen lavender; paling ekspresif dari kelima tema. |

Tema yang sudah ada sebelumnya tetap tersedia: **Sistem** (mengikuti mode gelap sistem), **Terang** (krem Konsep A dengan tinta graphite) dan **Graphite** (gelap Konsep A). Sehingga pemilih tema berisi 8 pilihan. Mode **Kontras tinggi** bukan tema: ia sakelar terpisah di Pengaturan yang menimpa tema mana pun dengan palet hitam-putih berkontras AAA.

## 2. Cara kerja

- `ThemeMode` (`SettingsModel.kt`) memuat 8 nilai: `SYSTEM, LIGHT, DARK, BLUE_LIGHT, BLUE_DARK, CREAM, EMERALD, DUSK`. Pilihan disimpan sebagai nama enum di pengaturan lokal; nama yang tidak dikenal (mis. setelah penurunan versi) jatuh ke bawaan `SYSTEM`.
- `Themes.isDark(mode, systemDark)` menentukan terang/gelap: Biru terang, Krem, Zamrud = terang; Biru gelap, Senja = gelap; `SYSTEM` mengikuti sistem. Tema tidak ikut mode sistem, jadi memilih tema gelap di HP bermode terang tetap gelap.
- `Themes.scheme(...)` memberi `Scheme` (13 peran warna) yang diterjemahkan `ByremoteTheme` ke `ColorScheme` Material 3. Peran Material yang tidak ada di `Scheme` diturunkan darinya (tabel peran di bawah) agar tidak ada warna dasar Material (ungu) yang bocor (PRD §10.1).
- `Themes.tactile(...)` memberi palet **taktil** untuk komponen khas remote (cincin, tombol timbul, kolom ketik). Untuk lima tema baru palet ini **diturunkan otomatis** dari `Scheme` oleh `ThemePalettes.tactileFrom` (rumus di bagian 5); Power dan LED dipertahankan oranye.
- Sakelar **Kontras tinggi** mengabaikan tema: skema `PaletteHc` dan palet taktil datar dipakai.
- `ByremoteTheme` juga mengatur ikon status bar dan bilah navigasi (terang/gelap) menurut tema terpilih.
- Pemilih tema (`Secondary.kt`, `ThemePicker`) menampilkan dua kolom kotak berpratinjau tiga lingkaran (latar, permukaan, aksen); `SYSTEM` ditampilkan setengah terang setengah gelap.

### Peran warna dan pemakaiannya

| Peran | Fungsi | Dipetakan ke |
|---|---|---|
| `background` | Latar halaman | `background`; juga `surfaceVariant`, `surfaceDim`, `surfaceContainerLowest`, `errorContainer` |
| `onBackground` | Teks utama di atas latar | `onBackground` |
| `surface` | Kartu, panel bawah, kolom di atas latar | `surface`, `surfaceBright`, `surfaceContainerLow`, `surfaceContainer` |
| `onSurface` | Teks utama di atas kartu | `onSurface`; juga dipakai tinta tombol dan label OK |
| `onSurfaceVariant` | Teks sekunder (keterangan, label seksi, placeholder, panah) | `onSurfaceVariant`; dipakai pula untuk `textDim`, `arrow`, `fieldText` |
| `primary` | Aksen interaktif: tombol utama, sakelar ON, segmen terpilih, slider, tanda pilih | `primary`, `secondary`, `tertiary`, `surfaceTint` |
| `onPrimary` | Teks/ikon di atas aksen | `onPrimary` |
| `primaryContainer` | Kontainer aksen lembut dan permukaan menonjol | `primaryContainer`, `surfaceContainerHigh/Highest` |
| `onPrimaryContainer` | Teks di atas kontainer aksen | `onPrimaryContainer` |
| `error` | Galat dan tindakan berbahaya (mis. Hapus semua pasangan) | `error` |
| `success` | Status baik (chip, baris kesehatan) | status warna di luar Material |
| `warning` | Peringatan (chip kuning, baris kesehatan) | status warna di luar Material |
| `outline` | Garis tepi komponen, pembatas | `outline`; `outlineVariant` = outline 45% alfa |

## 3. Biru terang (Light blue) — `BLUE_LIGHT`

**Mode:** Terang. **Karakter:** Bersih dan netral dengan aksen biru; paling dekat dengan gaya aplikasi pengaturan modern.

**Tampilan:** Latar abu-biru sangat terang, kartu putih, satu aksen biru. Bezel dan tombol memakai nada abu dingin; bayangan lembut.

**Cocok untuk [Opini]:** Siang hari, layar terang, pengguna yang menyukai tampilan dingin dan rapi.

**Catatan penyesuaian:** Mockup memakai teks sekunder `#777C85` (3,78:1 pada latar, tidak lulus); di aplikasi dipertajam ke `#565C67` (6,06:1).

### Warna inti

| Peran | Hex |
|---|---|
| `background` | `#F2F3F5` |
| `onBackground` | `#141518` |
| `surface` | `#FFFFFF` |
| `onSurface` | `#141518` |
| `onSurfaceVariant` | `#565C67` |
| `primary` | `#1B6EF3` |
| `onPrimary` | `#FFFFFF` |
| `primaryContainer` | `#E8F1FE` |
| `onPrimaryContainer` | `#0B3D91` |
| `error` | `#B3261E` |
| `success` | `#1B6E3A` |
| `warning` | `#8A5600` |
| `outline` | `#747B88` |

### Warna taktil turunan

| Komponen | Warna | Hex |
|---|---|---|
| bezelTop/bezelBottom | Cincin D-pad: gradien tepi luar (atas→bawah) | `#F6F7F8` → `#DBDCDE` |
| bezelEdge | Bibir tepi cincin | `#BABBBD` |
| wellTop/wellBottom | Sumur di dalam cincin (cekung) | `#D7D8DA` → `#F5F6F8` |
| okTop/okBottom/okEdge | Tombol OK di tengah D-pad | `#FFFFFF` → `#E2E2E3` → `#B8B8B9` |
| keyTop/keyBottom/keyEdge | Tombol biasa (Kembali, Beranda, Menu, Suara, angka) | `#FFFFFF` → `#E7E7E7` → `#B8B8B9` |
| divider | Pemisah di panel bawah | `#CACBCD` |
| field | Kolom ketik | `#DBDCDE` |
| arrow | Segitiga arah D-pad | `#565C67` |
| tick | Garis skala di cincin | `#8E8F91` |
| powerTop | Tombol Power (tetap oranye di semua tema) | `#F26B35` |
| led | LED status (tetap oranye) | `#D9501C` |

### Kontras terukur (WCAG 2.x)

Ambang proyek: teks ≥ 4,5:1; komponen dan tanda ≥ 3:1.

| Pasangan | Rasio | Ambang | Hasil |
|---|---|---|---|
| Teks utama / latar | 16.44:1 | 4.5:1 | lulus |
| Teks utama / kartu | 18.26:1 | 4.5:1 | lulus |
| Teks sekunder / latar | 6.06:1 | 4.5:1 | lulus |
| Teks sekunder / kartu | 6.73:1 | 4.5:1 | lulus |
| Teks pada aksen (onPrimary / primary) | 4.59:1 | 4.5:1 | lulus |
| Aksen / latar | 4.14:1 | 3.0:1 | lulus |
| Aksen / kartu | 4.59:1 | 3.0:1 | lulus |
| Teks pada kontainer aksen | 8.82:1 | 4.5:1 | lulus |
| Label tombol / tombol (atas) | 18.26:1 | 4.5:1 | lulus |
| Panah / sumur (atas) | 4.72:1 | 3.0:1 | lulus |
| Garis tepi (outline) / latar | 3.84:1 | 3.0:1 | lulus |
| Galat / latar | 5.89:1 | 4.5:1 | lulus |
| Sukses / latar | 5.67:1 | 4.5:1 | lulus |
| Peringatan / latar | 5.54:1 | 4.5:1 | lulus |

## 4. Biru gelap (Dark blue) — `BLUE_DARK`

**Mode:** Gelap. **Karakter:** Hitam kebiruan dengan kartu abu-biru gelap dan aksen biru muda; kedalaman dibuat oleh selisih nada, bukan bayangan.

**Tampilan:** Latar hampir hitam, kartu sedikit lebih terang, aksen biru langit. Teks putih kebiruan.

**Cocok untuk [Opini]:** Malam atau ruangan gelap (TV sering ditonton dengan lampu redup).

**Catatan penyesuaian:** Aksen `#5C9DFF` dipasangkan dengan teks onPrimary gelap `#0A1A33`, bukan putih, supaya kontras tombol aksen tinggi.

### Warna inti

| Peran | Hex |
|---|---|
| `background` | `#0E1014` |
| `onBackground` | `#ECEEF3` |
| `surface` | `#1A1D24` |
| `onSurface` | `#ECEEF3` |
| `onSurfaceVariant` | `#9AA2B0` |
| `primary` | `#5C9DFF` |
| `onPrimary` | `#0A1A33` |
| `primaryContainer` | `#1B2A45` |
| `onPrimaryContainer` | `#D6E4FF` |
| `error` | `#FF8A80` |
| `success` | `#5BD98B` |
| `warning` | `#FFC857` |
| `outline` | `#6B7280` |

### Warna taktil turunan

| Komponen | Warna | Hex |
|---|---|---|
| bezelTop/bezelBottom | Cincin D-pad: gradien tepi luar (atas→bawah) | `#303339` → `#14161C` |
| bezelEdge | Bibir tepi cincin | `#07080A` |
| wellTop/wellBottom | Sumur di dalam cincin (cekung) | `#090A0D` → `#20232A` |
| okTop/okBottom/okEdge | Tombol OK di tengah D-pad | `#3A3C42` → `#171A20` → `#07080A` |
| keyTop/keyBottom/keyEdge | Tombol biasa (Kembali, Beranda, Menu, Suara, angka) | `#2C2F35` → `#181B21` → `#07080A` |
| divider | Pemisah di panel bawah | `#08090C` |
| field | Kolom ketik | `#090B0E` |
| arrow | Segitiga arah D-pad | `#9AA2B0` |
| tick | Garis skala di cincin | `#5B6069` |
| powerTop | Tombol Power (tetap oranye di semua tema) | `#F26B35` |
| led | LED status (tetap oranye) | `#FF6A2B` |

### Kontras terukur (WCAG 2.x)

Ambang proyek: teks ≥ 4,5:1; komponen dan tanda ≥ 3:1.

| Pasangan | Rasio | Ambang | Hasil |
|---|---|---|---|
| Teks utama / latar | 16.40:1 | 4.5:1 | lulus |
| Teks utama / kartu | 14.53:1 | 4.5:1 | lulus |
| Teks sekunder / latar | 7.41:1 | 4.5:1 | lulus |
| Teks sekunder / kartu | 6.56:1 | 4.5:1 | lulus |
| Teks pada aksen (onPrimary / primary) | 6.39:1 | 4.5:1 | lulus |
| Aksen / latar | 7.00:1 | 3.0:1 | lulus |
| Aksen / kartu | 6.20:1 | 3.0:1 | lulus |
| Teks pada kontainer aksen | 11.20:1 | 4.5:1 | lulus |
| Label tombol / tombol (atas) | 11.56:1 | 4.5:1 | lulus |
| Panah / sumur (atas) | 7.70:1 | 3.0:1 | lulus |
| Garis tepi (outline) / latar | 3.94:1 | 3.0:1 | lulus |
| Galat / latar | 8.34:1 | 4.5:1 | lulus |
| Sukses / latar | 10.65:1 | 4.5:1 | lulus |
| Peringatan / latar | 12.38:1 | 4.5:1 | lulus |

## 5. Krem (Cream) — `CREAM`

**Mode:** Terang. **Karakter:** Krem hangat dengan aksen terakota; paling dekat dengan nuansa remote fisik Konsep A (krem + tombol daya oranye).

**Tampilan:** Latar krem, kartu krem lebih terang, tinta cokelat hangat, aksen terakota. Bezel dan tombol timbul dengan sentuhan hangat.

**Cocok untuk [Opini]:** Pengguna yang menyukai tampilan hangat, nyaman di mata, tanpa putih menyilaukan.

**Catatan penyesuaian:** Aksen mockup `#D4582B` dengan teks putih hanya 4,02:1 (tidak lulus 4,5:1), jadi di aplikasi dipakai `#B8431A` (5,45:1).

### Warna inti

| Peran | Hex |
|---|---|
| `background` | `#E9E2D3` |
| `onBackground` | `#2A2620` |
| `surface` | `#F6F1E6` |
| `onSurface` | `#2A2620` |
| `onSurfaceVariant` | `#5B5141` |
| `primary` | `#B8431A` |
| `onPrimary` | `#FFFFFF` |
| `primaryContainer` | `#F4DFD3` |
| `onPrimaryContainer` | `#5A2008` |
| `error` | `#B3261E` |
| `success` | `#1B6E3A` |
| `warning` | `#8A5600` |
| `outline` | `#7F735E` |

### Warna taktil turunan

| Komponen | Warna | Hex |
|---|---|---|
| bezelTop/bezelBottom | Cincin D-pad: gradien tepi luar (atas→bawah) | `#F0ECE2` → `#D5CFC1` |
| bezelEdge | Bibir tepi cincin | `#B9B3A6` |
| wellTop/wellBottom | Sumur di dalam cincin (cekung) | `#D2CBBD` → `#EFEAE0` |
| okTop/okBottom/okEdge | Tombol OK di tengah D-pad | `#F9F6F0` → `#DDD8CE` → `#B8B4AA` |
| keyTop/keyBottom/keyEdge | Tombol biasa (Kembali, Beranda, Menu, Suara, angka) | `#F8F4EC` → `#E1DCD2` → `#B8B4AA` |
| divider | Pemisah di panel bawah | `#C6C0B2` |
| field | Kolom ketik | `#D5CFC1` |
| arrow | Segitiga arah D-pad | `#5B5141` |
| tick | Garis skala di cincin | `#938D82` |
| powerTop | Tombol Power (tetap oranye di semua tema) | `#F26B35` |
| led | LED status (tetap oranye) | `#D9501C` |

### Kontras terukur (WCAG 2.x)

Ambang proyek: teks ≥ 4,5:1; komponen dan tanda ≥ 3:1.

| Pasangan | Rasio | Ambang | Hasil |
|---|---|---|---|
| Teks utama / latar | 11.66:1 | 4.5:1 | lulus |
| Teks utama / kartu | 13.35:1 | 4.5:1 | lulus |
| Teks sekunder / latar | 6.04:1 | 4.5:1 | lulus |
| Teks sekunder / kartu | 6.91:1 | 4.5:1 | lulus |
| Teks pada aksen (onPrimary / primary) | 5.45:1 | 4.5:1 | lulus |
| Aksen / latar | 4.22:1 | 3.0:1 | lulus |
| Aksen / kartu | 4.84:1 | 3.0:1 | lulus |
| Teks pada kontainer aksen | 9.94:1 | 4.5:1 | lulus |
| Label tombol / tombol (atas) | 13.71:1 | 4.5:1 | lulus |
| Panah / sumur (atas) | 4.82:1 | 3.0:1 | lulus |
| Garis tepi (outline) / latar | 3.61:1 | 3.0:1 | lulus |
| Galat / latar | 5.07:1 | 4.5:1 | lulus |
| Sukses / latar | 4.88:1 | 4.5:1 | lulus |
| Peringatan / latar | 4.77:1 | 4.5:1 | lulus |

## 6. Zamrud (Emerald) — `EMERALD`

**Mode:** Terang. **Karakter:** Hijau kebiruan sejuk di atas latar putih kehijauan; terasa segar dan tenang.

**Tampilan:** Latar putih kehijauan, kartu putih, aksen hijau zamrud, teks hijau-hitam.

**Cocok untuk [Opini]:** Pengguna yang ingin aksen non-biru namun tetap terang dan bersih.

**Catatan penyesuaian:** Aksen mockup `#0E9F6E` dengan teks putih hanya 3,39:1 (tidak lulus 4,5:1), jadi di aplikasi dipakai `#0B7F58` (5,01:1).

### Warna inti

| Peran | Hex |
|---|---|
| `background` | `#EBF3EE` |
| `onBackground` | `#10201A` |
| `surface` | `#FFFFFF` |
| `onSurface` | `#10201A` |
| `onSurfaceVariant` | `#4A6054` |
| `primary` | `#0B7F58` |
| `onPrimary` | `#FFFFFF` |
| `primaryContainer` | `#DDF3E9` |
| `onPrimaryContainer` | `#053B28` |
| `error` | `#B3261E` |
| `success` | `#1B6E3A` |
| `warning` | `#8A5600` |
| `outline` | `#6E8277` |

### Warna taktil turunan

| Komponen | Warna | Hex |
|---|---|---|
| bezelTop/bezelBottom | Cincin D-pad: gradien tepi luar (atas→bawah) | `#F2F7F3` → `#D5DDD8` |
| bezelEdge | Bibir tepi cincin | `#B4BEB9` |
| wellTop/wellBottom | Sumur di dalam cincin (cekung) | `#D0D9D4` → `#F1F6F3` |
| okTop/okBottom/okEdge | Tombol OK di tengah D-pad | `#FFFFFF` → `#E2E4E3` → `#B7BCBA` |
| keyTop/keyBottom/keyEdge | Tombol biasa (Kembali, Beranda, Menu, Suara, angka) | `#FFFFFF` → `#E7E8E8` → `#B7BCBA` |
| divider | Pemisah di panel bawah | `#C3CDC7` |
| field | Kolom ketik | `#D5DDD8` |
| arrow | Segitiga arah D-pad | `#4A6054` |
| tick | Garis skala di cincin | `#88948E` |
| powerTop | Tombol Power (tetap oranye di semua tema) | `#F26B35` |
| led | LED status (tetap oranye) | `#D9501C` |

### Kontras terukur (WCAG 2.x)

Ambang proyek: teks ≥ 4,5:1; komponen dan tanda ≥ 3:1.

| Pasangan | Rasio | Ambang | Hasil |
|---|---|---|---|
| Teks utama / latar | 14.95:1 | 4.5:1 | lulus |
| Teks utama / kartu | 16.89:1 | 4.5:1 | lulus |
| Teks sekunder / latar | 6.01:1 | 4.5:1 | lulus |
| Teks sekunder / kartu | 6.79:1 | 4.5:1 | lulus |
| Teks pada aksen (onPrimary / primary) | 5.01:1 | 4.5:1 | lulus |
| Aksen / latar | 4.44:1 | 3.0:1 | lulus |
| Aksen / kartu | 5.01:1 | 3.0:1 | lulus |
| Teks pada kontainer aksen | 10.87:1 | 4.5:1 | lulus |
| Label tombol / tombol (atas) | 16.89:1 | 4.5:1 | lulus |
| Panah / sumur (atas) | 4.71:1 | 3.0:1 | lulus |
| Garis tepi (outline) / latar | 3.63:1 | 3.0:1 | lulus |
| Galat / latar | 5.79:1 | 4.5:1 | lulus |
| Sukses / latar | 5.57:1 | 4.5:1 | lulus |
| Peringatan / latar | 5.45:1 | 4.5:1 | lulus |

## 7. Senja (Dusk) — `DUSK`

**Mode:** Gelap. **Karakter:** Ungu tua keunguan dengan aksen lavender; paling ekspresif dari kelima tema.

**Tampilan:** Latar ungu sangat gelap, kartu ungu gelap, aksen lavender, teks putih keunguan.

**Cocok untuk [Opini]:** Malam hari, pengguna yang ingin tema gelap non-biru dan non-abu.

**Catatan penyesuaian:** Aksen `#A98BFF` dengan onPrimary gelap `#1D0F44`; warna sukses/peringatan tetap hijau/kuning standar agar maknanya tidak berubah.

### Warna inti

| Peran | Hex |
|---|---|
| `background` | `#14111D` |
| `onBackground` | `#F0EBFA` |
| `surface` | `#211C30` |
| `onSurface` | `#F0EBFA` |
| `onSurfaceVariant` | `#A59CBF` |
| `primary` | `#A98BFF` |
| `onPrimary` | `#1D0F44` |
| `primaryContainer` | `#2E2548` |
| `onPrimaryContainer` | `#E6DCFF` |
| `error` | `#FF8A93` |
| `success` | `#5BD98B` |
| `warning` | `#FFC857` |
| `outline` | `#70688A` |

### Warna taktil turunan

| Komponen | Warna | Hex |
|---|---|---|
| bezelTop/bezelBottom | Cincin D-pad: gradien tepi luar (atas→bawah) | `#373244` → `#1A1626` |
| bezelEdge | Bibir tepi cincin | `#0A080E` |
| wellTop/wellBottom | Sumur di dalam cincin (cekung) | `#0D0B12` → `#272236` |
| okTop/okBottom/okEdge | Tombol OK di tengah D-pad | `#403B4C` → `#1D192B` → `#0A080E` |
| keyTop/keyBottom/keyEdge | Tombol biasa (Kembali, Beranda, Menu, Suara, angka) | `#322E40` → `#1F1A2D` → `#0A080E` |
| divider | Pemisah di panel bawah | `#0C0A11` |
| field | Kolom ketik | `#0E0B14` |
| arrow | Segitiga arah D-pad | `#A59CBF` |
| tick | Garis skala di cincin | `#635D76` |
| powerTop | Tombol Power (tetap oranye di semua tema) | `#F26B35` |
| led | LED status (tetap oranye) | `#FF6A2B` |

### Kontras terukur (WCAG 2.x)

Ambang proyek: teks ≥ 4,5:1; komponen dan tanda ≥ 3:1.

| Pasangan | Rasio | Ambang | Hasil |
|---|---|---|---|
| Teks utama / latar | 15.93:1 | 4.5:1 | lulus |
| Teks utama / kartu | 14.11:1 | 4.5:1 | lulus |
| Teks sekunder / latar | 7.19:1 | 4.5:1 | lulus |
| Teks sekunder / kartu | 6.37:1 | 4.5:1 | lulus |
| Teks pada aksen (onPrimary / primary) | 6.50:1 | 4.5:1 | lulus |
| Aksen / latar | 6.94:1 | 3.0:1 | lulus |
| Aksen / kartu | 6.14:1 | 3.0:1 | lulus |
| Teks pada kontainer aksen | 10.88:1 | 4.5:1 | lulus |
| Label tombol / tombol (atas) | 11.23:1 | 4.5:1 | lulus |
| Panah / sumur (atas) | 7.55:1 | 3.0:1 | lulus |
| Garis tepi (outline) / latar | 3.58:1 | 3.0:1 | lulus |
| Galat / latar | 8.25:1 | 4.5:1 | lulus |
| Sukses / latar | 10.41:1 | 4.5:1 | lulus |
| Peringatan / latar | 12.11:1 | 4.5:1 | lulus |

## 8. Perbandingan lintas tema

| Tema | Mode | Aksen | Teks sekunder / latar | Aksen / latar | Teks pada aksen |
|---|---|---|---|---|---|
| Biru terang | Terang | `#1B6EF3` | 6.06:1 | 4.14:1 | 4.59:1 |
| Biru gelap | Gelap | `#5C9DFF` | 7.41:1 | 7.00:1 | 6.39:1 |
| Krem | Terang | `#B8431A` | 6.04:1 | 4.22:1 | 5.45:1 |
| Zamrud | Terang | `#0B7F58` | 6.01:1 | 4.44:1 | 5.01:1 |
| Senja | Gelap | `#A98BFF` | 7.19:1 | 6.94:1 | 6.50:1 |

## 9. Rumus warna taktil turunan

`mix(a, b, t)` = campuran linier per kanal RGB, `t`=0 → `a`, `t`=1 → `b`. `g` = latar, `s` = kartu, `ink` = `onBackground`, `W`/`B` = putih/hitam.

| Komponen | Tema terang | Tema gelap |
|---|---|---|
| bezelTop | mix(g, W, 0,35) | mix(s, W, 0,10) |
| bezelBottom | mix(g, ink, 0,10) | mix(g, s, 0,50) |
| bezelEdge | mix(g, ink, 0,25) | mix(g, B, 0,50) |
| wellTop / wellBottom | mix(g, ink, 0,12) / mix(g, W, 0,30) | mix(g, B, 0,35) / mix(s, W, 0,03) |
| okTop / okBottom | mix(s, W, 0,40) / mix(s, ink, 0,12) | mix(s, W, 0,14) / mix(s, B, 0,10) |
| keyTop / keyBottom | mix(s, W, 0,25) / mix(s, ink, 0,10) | mix(s, W, 0,08) / mix(s, B, 0,06) |
| keyEdge / okEdge | mix(s, ink, 0,30) | mix(g, B, 0,50) |
| divider | mix(g, ink, 0,18) | mix(g, B, 0,40) |
| field | mix(g, ink, 0,10) | mix(g, B, 0,30) |
| tick | mix(g, ink, 0,45) | mix(onSurfaceVariant, g, 0,45) |
| teks tombol / OK | onSurface | onSurface |
| panah, placeholder, teks redup | onSurfaceVariant | onSurfaceVariant |
| bayangan dan sorot | dari palet Terang Konsep A | dari palet Graphite Konsep A |

## 10. Aksesibilitas dan batasan

- **Kontras:** semua pasangan teks dan komponen di atas diuji otomatis (`ThemesTest`); tes gagal bila ada yang di bawah ambang. Saya memverifikasi bahwa tes itu menangkap pelanggaran dengan sengaja merusak satu warna.
- **Warna bukan satu-satunya penanda:** pilihan tema ditandai garis tebal dan centang, bukan hanya warna; sakelar menampilkan posisi bulatan; status koneksi punya teks.
- **Kontras tinggi** tetap menimpa semua tema untuk pengguna yang memerlukannya.
- **Belum teruji:** (a) tampilan di HP dan panel layar sungguhan (render yang saya lihat berasal dari Robolectric), (b) simulasi buta warna, (c) tema pada TalkBack dan skala font ekstrem di layar Pengaturan baru, (d) tabel peran Material tidak dipakai semua oleh komponen; hanya yang dipakai aplikasi yang diverifikasi lewat render Remote dan Pengaturan.
- **Layout Pengaturan** masih komponen lama; hanya warna tema yang diterapkan, bukan kotak ikon per baris pada mockup.

## 11. Menambah tema baru

1. Tambah nilai pada `ThemeMode` (`SettingsModel.kt`).
2. Tambah `Scheme` di `ThemePalettes` (`Themes.kt`) dan, untuk tema berikutnya, panggil `tactileFrom(skema, gelap)` untuk palet taktilnya.
3. Daftarkan di `Themes.isDark`, `Themes.scheme`, dan `Themes.tactile` (kompiler memaksa `when` lengkap).
4. Tambah string nama di `scripts/gen-strings.py` (ID dan EN), jalankan skrip untuk menghasilkan `strings.xml`, lalu tambahkan nama ke `themeName` di `Secondary.kt`.
5. Jalankan `./gradlew test`: `ThemesTest` memeriksa kontras dan pemetaan terang/gelap tema baru secara otomatis; tes pemilih tema memaksa tema baru punya nama.
6. Render layar Remote dan Pengaturan untuk memeriksa tampilannya.

## 12. Berkas terkait

- `controller/src/main/kotlin/id/byremote/tv/controller/ui/Themes.kt` dan `SettingsModel.kt`
- `app/src/main/kotlin/id/byremote/tv/ui/theme/Theme.kt` (penerapan tema, ikon status bar)
- `app/src/main/kotlin/id/byremote/tv/ui/screens/Secondary.kt` (pemilih tema)
- `controller/src/test/.../ThemesTest.kt` dan `app/src/test/.../PowerAndScreensTest.kt` (tes)
- `docs/ux/mockup/tema/` (mockup asal, `README.md`)
