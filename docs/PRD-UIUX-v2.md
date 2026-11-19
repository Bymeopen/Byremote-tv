# PRD: Perbaikan UI/UX Byremote TV (Fase 1) dan Rencana Fase 2

Status: draf untuk persetujuan pemilik; arah visual **Konsep A "Perangkat"** dipilih pemilik pada 2026-11-19 dengan dua warna (terang dan graphite). Tanggal: 2026-11-19. Pelengkap `docs/PRD.md` (fungsional) dan ADR 0006 (keputusan UX pemilik). Dasar bukti: `docs/ux/RISET-GABUNGAN.md` (bagian A audit internal dan pedoman Material 3, bagian B riset dunia).

Aturan membaca: setiap persyaratan memuat sumber bukti. Label **[B]** = fakta bersumber (kode repo file:baris, token AndroidX, dokumentasi, WCAG), **[U]** = hasil ukur dari tangkapan layar (galat ±5%), **[H]** = hipotesis yang harus divalidasi, bukan fakta. Semua angka rancangan (hex, dp, sp) adalah titik awal dan **belum diuji kontras maupun di perangkat**.

## 1. Latar dan masalah

Pengguna menilai tampilan "jelek, jadul, tidak modern, besar-besar, tidak ideal". Audit menemukan ini satu masalah sistem desain, bukan dua:

| Gejala | Akar penyebab | Bukti |
|---|---|---|
| Terlihat seperti wireframe | Tangga tonal M3 dihapus; `surfaceContainer*` = surface, `outlineVariant` = outline. Kontras antar lapisan 1,09-1,21:1, hanya garis 1-2 dp yang memisahkan elemen. ±22 kotak berborder di layar Remote | [B] `Theme.kt:41,45,47-48`; hitungan audit |
| Semua elemen sama berat | Tiga ukuran huruf (22/16/14 sp), semua label Bold, subjudul sama besar dengan judul | [B] `Theme.kt:52-63` |
| Bentuk monoton | Semua `Shapes` = 16 dp | [B] `Theme.kt:65-71` |
| Besar | Tombol/baris terukur ±55 dp padahal minimum sentuh 48 dp; D-pad 405 dp (93% lebar); 51-55% tinggi layar Remote berisi kontrol selain D-pad | [U] layar; [B] `Dpad.kt:69` |
| Berat dan kaku | 29 `SecondaryAction` (OutlinedButton) vs 17 `PrimaryAction`; tombol navigasi dan pilihan opsi berupa tombol outline selebar layar | [B] hitungan audit |
| Tidak jelas | Ikon touchpad hanya persegi kosong; teks penjelas permanen; Beranda/Suara pudar pada mode IR tanpa penjelasan | [B] `Icons.kt:32`; [U] |

Keterbatasan bukti: halaman resmi m3.material.io tidak terbaca (angka M3 dari token AndroidX cabang `androidx-main`, 2026-11-19); ukuran/tipografi/warna aplikasi pesaing tidak terdokumentasi sehingga tidak dipakai sebagai angka; peringkat dampak adalah penilaian visual, bukan uji pengguna.

## 2. Tujuan dan non-tujuan

Tujuan Fase 1:
1. Hierarki visual jelas dengan kedalaman tonal, tanpa bergantung pada border.
2. Kerapatan seimbang: layar Remote memberi D-pad dan kontrol utama porsi terbesar; target sentuh tetap ≥48 dp.
3. Tipografi, bentuk, dan komponen konsisten di seluruh layar.
4. Tidak menurunkan aksesibilitas (kontras, TalkBack, font 200%).

Non-tujuan Fase 1: perubahan protokol/saluran, fitur baru, ganti pustaka UI, adopsi komponen Material 3 Expressive, tema ikon baru dari pustaka besar (PRD melarang dependensi ikon besar).

## 3. Prinsip desain

