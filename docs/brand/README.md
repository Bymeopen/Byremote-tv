# Identitas visual Byremote TV

**Konsep:** D-pad datar bergaris tepi: empat segmen melengkung berujung lurus mengelilingi tombol bulat oranye berisi segitiga putar, di atas latar krem. Warna rata tanpa gradien: segmen mengikuti tombol warna remote TV (atas biru `#3A7BFF`, kanan kuning `#FFC93C`, bawah hijau `#2BB673`, kiri merah `#EF4B3E`), tombol tengah graphite `#26272B` dengan segitiga putar putih, latar krem `#F4F1EA`. Versi palet sebelumnya (krem+oranye) dinilai terlalu abu-abu; alternatif palet ada di `konsep/warna.png`. Arah desain berasal dari permintaan pemilik (D-pad empat segmen di sekeliling tombol tengah); gambar acuan karya pihak lain tidak ditiru, bentuknya digambar sendiri. Tidak berafiliasi dengan merek TV atau pembuat ponsel mana pun; D-pad adalah simbol umum remote.

| Berkas | Isi |
|---|---|
| `icon.svg` | Master ikon (kanvas 108, tanpa topeng) |
| `icon-512.png` | Ikon toko 512×512, latar penuh tanpa sudut membulat (syarat Play Console) |
| `konsep/` | Eksplorasi sebelum arah dipilih (huruf b, siluet remote); tidak dipakai |
| `preview.png` | Pratinjau: tiga bentuk topeng adaptif, ikon bertema, ukuran nyata, ikon kecil |

## Aset Android (dihasilkan `scripts/gen-icons.py`, jangan diedit tangan)
- Peluncur adaptif: `mipmap-anydpi/ic_launcher.xml` dan `ic_launcher_round.xml` (latar, depan, monokrom untuk ikon bertema Android 13+). Isi berada dalam zona aman 66 dp (diuji `IconsTest`).
- `drawable/ic_stat_remote.xml`: ikon notifikasi dan ubin Pengaturan Cepat (monokrom 24 dp).
- `drawable/ic_action_{vol_up,vol_down,play_pause,disconnect}.xml`: ikon tombol aksi notifikasi.
- `AppLogo` (`ui/components/Components.kt`): logo di layar Tentang dari lapisan latar+depan yang sama.

## Mengubah ikon
Ubah geometri di `scripts/gen-icons.py`, jalankan `python3 scripts/gen-icons.py`, lalu `./gradlew test`. `python3 scripts/gen-icons.py --check` gagal bila berkas di repositori berbeda dari hasil skrip. Untuk memperbarui `icon-512.png`, render `icon.svg` pada 512×512 (Chromium).
