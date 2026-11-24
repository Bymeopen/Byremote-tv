# Mockup Pengaturan: gaya kartu berikon, enam tema

Sumber: `pengaturan.html` (satu berkas, tema dipilih lewat `#nama` di URL). Render: Chromium, lebar 437 dp, skala 2×; PNG per tema panjang penuh dan satu lembar perbandingan `pengaturan_semua_tema.png`.
Isi baris, urutan, dan teks diambil dari layar Pengaturan yang ada (`strings.xml`), bukan karangan. Gaya diturunkan dari analisis tangkapan layar referensi (warna terukur dari piksel; ukuran font dan radius perkiraan). Hanya pola desain yang dipakai: tidak ada aset, ikon, atau nama dari aplikasi referensi.

Catatan: font di mockup adalah Inter hanya untuk render. Aplikasi memakai font sistem (ADR 0008); menyertakan Inter menambah ukuran APK dan belum diputuskan. Ikon di mockup berupa gambar garis sederhana; implementasi memakai set ikon proyek.

## Pola bersama
Kartu `radius 26 dp` di atas latar tonal, margin 16 dp; baris tinggi ≥64 dp; kotak ikon 36 dp radius 12 dp dengan gradien vertikal tipis per kategori; pembatas tipis dimulai setelah ikon; satu aksen interaktif (toggle ON, label seksi, tab aktif); judul halaman 31 sp bold rapat; kontrol segmen untuk pilihan 2-3 opsi; tooltip/snackbar kapsul.

## Token per tema
| Tema | Latar | Kartu | Teks | Teks 2 | Aksen | Catatan |
|---|---|---|---|---|---|---|
| Terang (biru) | `#F2F3F5` | `#FFFFFF` | `#141518` | `#777C85` | `#1B6EF3` | Mengikuti referensi terukur |
| Gelap (biru) | `#0E1014` | `#1A1D24` | `#ECEEF3` | `#9AA2B0` | `#5C9DFF` | Tanpa bayangan, kedalaman dari nada |
| Krem terakota | `#E9E2D3` | `#F6F1E6` | `#2A2620` | `#7B705E` | `#D4582B` | Selaras Konsep A (krem + oranye tombol daya); bayangan timbul |
| Zamrud | `#EBF3EE` | `#FFFFFF` | `#10201A` | `#5E7468` | `#0E9F6E` | Terang, aksen hijau |
| Senja ungu | `#14111D` | `#211C30` | `#F0EBFA` | `#A59CBF` | `#A98BFF` | Gelap, aksen ungu |
| Kontras tinggi | `#FFFFFF` | `#FFFFFF` | `#000000` | `#262626` | `#0033CC` | Garis hitam 2 dp, tanpa bayangan, ikon satu warna pekat |

## Temuan kontras yang harus dijaga saat diimplementasikan
- Referensi memakai teks sekunder `#777C85` (3,78:1 pada latar, 4,19:1 pada putih) dan lintasan toggle OFF `#D3D7DE` (1,44:1): keduanya di bawah ambang WCAG. Di mockup ini teks 2 dan lintasan OFF sudah dipertajam di tema gelap dan kontras tinggi; tema terang/krem/zamrud perlu diperiksa dengan `scripts` kontras (Palette/Contrast di `DesignTokens`) sebelum dipakai: target teks ≥4,5:1 dan komponen ≥3:1.
- Tema kontras tinggi mengganti lintasan toggle dengan garis tepi hitam supaya status tetap terbaca.

## Belum diputuskan
Berapa tema yang dikirim, nama final, dan apakah daftar Tema di Pengaturan (kini Sistem/Terang/Graphite) bertambah. Menambah tema memengaruhi token (`Palette`), uji kontras, dan label.

## Status penerapan (24 November 2026)
Lima tema (Biru terang, Biru gelap, Krem, Zamrud, Senja) sudah masuk aplikasi sebagai pilihan tambahan di Pengaturan, di samping Sistem, Terang, dan Graphite yang sudah ada. Tema kontras tinggi tidak dijadikan tema: kontras tinggi tetap sakelar terpisah yang menimpa tema mana pun.
- Kode: `controller/.../ui/Themes.kt` (skema Material + palet taktil turunan), `ThemeMode` bertambah, `ByremoteTheme` memakai `Themes`, pemilih tema di `Secondary.kt`.
- Yang diterapkan hanya WARNA tema. Tata letak baris Pengaturan (kotak ikon berwarna per baris) pada mockup belum diterapkan; layar Pengaturan masih memakai komponen yang ada.
- Nilai tema di aplikasi sedikit lebih gelap daripada mockup pada aksen terang (Krem `#B8431A`, Zamrud `#0B7F58`) dan teks sekunder, supaya lulus kontras (`ThemesTest`).