1. **Satu permukaan utama, sedikit label.** Aksi yang sering dipakai terlihat; sisanya di lapisan kedua [B] tren pengurangan tombol pada remote modern, LG AI Magic Remote (Red Dot 2025) mempertahankan interaksi inti tetap familiar.
2. **Kedalaman dari nada, bukan garis.** Container tonal + `outlineVariant` tipis; `outline` penuh hanya untuk fokus dan kolom input [B] token M3.
3. **Visual ringkas, sentuh tetap 48 dp.** Tinggi visual boleh 40-44 dp dengan area sentuh 48 dp (`minimumInteractiveComponentSize`/padding sentuh); jarak antar-target ≥8 dp [B] Android Accessibility Help, dokumentasi Compose.
4. **Gerak tenang.** Remote dipakai dalam ruang gelap berulang kali; pakai `MotionScheme` standar, bukan Expressive [H] inferensi desain, dokumentasi menyebut Expressive untuk elemen hero.
5. **Jujur soal status kanal.** Tombol yang tidak tersedia di kanal aktif ditandai dengan alasan, bukan sekadar pudar; IR ditampilkan sebagai kirim-tanpa-konfirmasi.

## 3A. Arah visual terpilih: Konsep A "Perangkat" (dua warna)

Keputusan pemilik (2026-11-19): konsep A dari tiga arah yang diajukan (A Perangkat, B Tipografi tajam, C Dial), ditambah varian kedua graphite (abu gelap). Mockup ada di `docs/ux/mockup/konsep/` (`konsep_A_terang.png`, `konsep_A_graphite.png`, `konsep_A_dua_warna.png`, sumber `dir2.html`). Alasan pemilik: konsep dinilai bagus dan tidak generik; riset menunjukkan pola cincin/clickpad diakui pada remote fisik modern [B] (Red Dot: Siri Remote, LG Magic Remote). Manfaat bagi pengguna Byremote belum terbukti [H].

**Ide:** layar Remote meniru objek remote fisik matte: cincin dengan tanda tick, tombol OK timbul, tombol bertekstur dengan bayangan bawah, tuas volume satu bilah, LED status, satu aksen oranye (Power dan LED). Label memakai font mono kapital; judul TV dan teks isi memakai sans.

**Palet** (titik awal dari mockup; belum diuji di perangkat):

| Peran | Terang | Graphite |
|---|---|---|
| Latar | #E4E0D7 | #1E1F22 |
| Teks utama | #2B2924 | #E8E6E1 |
| Label mono | #6F6B62 | #8D8A83 |
| Cincin (bezel) atas→bawah | #F2EFE8→#D3CFC5, tepi #BDB8AC | #3C3D42→#2A2B2E, tepi #101113 |
| Sumur cincin | #CFCBC1→#E9E6DE | #18191B→#2D2E32 |
| Tombol OK atas→bawah, tepi | #FBF9F4→#DAD6CC, #B9B4A8 | #44454A→#2E2F33, #111214 |
| Tombol biasa atas→bawah, tepi | #F4F1EA→#DEDACF, #B9B4A8 | #393A3F→#2A2B2E, #111214 |
| Teks tombol | #4A463E | #C9C6BE |
| Pemisah tuas | #C9C4B8 | #141517 |
| Kolom ketik | #D6D2C8 | #151618 |
| Teks redup (Angka/Media/Aplikasi) | #8F8A7E | #6B6963 |
| Aksen Power atas→bawah, tepi | #F26B35→#D9501C, #A83A12 | sama, tepi #7A2A0A |
| LED status | #FF6A2B | #FF6A2B |

**Hasil hitung kontras pada mockup** (WCAG, dihitung dengan skrip; syarat teks 4,5:1, komponen/ikon 3:1):

