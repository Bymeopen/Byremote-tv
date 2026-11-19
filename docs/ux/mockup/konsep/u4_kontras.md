# Kontras Konsep A (u4)

Rumus WCAG 2.x (luminans relatif). Nilai dari `DesignTokens.kt` (Palette + TactilePalette). Teks >=4,5:1; ikon/komponen >=3:1. Baris "tepi tombol/kolom vs latar" dengan batas 1,0 hanya informatif: bentuk tombol/kolom ditandai bibir bawah dan bayangan, bukan warna saja, dan setiap tombol memiliki label teks.


**Perbaikan tercatat:** lingkaran Power oranye (#D9501C) di atas kunci graphite (#393A3F) hanya 2,76:1 (<3:1) sebagai komponen. Diperbaiki dengan cincin tipis 2 px warna teks tombol (kx2) di sekeliling lingkaran Power pada layar Wizard IR (kedua tema); ikon putih di atas oranye tetap diukur terpisah. Semua pasangan lain lulus pada rancangan awal. Tidak ada teks kecil di atas oranye: label Kirim Power berada di atas tombol kunci, bukan di atas oranye.


## Tema terang


### Jenis TV (terendah dengan ambang >=3: 3.73:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Judul/teks ink di atas latar | #2B2924 | #E4E0D7 | 11.03 | 4.5 | LULUS |
| Subteks redup di kartu | #5C584F | #EFECE5 | 6.01 | 4.5 | LULUS |
| Teks kartu di kartu | #2B2924 | #EFECE5 | 12.32 | 4.5 | LULUS |
| Lencana teks (peringatan) di kartu | #8A5600 | #EFECE5 | 5.22 | 4.5 | LULUS |
| Tanda centang (ikon) di latar | #1B6E3A | #E4E0D7 | 4.78 | 3 | LULUS |
| Teks Lanjut di tombol utama | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Tepi radio/kartu terpilih | #7C786E | #EFECE5 | 3.73 | 3 | LULUS |
| Tepi kartu terpilih (ink) | #2B2924 | #EFECE5 | 12.32 | 3 | LULUS |
| Teks tombol/ tautan kaki | #2B2924 | #E4E0D7 | 11.03 | 4.5 | LULUS |
| Teks langkah (redup) di latar | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |

### Pengaturan (terendah dengan ambang >=3: 3.73:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Judul/label baris di kartu | #2B2924 | #EFECE5 | 12.32 | 4.5 | LULUS |
| Subteks redup di kartu | #5C584F | #EFECE5 | 6.01 | 4.5 | LULUS |
| Label seksi redup di latar | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |
| Segmen terpilih: teks | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Segmen tak terpilih: tepi | #7C786E | #EFECE5 | 3.73 | 3 | LULUS |
| Saklar mati: tepi/ibu jari | #7C786E | #EFECE5 | 3.73 | 3 | LULUS |
| Saklar hidup: trek vs kartu | #2B2924 | #EFECE5 | 12.32 | 3 | LULUS |
| Saklar hidup: ibu jari vs trek | #F4F1EA | #2B2924 | 12.88 | 3 | LULUS |
| Hapus semua pasangan: teks bahaya | #B3261E | #EFECE5 | 5.54 | 4.5 | LULUS |
| Hapus semua pasangan: tepi | #B3261E | #EFECE5 | 5.54 | 3 | LULUS |
| Panah > (ikon) | #5C584F | #EFECE5 | 6.01 | 3 | LULUS |

### Pencarian TV (terendah dengan ambang >=3: 4.37:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Pesan (redup) di latar | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |
| Judul di latar | #2B2924 | #E4E0D7 | 11.03 | 4.5 | LULUS |
| Teks tombol utama | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Teks tombol sekunder di atas kunci (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Teks tombol sekunder di atas kunci (bawah) | #2B2924 | #DEDACF | 10.40 | 4.5 | LULUS |
| Ikon TV di sumur (atas) | #5C584F | #CFCBC1 | 4.37 | 3 | LULUS |
| Ikon TV di sumur (bawah) | #5C584F | #E9E6DE | 5.68 | 3 | LULUS |
| Tepi tombol sekunder (kt vs bg) | #F4F1EA | #E4E0D7 | 1.17 | 1.0 | LULUS |

### Pairing (terendah dengan ambang >=3: 3.12:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Karakter kode di kolom | #2B2924 | #D6D2C8 | 9.63 | 4.5 | LULUS |
| Teks keypad di atas kunci (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Teks keypad di atas kunci (bawah) | #2B2924 | #DEDACF | 10.40 | 4.5 | LULUS |
| Teks Pasangkan di tombol utama | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Status mono di latar | #2B2924 | #E4E0D7 | 11.03 | 4.5 | LULUS |
| "3 dari 6" redup | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |
| LED status vs latar (komponen) | #D9501C | #E4E0D7 | 3.12 | 3 | LULUS |
| Kolom kode vs latar (komponen) | #D6D2C8 | #E4E0D7 | 1.15 | 1.0 | LULUS |
| Kolom aktif: kontur ink | #2B2924 | #E4E0D7 | 11.03 | 3 | LULUS |

### Touchpad (terendah dengan ambang >=3: 3.12:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Petunjuk di sumur (atas) | #2B2924 | #CFCBC1 | 8.97 | 4.5 | LULUS |
| Petunjuk di sumur (bawah) | #2B2924 | #E9E6DE | 11.65 | 4.5 | LULUS |
| Segitiga arah di sumur (atas) | #5C584F | #CFCBC1 | 4.37 | 3 | LULUS |
| Segitiga arah di sumur (bawah) | #5C584F | #E9E6DE | 5.68 | 3 | LULUS |
| Label tombol di kunci (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Label tombol di kunci (bawah) | #2B2924 | #DEDACF | 10.40 | 4.5 | LULUS |
| LED IR vs latar | #D9501C | #E4E0D7 | 3.12 | 3 | LULUS |
| Teks IR (mono) di latar | #2B2924 | #E4E0D7 | 11.03 | 4.5 | LULUS |

### Log sistem (terendah dengan ambang >=3: 3.73:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Teks pesan log di kartu | #2B2924 | #EFECE5 | 12.32 | 4.5 | LULUS |
| Waktu/kategori redup di kartu | #5C584F | #EFECE5 | 6.01 | 4.5 | LULUS |
| Tingkat PERINGATAN di kartu | #8A5600 | #EFECE5 | 5.22 | 4.5 | LULUS |
| Tingkat GALAT di kartu | #B3261E | #EFECE5 | 5.54 | 4.5 | LULUS |
| Teks Salin/Bagikan di kunci (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Teks Salin/Bagikan di kunci (bawah) | #2B2924 | #DEDACF | 10.40 | 4.5 | LULUS |
| Segmen terpilih: teks | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Segmen tak terpilih: tepi | #7C786E | #EFECE5 | 3.73 | 3 | LULUS |
| Catatan privasi redup di latar | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |

### Wizard IR (terendah dengan ambang >=3: 3.03:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Teks Kirim Power di kunci (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Teks Kirim Power di kunci (bawah) | #2B2924 | #DEDACF | 10.40 | 4.5 | LULUS |
| Ikon Power putih di oranye (atas) | #FFFFFF | #F26B35 | 3.03 | 3 | LULUS |
| Ikon Power putih di oranye (bawah) | #FFFFFF | #D9501C | 4.11 | 3 | LULUS |
| Cincin Power (kx2) vs kunci (komponen) | #4A463E | #F4F1EA | 8.32 | 3 | LULUS |
| Progres: segmen selesai vs latar | #2B2924 | #E4E0D7 | 11.03 | 3 | LULUS |
| Progres: tepi segmen kosong | #7C786E | #E4E0D7 | 3.34 | 3 | LULUS |
| Teks Berfungsi di tombol utama | #F4F1EA | #2B2924 | 12.88 | 4.5 | LULUS |
| Teks Tidak, coba kode lain (atas) | #2B2924 | #F4F1EA | 12.88 | 4.5 | LULUS |
| Instruksi redup di latar | #5C584F | #E4E0D7 | 5.38 | 4.5 | LULUS |
| LED vs sumur | #D9501C | #E9E6DE | 3.29 | 3 | LULUS |

## Tema graphite


### Jenis TV (terendah dengan ambang >=3: 3.20:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Judul/teks ink di atas latar | #E8E6E1 | #1E1F22 | 13.21 | 4.5 | LULUS |
| Subteks redup di kartu | #AAA7A0 | #26272B | 6.21 | 4.5 | LULUS |
| Teks kartu di kartu | #E8E6E1 | #26272B | 11.96 | 4.5 | LULUS |
| Lencana teks (peringatan) di kartu | #FFC857 | #26272B | 9.70 | 4.5 | LULUS |
| Tanda centang (ikon) di latar | #5BD98B | #1E1F22 | 9.22 | 3 | LULUS |
| Teks Lanjut di tombol utama | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Tepi radio/kartu terpilih | #77746E | #26272B | 3.20 | 3 | LULUS |
| Tepi kartu terpilih (ink) | #E8E6E1 | #26272B | 11.96 | 3 | LULUS |
| Teks tombol/ tautan kaki | #E8E6E1 | #1E1F22 | 13.21 | 4.5 | LULUS |
| Teks langkah (redup) di latar | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |

### Pengaturan (terendah dengan ambang >=3: 3.20:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Judul/label baris di kartu | #E8E6E1 | #26272B | 11.96 | 4.5 | LULUS |
| Subteks redup di kartu | #AAA7A0 | #26272B | 6.21 | 4.5 | LULUS |
| Label seksi redup di latar | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |
| Segmen terpilih: teks | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Segmen tak terpilih: tepi | #77746E | #26272B | 3.20 | 3 | LULUS |
| Saklar mati: tepi/ibu jari | #77746E | #26272B | 3.20 | 3 | LULUS |
| Saklar hidup: trek vs kartu | #E8E6E1 | #26272B | 11.96 | 3 | LULUS |
| Saklar hidup: ibu jari vs trek | #1E1F22 | #E8E6E1 | 13.21 | 3 | LULUS |
| Hapus semua pasangan: teks bahaya | #FF8A80 | #26272B | 6.54 | 4.5 | LULUS |
| Hapus semua pasangan: tepi | #FF8A80 | #26272B | 6.54 | 3 | LULUS |
| Panah > (ikon) | #AAA7A0 | #26272B | 6.21 | 3 | LULUS |

### Pencarian TV (terendah dengan ambang >=3: 3.99:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Pesan (redup) di latar | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |
| Judul di latar | #E8E6E1 | #1E1F22 | 13.21 | 4.5 | LULUS |
| Teks tombol utama | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Teks tombol sekunder di atas kunci (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Teks tombol sekunder di atas kunci (bawah) | #E8E6E1 | #2A2B2E | 11.35 | 4.5 | LULUS |
| Ikon TV di sumur (atas) | #8E8B84 | #18191B | 5.17 | 3 | LULUS |
| Ikon TV di sumur (bawah) | #8E8B84 | #2D2E32 | 3.99 | 3 | LULUS |
| Tepi tombol sekunder (kt vs bg) | #393A3F | #1E1F22 | 1.45 | 1.0 | LULUS |

### Pairing (terendah dengan ambang >=3: 5.77:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Karakter kode di kolom | #E8E6E1 | #151618 | 14.52 | 4.5 | LULUS |
| Teks keypad di atas kunci (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Teks keypad di atas kunci (bawah) | #E8E6E1 | #2A2B2E | 11.35 | 4.5 | LULUS |
| Teks Pasangkan di tombol utama | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Status mono di latar | #E8E6E1 | #1E1F22 | 13.21 | 4.5 | LULUS |
| "3 dari 6" redup | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |
| LED status vs latar (komponen) | #FF6A2B | #1E1F22 | 5.77 | 3 | LULUS |
| Kolom kode vs latar (komponen) | #151618 | #1E1F22 | 1.10 | 1.0 | LULUS |
| Kolom aktif: kontur ink | #E8E6E1 | #1E1F22 | 13.21 | 3 | LULUS |

### Touchpad (terendah dengan ambang >=3: 3.99:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Petunjuk di sumur (atas) | #E8E6E1 | #18191B | 14.10 | 4.5 | LULUS |
| Petunjuk di sumur (bawah) | #E8E6E1 | #2D2E32 | 10.87 | 4.5 | LULUS |
| Segitiga arah di sumur (atas) | #8E8B84 | #18191B | 5.17 | 3 | LULUS |
| Segitiga arah di sumur (bawah) | #8E8B84 | #2D2E32 | 3.99 | 3 | LULUS |
| Label tombol di kunci (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Label tombol di kunci (bawah) | #E8E6E1 | #2A2B2E | 11.35 | 4.5 | LULUS |
| LED IR vs latar | #FF6A2B | #1E1F22 | 5.77 | 3 | LULUS |
| Teks IR (mono) di latar | #E8E6E1 | #1E1F22 | 13.21 | 4.5 | LULUS |

### Log sistem (terendah dengan ambang >=3: 3.20:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Teks pesan log di kartu | #E8E6E1 | #26272B | 11.96 | 4.5 | LULUS |
| Waktu/kategori redup di kartu | #AAA7A0 | #26272B | 6.21 | 4.5 | LULUS |
| Tingkat PERINGATAN di kartu | #FFC857 | #26272B | 9.70 | 4.5 | LULUS |
| Tingkat GALAT di kartu | #FF8A80 | #26272B | 6.54 | 4.5 | LULUS |
| Teks Salin/Bagikan di kunci (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Teks Salin/Bagikan di kunci (bawah) | #E8E6E1 | #2A2B2E | 11.35 | 4.5 | LULUS |
| Segmen terpilih: teks | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Segmen tak terpilih: tepi | #77746E | #26272B | 3.20 | 3 | LULUS |
| Catatan privasi redup di latar | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |

### Wizard IR (terendah dengan ambang >=3: 3.03:1)

| Pasangan | Depan | Latar | Rasio | Min | Hasil |
|---|---|---|---|---|---|
| Teks Kirim Power di kunci (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Teks Kirim Power di kunci (bawah) | #E8E6E1 | #2A2B2E | 11.35 | 4.5 | LULUS |
| Ikon Power putih di oranye (atas) | #FFFFFF | #F26B35 | 3.03 | 3 | LULUS |
| Ikon Power putih di oranye (bawah) | #FFFFFF | #D9501C | 4.11 | 3 | LULUS |
| Cincin Power (kx2) vs kunci (komponen) | #CFCCC5 | #393A3F | 7.08 | 3 | LULUS |
| Progres: segmen selesai vs latar | #E8E6E1 | #1E1F22 | 13.21 | 3 | LULUS |
| Progres: tepi segmen kosong | #77746E | #1E1F22 | 3.54 | 3 | LULUS |
| Teks Berfungsi di tombol utama | #1E1F22 | #E8E6E1 | 13.21 | 4.5 | LULUS |
| Teks Tidak, coba kode lain (atas) | #E8E6E1 | #393A3F | 9.10 | 4.5 | LULUS |
| Instruksi redup di latar | #AAA7A0 | #1E1F22 | 6.86 | 4.5 | LULUS |
| LED vs sumur | #FF6A2B | #2D2E32 | 4.75 | 3 | LULUS |
