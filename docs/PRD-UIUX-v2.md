# PRD: Perbaikan UI/UX Byremote TV (Fase 1) dan Rencana Fase 2

Status: draf untuk persetujuan pemilik. Tanggal: 2026-11-19. Pelengkap `docs/PRD.md` (fungsional) dan ADR 0006 (keputusan UX pemilik). Dasar bukti: `docs/ux/RISET-GABUNGAN.md` (bagian A audit internal dan pedoman Material 3, bagian B riset dunia).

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

## 4. Persyaratan Fase 1 (urut dampak)

Setiap butir: **Sumber** · **Kriteria penerimaan** (dapat diperiksa) · **Perkiraan perubahan**.

### UXR-101 Tangga tonal dan penghapusan border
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

1. Arah gaya: apakah gambar contoh "modern, berkelas" tersedia untuk menetapkan nada visual (warna aksen, kerapatan)? Tanpa itu, PRD memakai sistem tonal M3 netral-gelap.
2. Seberapa ringkas yang diinginkan: pegangan nilai default tombol visual 44 dp, atau lebih besar untuk satu tangan/lansia?
3. Mode terang: seberapa penting dibandingkan mode gelap (pengguna saat ini gelap)?
4. Apakah kustomisasi tombol (UXR-203) layak masuk v1.1 atau ditunda?

## 10. Keterlacakan

| Persyaratan | Temuan |
|---|---|
| UXR-101..104 | RISET-GABUNGAN A: "Tangga tonal dihapus", "Tipografi", "Bentuk" |
| UXR-105, 106 | A: "Skala dan ruang"; B temuan 1 (pola hibrida) |
| UXR-107 | A: "Bentuk, komponen, teks penjelas"; B temuan 2 (pengurangan tombol) |
| UXR-201, 202 | B temuan 1, 2; klaim jumlah tombol ditolak |
| UXR-208, 209 | B temuan 7 (Liquid Glass); klaim M3E ditolak |