| Pasangan | Terang | Graphite | Status |
|---|---|---|---|
| Teks utama / latar | 11,03 | 13,21 | lulus |
| Label tombol / tombol | 8,32 | 6,65 | lulus |
| Teks OK / tombol OK | 13,81 | 7,67 | lulus |
| Label mono kecil / latar | 4,03 | 4,78 | **gagal di terang** |
| Teks redup Angka/Media/Aplikasi / latar | 2,61 | 3,00 | **gagal di keduanya** |
| Placeholder / kolom ketik | 3,00 | 3,88 | **gagal di keduanya** |
| Segitiga arah / sumur | 2,12 | 3,21 | **gagal di terang** (komponen 3:1) |
| Ikon putih / Power oranye | 3,03 | 3,03 | lulus untuk ikon besar; teks kecil di atas oranye dilarang |

Konsekuensi: nilai mockup tidak boleh dipakai apa adanya. Perbaikan wajib sebelum rilis: gelapkan label mono dan teks redup di mode terang, terangkan teks redup dan placeholder di graphite, naikkan kontras segitiga arah, dan jangan menaruh teks kecil di atas oranye. Setelah disesuaikan, semua pasangan teks harus ≥4,5:1 dan ikon/tanda arah ≥3:1 (tes unit).

**Prinsip khusus konsep A**
1. Dekorasi harus fungsional: tanda tick = petunjuk gestur putar/seek (Fase 2) atau skala volume, bukan hiasan kosong; bayangan bawah = penanda tombol dapat ditekan.
2. Tekan terlihat: tombol "masuk" (bayangan bawah menghilang, bergeser 2-4 dp) saat ditekan, dengan haptic; tombol nonaktif datar dan redup disertai alasan (UXR-005).
3. Aksen oranye hanya untuk Power dan status; tidak dipakai untuk dekorasi lain.
4. Label mono untuk istilah teknis; teks yang dibaca lama memakai sans.
5. Jangan meniru benda fisik sampai mengorbankan keterbacaan (kontras, target sentuh 48 dp, font 200%).

## 4. Persyaratan Fase 1 (urut dampak)

Setiap butir: **Sumber** · **Kriteria penerimaan** (dapat diperiksa) · **Perkiraan perubahan**.

### UXR-101 Tangga tonal dan penghapusan border
> **Diubah oleh keputusan Konsep A:** palet tonal biru-abu usulan awal di bawah digantikan oleh dua palet Konsep A (bagian 3A). Prinsip tetap: kedalaman dari nada dan bayangan, bukan border. Tes kontras dan penghapusan border tetap berlaku.

- Isi `surfaceContainerLowest..Highest` dengan nada berbeda tiap tingkat; `outlineVariant` untuk pemisah halus; `outline` hanya fokus/input. Titik awal gelap: background 0E1013, 15181C, 1B1F24, 23282E, 2B3138; `outlineVariant` 2E343B [H] belum diuji. Cabut `.border()` dari KeyButton, StatusChip, kartu pemilih TV; cabang `PaletteHc` mempertahankan border.
- Sumber: [B] audit; token M3 (NavigationBar `surfaceContainer`, kartu filled `surfaceContainerHighest`, chip outlined `outlineVariant` 1 dp).
- Penerimaan: (a) tes unit kontras: setiap pasangan teks/latar ≥4,5:1 dan ikon/komponen ≥3:1 (WCAG 1.4.3, 1.4.11) pada palet terang, gelap, dan kontras tinggi; (b) selisih antar-tingkat surface terukur ≥1,1:1; (c) render Robolectric layar Remote/Pengaturan/Pilih TV sebelum-sesudah dilampirkan; (d) jumlah `.border(` di komponen berkurang dan setiap sisa border punya alasan tertulis.
- Perkiraan: 60-100 baris di `Theme.kt`, `DesignTokens.kt`, `Components.kt` [H].

