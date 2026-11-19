# ADR 0009: Tema dua warna Konsep A (terang krem, graphite) dan kontras tinggi

Status: diterima (2026-11-19).

Konteks: pemilik memilih Konsep A "Perangkat" dengan dua warna (PRD-UIUX-v2 §3A). Nilai mockup awal gagal kontras pada label mono (terang 4,03), teks redup (2,61/3,00), placeholder (3,00/3,88), dan segitiga arah (terang 2,12).

Keputusan:
1. `Palette.LIGHT/DARK` diganti nilai Konsep A yang sudah dikoreksi; aksen utama netral (tinta), oranye hanya untuk Power dan LED. `ThemeMode.DARK` ditampilkan sebagai "Graphite". Bawaan tetap Sistem.
2. Token komponen taktil (bezel, sumur, OK, tombol, tuas, kolom, Power, LED, bayangan) dipisah dari `Scheme` ke `Tactile` + `TactilePalette` (agar tes palet lama tidak berubah bentuk) dan dibaca lewat `LocalTactile`.
3. Kontras tinggi (`HC_*`): `raised=false` → isi datar, batas tegas 2 dp, tanpa gradien/bayangan sebagai pembeda.
4. Koreksi nilai: teks redup terang #5C584F (5,38:1), placeholder terang #54504A, tanda arah terang #5C584F, teks redup graphite #8E8B84 (4,85:1), tanda arah graphite #8E8B84; LED terang #D9501C (3,3:1 dengan label teks tetap tampil). Ikon putih di atas oranye 3,03:1 (hanya ikon besar; teks kecil di atas oranye dilarang).
5. Tangga tonal Material diisi: `surfaceContainerLowest`=latar, `Low/Container`=surface, `High/Highest`=primaryContainer; `outlineVariant` = outline dengan alfa 0,45.

Verifikasi: `TactileTokensTest` (teks ≥4,5:1, tanda ≥3:1, empat palet, HC datar); mutan `tok-light-dim-contrast` dan `tok-hc-flat` tertangkap.

Batas: nilai belum diuji di perangkat; kontras LED/ikon Power di terang hanya 3,0-3,3:1 (komponen, bukan teks).