### UXR-102 Hierarki tombol dan komponen
- `NavRow` (judul, subjudul, chevron, 56 dp, kartu tonal) untuk Log, Panel uji, Tentang. `SecondaryAction` menjadi tonal tanpa border, lebar wrap. Pilihan 2-3 opsi memakai `SingleChoiceSegmentedButtonRow` 40 dp. `DangerAction` tonal/teks merah.
- Penerimaan: tidak ada `OutlinedButton` selebar layar di Pengaturan; tinggi total Pengaturan berkurang (ukur dengan render, target ≥15% lebih pendek) [H]; setiap kontrol tetap ≥48 dp area sentuh; TalkBack membaca status terpilih pada segmented (selected/Role).

### UXR-103 Skala tipografi
- Enam tingkat: title 22 Medium, titleMedium 16 Medium, body 14 Regular (line 20), bodySmall 12 Regular untuk subjudul/caption (`onSurfaceVariant`), label 13 Medium, labelSmall 11 Medium. Ganti `FontWeight.Bold` di `Theme.kt:55`. lineHeight dalam sp.
- Sumber: [B] default M3 (body 14/12, label Medium).
- Penerimaan: subjudul visibel lebih kecil dari judul baris; uji render pada fontScale 1,0, 1,3, 2,0 tanpa teks terpotong atau patah per huruf; tidak memakai sp untuk padding/tinggi. Perhatian: label ≥13 sp hanya diterima bila kontras terpenuhi (UXR-101).

### UXR-104 Hierarki bentuk
- extraSmall 8, small 12, medium 16, large 24, extraLarge 28; kapsul penuh hanya untuk aksi utama; hapus `RoundedCornerShape` manual.
- Penerimaan: tidak ada literal `RoundedCornerShape(` di `ui/` di luar token (cek skrip `audit-forbidden-patterns.sh`); tes token memeriksa urutan radius.

### UXR-105 Krom layar Remote
- Tinggi visual tombol 44 dp, area sentuh 48 dp; baris sistem ikon dengan label 12 sp; slot info 48 dp menjadi satu baris status 20 dp atau dipindah ke tooltip chip; panel PEEK ±202 dp menjadi ±120 dp; D-pad `coerceAtMost(320.dp)`, OK 112 dp.
- Sumber: [U]/[B] pengukuran audit (bilah atas 47, slot 48, navigasi 436, sistem 55, volume 55, panel ±202, jarak 40 dp).
- Penerimaan: pada layar 360×800 dp dan 411×915 dp, tinggi non-D-pad ≤40% tinggi aman [H]; D-pad ≥45% tinggi aman; tes `UiModelsTest` memisahkan tinggi visual dari target sentuh (≥48 dp tetap); tidak ada scroll pada layar normal; layar pendek tetap bisa digulir (tes yang ada tetap lulus).

### UXR-106 D-pad dan touchpad
- Cincin fill tonal tanpa border; segmen tekan tonal; diagonal celah 2 dp; OK fill `primaryContainer`; ikon panah 28 dp. Touchpad fill tonal radius 28 tanpa border, tinggi 300-340 dp, petunjuk 12 sp yang hilang setelah geser pertama; dua tombol 40 dp berjarak 12 dp dari tepi (sudah tidak menimpa tepi sejak tahap 2). Ikon touchpad/D-pad dibedakan jelas.
- Penerimaan: sentuhan di sudut cincin tetap bekerja (tes sentuh sudut ditambahkan; saat ini belum ada); area sentuh tiap arah ≥48 dp; petunjuk touchpad mengikuti mode (sudah ada).

### UXR-107 Bilah atas, Pengaturan, ikon, teks
- `IconButton` polos 40 dp untuk Kembali/Pengaturan; pemilih TV dan chip fill tonal 32 dp; saklar dikelompokkan dalam kartu tonal baris 56 dp dengan pemisah `outlineVariant`; header seksi 12 sp Medium kapital; satu keluarga ikon konsisten (ekspor 41 ikon ke XML, tanpa `material-icons-extended`); teks penjelas permanen dipindah ke tooltip/snackbar sekali; catatan Wi-Fi Samsung/LG jadi lencana "Segera hadir"; item developer disembunyikan dari onboarding rilis.
- Penerimaan: tidak ada teks penjelas permanen di layar Remote; semua string baru tanpa kata ganti (cek `gen-strings.py --check`); ukuran APK tidak bertambah >100 KB (cek `check-apk-size.sh`) [H].

### UXR-111 Token dan tema Konsep A (terang dan graphite)
- Dua `ColorScheme` + token tambahan (bezel, sumur, tepi tombol, tick, LED) yang tidak ada di Material; `AppTheme` memilih antara terang dan graphite mengikuti sistem (opsi Terang/Graphite/Sistem di Pengaturan; bawaan Sistem) [keputusan pemilik tertunda: lihat 3A dan bagian 9]. `PaletteHc` (kontras tinggi) dipertahankan dan tidak memakai bayangan sebagai pembeda.
- Penerimaan: tes unit kontras memakai tabel bagian 3A setelah koreksi; semua pasangan teks ≥4,5:1 dan komponen ≥3:1 pada terang, graphite, dan kontras tinggi; tidak ada warna literal di `ui/` di luar token.

### UXR-112 Tipografi: sans + mono
- Sans (Inter atau Roboto Flex, bila lisensi dan ukuran APK mengizinkan) untuk judul dan isi; JetBrains Mono (atau setara berlisensi terbuka) hanya untuk label kapital pendek (≤12 karakter). Mono tidak dipakai untuk kalimat.
- Penerimaan: lisensi font tercantum di `docs/third-party-licenses.md` dan lolos `check-licenses.py`; kenaikan ukuran APK ≤200 KB [H] (diukur `check-apk-size.sh`); label mono terbaca pada fontScale 2,0 tanpa terpotong; fallback ke font sistem bila font gagal dimuat.

### UXR-113 Komponen taktil
- `TactileKey` (tombol dengan gradien tipis, tepi bawah, bayangan, animasi masuk saat ditekan), `RockerKey` (tuas − / MUTE / + satu bilah), `ClickpadRing` (bezel, sumur, tick, segitiga arah, OK timbul), `StatusLed` (LED oranye dengan lingkar redup). Semua menggambar di Canvas/`drawBehind` tanpa gambar bitmap; target sentuh 48 dp tetap dan semantik TalkBack tidak berubah.
- Penerimaan: render Robolectric terang dan graphite; tes sentuh sudut cincin dan OK tetap lulus; animasi tekan ≤120 ms dan mati bila animator scale 0 (token `Motion` yang ada); kinerja: tidak ada alokasi `Brush` per frame (di-`remember`) [H] diperiksa lewat tinjauan kode.

### UXR-114 Penerapan ke layar
- Urutan: Remote (D-pad) → Remote (touchpad) → Jenis TV → Pengaturan → Pairing/Discovery → Log. Rancangan mockup layar selain Remote dibuat dalam gaya A sebelum dikodekan; layar teknis (Log, Pengaturan) memakai versi datar dari token yang sama tanpa efek timbul berlebihan.
- Penerimaan: setiap layar punya render sebelum-sesudah di `docs/ux/render/` dan lolos gerbang proyek.

### UXR-108 Aksesibilitas dan pengujian visual (lintas butir)
- Tambah: tes kontras palet, tes fontScale 2,0 untuk layar utama, render sebelum-sesudah tersimpan di `docs/ux/render/`, tes sentuh sudut D-pad, tes TalkBack untuk segmented/NavRow.
- Penerimaan: seluruh gerbang proyek hijau (`./gradlew test :app:lintDebug`, `audit-release.sh`, `test-scripts.sh`, `check-test-counts.py`, `gen-strings.py --check`).

## 5. Rencana Fase 2 (hipotesis; masing-masing butuh validasi sebelum dibangun)

Fase 2 dimulai hanya setelah Fase 1 diterima dan setelah pengujian saluran di TV nyata (lihat prasyarat). Butir ini memakai temuan riset dunia dengan tingkat keyakinan yang dicantumkan.

| ID | Butir | Dasar | Status bukti |
|---|---|---|---|
| UXR-201 | Permukaan sentuh gaya clickpad: geser arah + ketuk OK + gestur melingkar untuk seek/volume cepat pada satu permukaan | Red Dot: clickpad Siri Remote (lima arah + sentuh + cincin luar untuk FF/rewind); LG Magic Remote (pointer + scroll wheel) | [B] diakui desain; manfaat bagi Byremote belum terbukti [H] |
| UXR-202 | Layar Remote berlapis: lapisan inti (navigasi, volume, Back/Home, Power) dan lapisan kedua (angka, media, aplikasi) lewat sheet | Tren pengurangan tombol LG AI Magic Remote; SmartThings menyembunyikan pad angka di balik ikon "123" | [B] tren; **jumlah tombol ideal tidak terbukti** (klaim ditolak verifikasi) → tentukan lewat uji pengguna [H] |
| UXR-203 | Kustomisasi tombol (susun ulang/sembunyikan) dan profil per TV | SmartThings menyediakan tombol yang dapat diedit | [B] catatan peneliti; belum ada sumber primer kuat |
| UXR-204 | Layout adaptif: lanskap, tablet, lipat (batas lebar konten ~600 dp, dua panel) | Temuan audit internal (konten melebar penuh di layar lebar) | [B] kode; breakpoint resmi belum diverifikasi |
| UXR-205 | Profil haptic (ringan/sedang/mati) dan umpan hold-repeat | Temuan audit: haptic hanya saat lepas; belum ada sumber riset dunia (klaim haptic ditolak) | [H] |
| UXR-206 | Onboarding yang mendeteksi kapabilitas (IR emitter, Bluetooth, Wi-Fi) dan memilih jalur otomatis; jalan keluar "Pakai IR" saat TV tidak ditemukan sudah ada sejak tahap 2 | Audit alur pertama; klaim "Mi Remote onboarding sederhana" **ditolak** | [H] |
| UXR-207 | Widget layar utama dan Quick Settings tile untuk Power/Volume/Mute | PRD §QS tile ada; widget belum | [H] |
| UXR-208 | Evaluasi M3 Expressive (ButtonGroup, SplitButton, shape morphing) setelah verifikasi per-API pada versi Material3 yang dipakai | Material3 1.5.0 stabil (ringkasan halaman rilis terbaca sebagian); klaim "3.5 inkremental" **ditolak** | [H] perlu verifikasi API dan uji kontras; gerak Expressive tidak otomatis cocok untuk remote |
| UXR-209 | Opsi permukaan tembus pandang ala Liquid Glass | Android Central membandingkan M3E dan Liquid Glass | **Tidak direkomendasikan** sebelum uji keterbacaan di ruang gelap; risiko kontras |
| UXR-210 | Uji kegunaan 5-8 orang (tugas: pasang TV, ubah volume, ketik teks, ganti saluran) dan pengukuran waktu-ke-tugas | Seluruh peringkat dampak saat ini berbasis penilaian visual | Prasyarat validasi semua butir Fase 2 |

Prasyarat Fase 2 (di luar UI): lembar uji perangkat `S-01..S-21` dijalankan di TV Android nyata; masalah pencarian TV (`found=0`) dipahami; pairing dan sesi kontrol terbukti di perangkat. Tanpa itu, polesan UI tidak menjawab kekurangan terbesar aplikasi.

## 6. Metrik keberhasilan

| Metrik | Target | Cara ukur |
|---|---|---|
| Tinggi kontrol non-D-pad pada layar Remote | ≤40% tinggi aman (sekarang ±51-55% [U]); D-pad ≥45% | render Robolectric 360×800 dan 411×915 dp |
| Kontras teks / komponen | ≥4,5:1 / ≥3:1 di tiga palet | tes unit kontras |
| Layar utama pada fontScale 2,0 | tanpa teks terpotong, semua kontrol terjangkau | tes Compose |
| Target sentuh | ≥48 dp semua kontrol interaktif | tes ukuran + audit manual |
| Jumlah `.border(` dan `OutlinedButton` selebar layar | berkurang dan setiap sisa berdalih | pencarian kode dalam gerbang |
| Penilaian pengguna (Fase 2) | skor "modern" dan "ukuran pas" naik pada uji A/B 5-8 orang | UXR-210 |

## 7. Risiko dan mitigasi

| Risiko | Mitigasi |
|---|---|
| Menghapus border menurunkan kontras komponen non-teks | Tes kontras (UXR-101a); pertahankan border di kolom input dan `PaletteHc` |
| Tinggi visual 44 dp dengan sentuh 48 dp membingungkan tes lama | Pisahkan tinggi visual dari target sentuh di model dan tes (`UiModelsTest.kt:155-156`) |
| Skala tipografi 13/14 sp terlalu kecil bagi sebagian orang | Uji fontScale 1,3-2,0; mode "Ukuran tombol: Besar" tetap tersedia |
| Hex palet usulan buruk di layar nyata | Render + tinjau di perangkat sebelum dikunci; palet diubah di satu berkas token |
| Terlalu banyak perubahan sekaligus | Kerjakan berurutan UXR-101 → 107, render dan komit per butir |
| Bukti pesaing lemah | Jangan menyalin angka pesaing; pedoman M3 dan uji pengguna sebagai penentu |

## 8. Urutan kerja Fase 1

1. UXR-101, 103, 104 (token): satu perubahan di tema dan token; render layar utama.
2. UXR-102, 107 (komponen dan Pengaturan).
3. UXR-105, 106 (layar Remote, D-pad, touchpad).
4. UXR-108 (tes dan gerbang) berjalan di setiap langkah; dokumentasi render sebelum-sesudah.

Tiap langkah: komit lokal, gerbang penuh hijau, APK debug untuk dinilai pemilik di HP sebelum lanjut.

## 9. Pertanyaan terbuka untuk pemilik

1. ~~Arah gaya~~ **Terjawab 2026-11-19:** Konsep A dengan dua warna (terang dan graphite).
2. Seberapa ringkas yang diinginkan: pegangan nilai default tombol visual 44 dp, atau lebih besar untuk satu tangan/lansia?
3. Mode bawaan: mengikuti sistem (usulan) atau tetap graphite? Mode terang kini ada (Konsep A terang).
5. Layar selain Remote dalam gaya A (Jenis TV, Pengaturan, touchpad): dirancang dulu sebagai mockup sebelum dikodekan?
6. Font: bundel sans + mono (lisensi terbuka, tambah ±APK) atau gunakan font sistem dan hanya mono untuk label?
4. Apakah kustomisasi tombol (UXR-203) layak masuk v1.1 atau ditunda?

## 10. Keterlacakan

| Persyaratan | Temuan |
|---|---|
| UXR-101..104 | RISET-GABUNGAN A: "Tangga tonal dihapus", "Tipografi", "Bentuk" |
| UXR-105, 106 | A: "Skala dan ruang"; B temuan 1 (pola hibrida) |
| UXR-107 | A: "Bentuk, komponen, teks penjelas"; B temuan 2 (pengurangan tombol) |
| UXR-201, 202 | B temuan 1, 2; klaim jumlah tombol ditolak |
| UXR-111..114 | Keputusan pemilik 2026-11-19 (Konsep A, dua warna); mockup `docs/ux/mockup/konsep/`; hitung kontras di bagian 3A; B temuan 1 (cincin/clickpad diakui desain) |
| UXR-208, 209 | B temuan 7 (Liquid Glass); klaim M3E ditolak |
