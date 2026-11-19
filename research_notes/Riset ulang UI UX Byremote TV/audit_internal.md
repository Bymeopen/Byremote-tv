# Audit internal visual Byremote TV: akar penyebab tampilan jadul, kaku, dan "besar-besar"

Catatan konvensi: bukti berupa file:baris (repo lokal, dibaca langsung) atau gambar (nama berkas di /root/.claude/uploads/f67111fa-.../). Tidak ada sumber web; audit ini murni internal. Konversi gambar: lebar tampil 900 px = 1080 px asli; dp = px_tampil x 1,2 / 2,469 = px_tampil x 0,486 (asumsi 395 dpi / 160). Cek silang: tinggi bilah atas terukur 97 px tampil = 47 dp, cocok dengan Sizes.MIN_TOUCH 48 dp, jadi asumsi wajar. Catatan: pengguna menyebut lebar ~410 dp; dengan asumsi ini lebar = 437 dp. Selisih ini TIDAK PASTI; semua angka dp hasil ukur gambar punya galat sekitar 5%. Angka dari kode (dp/sp) pasti.

## 1. Token desain: tipografi, bobot, tinggi tombol, radius, border, warna

### Takeaway
Token terlalu sedikit dan terlalu seragam: hanya 3 ukuran huruf (22/16/14 sp) yang dipetakan ke 15 peran Material, semua label Bold, satu radius 16 dp untuk semua bentuk, satu tinggi tombol 48 dp (55 dp terukur), dan seluruh tingkatan permukaan Material (surfaceContainer*) dibuat sama dengan satu warna, sehingga satu-satunya pemisah antar elemen adalah garis tepi 1 dp.

### Cited Findings
Tipografi (Theme.kt:52-63, DesignTokens.kt:107-111):
- TypeScale: TITLE 22 sp, BODY 16 sp, LABEL 14 sp. Tidak ada ukuran di bawah 14 sp dan tidak ada ukuran di antara 16 dan 22.
- Pemetaan: display*/headline*/titleLarge = 22 sp SemiBold; titleMedium/titleSmall = 16 sp SemiBold; bodyLarge/bodyMedium = 16 sp Normal; bodySmall = 14 sp Normal; labelLarge/Medium/Small = 14 sp BOLD. Tidak ada lineHeight, letterSpacing, maupun FontFamily khusus (font bawaan sistem).
- Akibat: semua teks penjelas (Hint, subjudul ListRow, kartu onboarding) memakai bodyLarge 16 sp (Components.kt:297, 311), sedangkan Material 3 baku memakai body 14/16 dengan caption 12. Judul baris (titleMedium 16 SemiBold) dan subjudul (bodyLarge 16 Normal) berukuran SAMA; hierarki hanya dari bobot (terlihat di gambar Pengaturan, "Tombol volume ponsel mengontrol TV" vs "Hanya saat layar Remote terbuka").
- Semua label tombol/chip/section = labelLarge = Bold (Components.kt:152, 243, 257, 263, 293). Bobot Bold pada 14 sp untuk label tombol dan label seksi ("Saluran", "Diagnostik") adalah penanda utama gaya berat/jadul.

Ukuran dan tinggi (DesignTokens.kt:113-123, SettingsModel.kt:28):
- KEY_HEIGHT 48, MIN_TOUCH 48, TOP_BAR 48, TV_CARD_MIN 72, SHEET_PEEK 72, DPAD_SEGMENT_MIN 64, DPAD_OK_MIN 72. Mode "Besar" = 48 + 16 = 64 dp (SettingsModel.kt:28).
- KeyButton: heightIn(min = max(height, 48)), ikon 24 dp, mode stacked memakai ikon 24 + XS 4 + teks + padding vertikal 4 (Components.kt:113-116, 150-152). Hasil terukur pada gambar: 55 dp untuk Kembali/Beranda/Menu/Suara DAN untuk tombol volume ikon-saja (113 px tampil).
- Semua tombol (PrimaryAction/SecondaryAction/DangerAction) memakai heightIn(min 48) dan di layar sekunder fillMaxWidth (Components.kt:256-272; Secondary.kt:75-82, 125-131, 175-178; Demo.kt:43-44). Terukur 55 dp pada gambar Pengaturan (Log sistem, Panel uji, Tentang, Hapus semua pasangan, 114 px tampil).

Radius (Theme.kt:65-71, DesignTokens.kt:100-104):
- Shapes: extraSmall sampai extraLarge SEMUA = RoundedCornerShape(16 dp). Tidak ada hierarki radius. Ditambah pil 999 (chip/pemilih TV) dan 20 dp hard-coded di panel (KeyboardSheet.kt:~115). Konsekuensi: switch, chip, dialog, kartu, dan tombol tampak satu "bentuk kotak bulat 16 dp" yang sama; tombol 55 dp dengan radius 16 dp terbaca seperti pil/kapsul kaku.

Border dan warna (Theme.kt:34-50, DesignTokens.kt:161-180):
- Palette.DARK: background 0F1014, surface 161A1E, primaryContainer 202329, outline 6F7A87, primary 7CC4FF. 
- Theme.kt:47-48 menyetel surfaceContainerLowest/Low/Container/High/Highest, surfaceBright = surface (SATU warna); surfaceVariant = background (Theme.kt:41); outlineVariant = outline (Theme.kt:45); secondary/tertiary = primary (Theme.kt:38-39). Jadi tangga tonal Material 3 sengaja dihapus.
- Kontras antar lapisan (dihitung): surface vs background 1,09:1; primaryContainer vs background 1,21:1; primaryContainer vs surface 1,11:1. Selisih ini nyaris tak terlihat, sehingga pemisahan hanya dari border outline (kontras outline vs background 4,35:1; vs primaryContainer 3,61:1). Garis tepi yang sengaja kontras tinggi (untuk WCAG) menjadi elemen visual dominan.
- Border 1 dp outline pada: KeyButton (Components.kt:120), PowerHoldButton (188), StatusChip (236), pemilih TV (RemoteScreen.kt:148), kartu onboarding (Onboarding.kt:144, 188, 247), OutlinedButton semua SecondaryAction, OutlinedTextField, DangerAction (271). 2 dp pada cincin D-pad (Dpad.kt:91), touchpad (TouchpadSurface.kt:51), kartu terpilih. Total 10 pemakaian .border/BorderStroke eksplisit dan 29 pemanggilan SecondaryAction (OutlinedButton) vs 17 PrimaryAction.
- Elevasi: tidak ada Card/elevation/shadow/surfaceContainer di kode UI (hasil grep di app/ui di luar theme; satu-satunya komponen M3 non-dasar adalah FilterChip di LogScreen.kt:70). Tidak ada tonal layering maupun bayangan.
- Switch memakai SwitchDefaults bawaan (Secondary.kt:141) dengan skema warna di atas; thumb tercentang gelap besar di atas track biru (terlihat di gambar Pengaturan).
- PaletteHc (DesignTokens.kt:182-200) memakai outline putih/hitam murni; aman untuk aksesibilitas tetapi menegaskan pola "semua dibatasi garis".

### Inferences
- Palet gelap 0F1014/161A1E/202329 yang meniru contoh desain pemilik secara nilai sudah netral dan layak; masalahnya bukan warna dasar melainkan hilangnya selisih tonal (1,1 sampai 1,2:1) dan penggantinya border.
- Ketiadaan ukuran 11-13 sp dan penggunaan 16 sp untuk teks pendukung menaikkan kepadatan visual 15-25% dibanding skala M3 baku (14/12) pada kalimat panjang. (Perkiraan, bukan pengukuran.)

### Gaps
- Tidak diverifikasi di perangkat bagaimana skala font sistem pengguna (fontScale) memengaruhi angka ini; screenshot tampak fontScale 1,0 tetapi tidak dapat dipastikan.
- Font keluarga yang dipakai (bawaan Roboto/OEM) tidak dapat dipastikan dari kode; gambar menunjukkan sans-serif netral.

## 2. Komponen dan layar: pola penyebab "jadul", dan hitungan tinggi layar Remote

### Takeaway
Pola dominan: setiap kontrol dibungkus kotak berborder 1 dp 55 dp, tombol sekunder = outline penuh lebar, semua label tebal, ikon 24-32 dp, dan banyak kalimat penjelas permanen; di layar Remote kromnya memakan sekitar 55% tinggi layar dan cincin D-pad selebar penuh layar (405 dp) menjadi elemen terbesar yang menekan semua yang lain.

### Cited Findings
Pola komponen:
- Satu komponen KeyButton melayani SEMUA tombol (ikon-saja, ikon+label, tombol kembali, tombol pengaturan, tombol tutup layar penuh, backspace/enter): kotak 16 dp, fill primaryContainer, border 1 dp outline, skala tekan 0,94 (Components.kt:107-120; Motion.PRESS_SCALE DesignTokens.kt:135). Bahkan tombol Kembali di bilah judul (Scaffold.kt:30) dan tombol Pengaturan di bilah atas Remote berupa kotak 48 dp berborder (gambar ac5b4a48, 3 gambar lain: kotak outline dengan ikon di pojok kiri atas).
- Tombol terpilih vs tidak terpilih di grup pilihan: PrimaryAction (isi biru penuh, 55 dp) vs SecondaryAction (outline) (Secondary.kt:149; LogScreen.kt:67). Hasilnya "papan tombol raksasa" untuk pilihan 2-3 opsi (Navigasi bawaan, Sensitivitas, Tema, Ukuran tombol pada gambar 8ef55e4b). Komponen yang tepat (SegmentedButton/pil segmen tinggi 40) tidak dipakai (grep: tidak ada SegmentedButton, NavigationBar, ModalBottomSheet).
- Ikon: 41 ikon dibuat manual dari string path SVG, 24x24, satu warna, tanpa varian bobot/isi (Icons.kt:1-54). Beberapa ambigu: TouchpadIcon = kotak kosong ("M3,4h18v16H3V4zM5,6v12h14V6H5z", Icons.kt:32) tampil sebagai persegi polos pada gambar 377ef12a (pojok kanan atas); tombol OK pada D-pad memakai teks bukan ikon, panah chevron tipis (Dpad.kt:133-134 ikon 32 dp). Ikon Home/Mic tampak abu pudar karena alpha 0,38 (gambar).
- Panel bawah (KeyboardSheet.kt:~115-160): panel permukaan berlapis, pegangan seret 40x4 dp, tombol keyboard 48 dp di pojok, baris 4 tab (KeyButton stacked 55 dp), kolom teks OutlinedTextField, dan teks status; semua ini permanen di layar Remote dalam mode PEEK (gambar 377ef12a: 1507-1920 px tampil = sekitar 200 dp).
- Teks penjelas permanen di Remote: "IR: perintah dikirim tanpa konfirmasi dari TV" (strings.xml:95; RemoteScreen.kt:120, slot min 48 dp, RemoteScreen.kt:112), "Geser untuk arah, ketuk untuk OK" (strings.xml:63), "Ketik untuk dikirim ke TV" (strings.xml:75), "Belum terhubung ke TV" (status di bawah kolom teks). Catatan: pesan terakhir muncul saat chip IR aktif; apakah ini benar sesuai semantik (IR memang tidak "terhubung") atau menyesatkan TIDAK PASTI, perlu dicek di logika state.
- Onboarding (gambar ac5b4a48): empat kartu berborder berisi judul 16 SemiBold + subjudul 16 + catatan (3 baris "Kontrol Wi-Fi Samsung/LG belum didukung (segera di v1.1)", strings.xml:118) + RadioButton; ada ruang kosong vertikal sekitar 400 px tampil (sekitar 195 dp) lalu tombol "Lanjut" penuh lebar 55 dp, dan 4 tautan teks di kaki ("Pengaturan", "Log sistem", "Tentang", "Mode uji tanpa TV (debug)"). Item pengembang tampil di layar pertama pengguna (kemungkinan sementara sampai tugas G; tidak dipastikan).
- Pengaturan (gambar 8ef55e4b dan 2e5f8679): daftar datar tanpa pengelompokan kartu; 3 saklar Saluran + 3 saklar lain masing-masing tinggi baris 64 dp (132 px tampil); baris "Log sistem", "Panel uji (debug)", "Tentang dan lisensi" berupa tombol outline penuh lebar 55 dp padahal aksinya navigasi (seharusnya baris dengan chevron); "Hapus semua pasangan" outline merah penuh lebar (DangerAction, Components.kt:268-273). Header seksi 14 sp Bold abu ("Saluran", "Diagnostik", "Lainnya", "Data"). Total isi sekitar 2 layar penuh untuk 14 pengaturan.
- Touchpad (gambar e3e2fd62): bidang 405 x 436 dp berborder 2 dp (TouchpadSurface.kt:51) berisi satu kalimat; tombol "perluas" dan "ke D-pad" (masing-masing 48 dp, berborder) ditumpuk di pojok kanan atas dan menimpa garis tepi touchpad (terlihat: kotak tombol memotong border di x 653-867, y 327-424).

Hitungan tinggi layar Remote (mode D-pad, gambar 377ef12a; layar sekitar 972 dp = 2400 px / 2,469; angka terukur kecuali dinyatakan kode):
- Status bar sistem: 43 dp (terukur, tidak dihitung ke aplikasi); gesture bar bawah sekitar 24 dp.
- TopBar: 47 dp (88-185 px tampil; kode min 48, RemoteScreen.kt:145).
- Jarak antar anak Column: Spacing.S 8 dp x 5 = 40 dp (RemoteScreen.kt:109).
- Slot banner/info: min 48 dp (RemoteScreen.kt:112).
- Area navigasi: 327-1225 px tampil = 436 dp (weight 1f, mengambil sisa). Cincin D-pad: diameter 405 dp (side = min(lebar, tinggi), Dpad.kt:69); tombol OK 136 dp (okSize = 0,34 x side, Dpad.kt:70). Lebar cincin = lebar layar dikurangi padding 16 dp kiri-kanan.
- SystemRow (Kembali/Beranda/Menu/Suara): 55 dp. VolumeRow: 55 dp (+ progress bar dan "vol_label" hanya bila volume diketahui, RemoteScreen.kt:203-209).
- KeyboardSheet PEEK: sekitar 202 dp (1507-1922 px tampil).
- Jumlah non-D-pad: 47 + 48 + 55 + 55 + 202 + 40 = 447 dp. Area D-pad 436 dp = sekitar 45% dari tinggi layar penuh (972 dp), sekitar 49% dari tinggi aman (sekitar 905 dp). Berarti sekitar 51-55% layar diisi krom (bilah atas, info, dua baris tombol, panel).
- Untuk D-pad saja: diameter 405 dp mengisi 93% lebar layar; padahal tombol Kembali/Menu/Volume di bawahnya masing-masing hanya 55 dp, sehingga kontras ukuran tidak proporsional: satu objek raksasa melingkar di atas deretan kotak 55 dp.
- Cincin D-pad memiliki 4 garis pemisah diagonal 1 dp, border 2 dp, tombol OK berborder 1 dp, dan ikon chevron 32 dp pada fill 202329 di atas latar 0F1014 (Dpad.kt:88-97, 111): tiga lapis garis berbeda-ketebalan.
- Mode kompak: bila tinggi < 560 dp atau fontScale >= 1,5 area D-pad dipatok 240 dp dan kolom digulir (RemoteScreen.kt:107-124, 213-215). Pada layar ini tidak aktif.

### Inferences
- Rasio "ruang D-pad besar, krom besar" membuat tiap elemen tampak sama beratnya (semua berborder, semua 55 dp, semua Bold), sehingga mata tidak punya titik fokus; ini sumber utama kesan "besar-besar tidak ideal" dan kaku.
- Menurut angka, memotong tinggi tombol sistem/volume dari 55 ke 44 dp, panel dari 202 ke ~120 dp, dan slot info dari 48 ke 0-24 dp membebaskan sekitar 90-110 dp, yang bisa dipakai untuk memperkecil D-pad ke 320-340 dp tanpa mengurangi target sentuh (target 48 dp tetap bisa dicapai lewat area sentuh tak terlihat).
- Anggapan: target sentuh 48 dp (NFR-A11Y-01) dipakai sebagai tinggi VISUAL, padahal bisa dipisah antara area sentuh dan tampilan (pada Compose lewat minimumInteractiveComponentSize atau padding sentuh).

### Gaps
- Tinggi tepat gesture bar dan status bar bergantung perangkat; nilai 24 dp diperkirakan dari gambar.
- Tidak dapat menguji dengan fontScale lain atau mode Besar (tombol 64 dp): hitungan di atas hanya untuk Standar; mode Besar akan menambah 16 dp x 2 = 32 dp krom (hitungan dari kode, tidak diukur).
- Layar Log, Shortcuts, TouchpadFullScreen tidak ada gambar; pernyataan tentang layar itu hanya dari kode (LogScreen.kt:67-80 memakai PrimaryAction/SecondaryAction dan FilterChip bawaan).

## 3. Tangkapan layar nyata: yang terlihat tidak ideal

### Takeaway
Pada kelima gambar, kesamaan visual (outline di mana-mana, tombol tinggi sama, tombol sekunder lebar penuh) terlihat jelas; tiga masalah paling kentara: bidang touchpad/D-pad raksasa berborder tebal, deretan tombol 55 dp berborder di bawahnya, dan layar Pengaturan/onboarding berisi tombol outline penuh lebar dan saklar berjarak lebar.

### Cited Findings
- e3e2fd62 (Remote, touchpad): bilah atas = pil pemilih TV ("IR" + panah, lebar 470 px) + chip "IR" bergaris biru + tombol power + tombol gear, semua berborder (tinggi 97 px = 47 dp); di bawahnya satu kalimat info 14 sp abu berdiri sendiri (jarak vertikal sekitar 70 dp antara bilah dan bidang). Bidang touchpad 835 x 898 px tampil (sekitar 405 x 436 dp), border 2 dp abu, tulisan "Geser untuk arah, ketuk untuk OK" 16 sp di tengah, dan dua tombol 48 dp bergaris menimpa pojok kanan atas. Baris Kembali/Beranda/Menu/Suara: Beranda dan Suara pudar (alpha 0,38) sehingga terlihat seperti rusak, padahal normal pada IR. Baris volume: tiga kotak lebar tanpa label, tombol mute memakai ikon coret. Panel bawah: pegangan seret, ikon keyboard di pojok, 4 tab berborder, kolom teks berborder, tulisan "Belum terhubung ke TV" terpotong di tepi bawah panel (teks menempel ke batas layar/gesture bar pada y 1890-1920).
- ac5b4a48 (pemilihan jenis TV): tombol kembali kotak berborder; "Langkah 1 dari 3" 14 sp Bold; judul 22 sp; empat kartu berborder 1-2 dp, kartu terpilih border biru 2 dp dan tint biru halus (Onboarding.kt:136-146), tinggi kartu 150-240 px tampil (73-117 dp); catatan "Kontrol Wi-Fi Samsung/LG belum didukung (segera di v1.1)" menjadi tiga baris di dalam kartu; ruang kosong besar; "Lanjut" biru penuh lebar 55 dp bersudut sangat bulat; tautan teks ganda di kaki (Pengaturan, Log sistem, Tentang) berwarna biru dan tautan debug di bawahnya, rata kiri berbeda dengan tiga di atasnya (tidak sejajar).
- 377ef12a (Remote, D-pad): cincin 405 dp, tombol OK 136 dp berborder, 4 garis diagonal; ikon chevron kecil dan tipis berselisih jauh dengan ukuran cincin; tombol di pojok kanan atas hanya kotak kosong (ikon touchpad) tanpa label sehingga tidak jelas fungsinya; sisa layar sama dengan e3e2fd62.
- 8ef55e4b (Pengaturan, atas): judul "Pengaturan" 22 sp dengan tombol kembali berborder; label seksi "Remote" 14 sp Bold abu dan label sub "Navigasi bawaan" 16 sp SemiBold hampir sama beratnya; pilihan Tombol arah/Touchpad sebagai dua tombol 55 dp (satu biru penuh, satu outline); saklar berjarak 64-66 dp per baris; deskripsi 16 sp ("Hanya saat layar Remote terbuka") sama ukurannya dengan judul baris; pilihan Sensitivitas (1,2,3), Tema (3), Ukuran tombol (2) semuanya tombol 55 dp, memakan sekitar 250 dp vertikal untuk 4 pilihan sederhana.
- 2e5f8679 (Pengaturan, bawah): sama; tiga tombol outline penuh lebar untuk navigasi (Log sistem, Panel uji (debug), Tentang dan lisensi), tombol destruktif outline merah; jarak seksi tidak konsisten (celah besar sebelum "Data").
- Seluruh gambar: warna aksen biru 7CC4FF hanya muncul di chip, tombol terpilih, saklar, dan teks tautan; sisanya abu-biru gelap datar; tidak ada hierarki kedalaman (tak ada kartu yang "terangkat").

### Inferences
- Ketidakidealan terbesar bukan dari satu elemen tetapi dari repetisi: ~22 kotak berborder pada satu layar Remote (4 bilah atas, 1 bidang, 4 sistem, 3 volume, 4 tab, 1 kolom teks, ikon keyboard, ditambah D-pad), semua dengan bobot visual sama.
- Pola ini lazim disebut "wireframe look": garis di mana-mana tanpa lapisan, terbaca seperti UI M2/2014 atau template generik.

### Gaps
- Tidak dapat memastikan apakah teks "Belum terhubung ke TV" benar terpotong atau hanya berhenti rapat dengan batas panel; gambar memperlihatkan teks mepet ke tepi bawah panel (kemungkinan terpotong oleh sheet, perlu dicek).
- Tidak ada gambar mode gelap-terang bandingan; gambar semua gelap.

## 4. Akar penyebab terurut menurut dampak visual (8-12 butir)

Format tiap butir: bukti, mengapa jadul/besar, usulan kode. Contoh teks UI tanpa kata ganti.

1. Garis tepi pada semua elemen karena tangga tonal dihapus (dampak tertinggi)
   - Bukti: Theme.kt:41, 45, 47-48 (semua surfaceContainer* = surface, surfaceVariant = background, outlineVariant = outline); Components.kt:120; Dpad.kt:91, 111; TouchpadSurface.kt:51; Onboarding.kt:144, 188, 247; kontras lapisan 1,09-1,21:1 (dihitung).
   - Mengapa: tanpa selisih tonal, hanya garis yang memisahkan; hasilnya wireframe, berat, kaku.
   - Usulan: isi tangga tonal gelap yang nyata. Contoh nilai awal (disetel di perangkat): background 0E1013, surfaceContainerLow 15181C, surfaceContainer 1B1F24, surfaceContainerHigh 23282E, surfaceContainerHighest 2B3138 (selisih sekitar 1,15-1,25:1 per tingkat, kumulatif 1,5:1 dari latar ke tertinggi); outlineVariant 2E343B untuk pemisah halus, outline tetap 6F7A87 hanya untuk fokus dan kolom input. Hapus .border() dari KeyButton/StatusChip/pemilih TV/kartu; ganti fill menurut peran. Pertahankan border hanya di PaletteHc (kontras tinggi) lewat cabang kondisi.

2. Tombol sekunder = OutlinedButton penuh lebar 55 dp di mana-mana
   - Bukti: Components.kt:260-264; 29 pemanggilan SecondaryAction vs 17 PrimaryAction; Secondary.kt:75-82, 125-131, 175-178; gambar 2e5f8679 (Log sistem, Panel uji, Tentang).
   - Mengapa: tombol outline lebar bertumpuk meniru gaya M2/lama; navigasi diperlakukan seperti aksi; membuat daftar pendek terasa panjang.
   - Usulan: komponen baru NavRow(title, subtitle?, chevron) tinggi 56 pada kartu tonal (surfaceContainerLow, radius 20) untuk Log sistem, Panel uji, Tentang dan lisensi; SecondaryAction diganti FilledTonalButton (fill surfaceContainerHigh, tanpa border, tinggi 40-44 dp, lebar wrap) kecuali di dialog; DangerAction jadi TextButton merah atau tonal merah 15% alfa, lebar wrap.

3. Pilihan 2-3 opsi memakai tombol penuh 55 dp (Primary vs Outlined)
   - Bukti: Secondary.kt:145-150 (ChoiceRow), LogScreen.kt:67; gambar 8ef55e4b (4 grup, sekitar 250 dp).
   - Mengapa: papan tombol raksasa, selected state terlalu mencolok (isi biru penuh).
   - Usulan: ganti dengan SingleChoiceSegmentedButtonRow M3, tinggi 40 dp, isi terpilih secondaryContainer (biru tua 1E3A55) bukan primary. Menghemat sekitar 15 dp per grup, ~60 dp di Pengaturan.

4. Kromium Remote terlalu tinggi: baris tombol 55 dp, panel 202 dp, slot info 48 dp; D-pad 405 dp
   - Bukti: perhitungan Bagian 2; Components.kt:113-116, 150-152; RemoteScreen.kt:112, 124; Dpad.kt:69-70.
   - Mengapa: setiap blok sama berat; D-pad satu-satunya elemen yang tumbuh menggantikan ruang kosong, sehingga tampil terlalu besar dibanding sisanya.
   - Usulan: KEY_HEIGHT visual 44 dp (area sentuh tetap 48 via padding tak terlihat); baris sistem 4 tombol ikon-saja dengan label 12 sp di bawah, tinggi 52 dp maksimum; slot info 48 dp diganti satu garis status 20 dp yang dilipat ke dalam chip bilah atas (tooltip "IR: tanpa konfirmasi dari TV"); batasi D-pad pada side maksimum 320 dp dan pusatkan (Dpad.kt:69 tambahkan .coerceAtMost(320.dp)); sisa tinggi dibagi menjadi jarak dan area kontrol media/volume. Target: D-pad 320 dp diameter, OK 112 dp (0,35).

5. Semua label Bold 14 sp, subjudul sama ukuran dengan judul
   - Bukti: Theme.kt:53-62 (labelLarge/Medium/Small Bold; titleMedium 16 SemiBold; bodyLarge 16); gambar 8ef55e4b.
   - Mengapa: bobot Bold merata menghilangkan hierarki; 16 sp untuk subjudul membuat daftar terlihat padat.
   - Usulan: skala 6 tingkat: title 22/Medium (500), titleMedium 16/Medium, body 14/Regular (lineHeight 20), bodySmall 12/Regular (subjudul, caption), label 13/Medium (500, bukan Bold), labelSmall 11/Medium untuk label ikon. Subjudul ListRow pakai bodySmall dengan warna onSurfaceVariant. Ganti FontWeight.Bold menjadi Medium di Theme.kt:55. Pertimbangkan font variabel (misal Inter/Roboto Flex) agar bobot 500 halus; belum diuji.

6. Satu radius (16 dp) dan satu bentuk untuk semua
   - Bukti: Theme.kt:65-71; Components.kt:107, 178, 256; KeyboardSheet.kt:~115 (20 dp).
   - Mengapa: tombol 55 dp x radius 16 menjadi kapsul-kaku; chip, kartu, tombol tampak identik.
   - Usulan: Shapes: extraSmall 8 (kolom/saklar), small 12 (chip), medium 16 (tombol kunci remote), large 24 (kartu/kelompok daftar), extraLarge 28 (panel/dialog); tombol aksi utama FULL (kapsul) hanya untuk tombol "Lanjut"; tombol remote persegi bulat 14-16 dengan fill tonal. Hapus RoundedCornerShape manual di komponen agar memakai MaterialTheme.shapes.

7. D-pad dengan border 2 dp + empat diagonal 1 dp + OK berborder + chevron tipis
   - Bukti: Dpad.kt:88-97, 111, 133-134; gambar 377ef12a.
   - Mengapa: tiga lapis garis pada satu objek; ukuran cincin terlalu besar dibanding ikon 32 dp (rasio 12:1); terlihat seperti diagram bukan tombol.
   - Usulan: cincin fill surfaceContainerHigh tanpa border; segmen tekan memberi highlight tonal (primary 16% alfa) bukan garis; hilangkan diagonal atau jadikan celah 2 dp antar segmen (gap putus pada latar); OK fill primaryContainer biru tua (1C3A57) dengan teks "OK" 20 sp Medium; ikon panah 28 dp dengan stroke tebal 2,5 (ganti chevron manual dengan path "keyboard_arrow" bobot 500). Tambahkan elevasi 1-2 dp di tombol OK lewat bayangan tonal.

8. Touchpad kotak raksasa berborder 2 dp dengan tombol menimpa pojok
   - Bukti: TouchpadSurface.kt:51, 75; RemoteScreen.kt:126-133; gambar e3e2fd62.
   - Mengapa: bidang kosong 405 x 436 dp berisi satu kalimat; tombol 48 dp berborder bertabrakan dengan border bidang.
   - Usulan: bidang fill surfaceContainerLow radius 28 tanpa border, kisi titik halus atau ikon sentuh pudar sebagai petunjuk; petunjuk "Geser untuk arah, ketuk untuk OK" diubah menjadi caption 12 sp yang hilang setelah geser pertama (disimpan di Settings); dua tombol diubah ke tombol ikon 40 dp tonal berjarak 12 dp dari tepi dalam bidang. Tinggi touchpad tetap 'weight' tetapi dibatasi (misal 300-340 dp) agar tombol lain tidak terlihat kecil.

9. Teks penjelas permanen dan catatan panjang
   - Bukti: strings.xml:63, 75, 95, 118; RemoteScreen.kt:112-122; Onboarding.kt:151; gambar ac5b4a48, 377ef12a.
   - Mengapa: 4 kalimat tetap di Remote dan catatan 3 baris di kartu onboarding; menambah kesan "aplikasi menjelaskan terlalu banyak".
   - Usulan: pindahkan info IR ke chip (long-press/tooltip) dan snackbar sekali; catatan kartu menjadi satu baris pendek dengan lencana "Segera" (contoh: "Wi-Fi Samsung/LG: segera hadir" 12 sp pada lencana tonal); placeholder kolom teks cukup "Ketik ke TV" (satu kata kerja, hilangkan "untuk dikirim"); sembunyikan "Belum terhubung ke TV" saat chip sudah menunjukkan saluran (hindari kontradiksi dengan IR).

10. Tombol Kembali/Pengaturan sebagai kotak 48 dp berborder dan bilah atas yang tidak seragam
   - Bukti: Scaffold.kt:30; RemoteScreen.kt:148-162; Components.kt:236; gambar semua.
   - Mengapa: tombol ikon di pojok memakai gaya sama dengan tombol aksi; pil pemilih TV, chip, power, gear berborder berbeda warna (abu, biru).
   - Usulan: IconButton polos 40 dp tanpa border (ripple lingkaran); pil pemilih TV fill surfaceContainerHigh tanpa border; chip saluran fill tonal berwarna (bukan border berwarna) tinggi 32 dp; power diberi satu-satunya aksen merah halus (fill error 12% alfa). TopAppBar judul di layar sekunder 22 sp Medium rata kiri tanpa kotak.

11. Switch dan daftar pengaturan datar tanpa pengelompokan
   - Bukti: Secondary.kt:137-141; Components.kt:303-314 (baris min 48 + padding 8 = 64 terukur); gambar 8ef55e4b, 2e5f8679.
   - Mengapa: baris 64 dp, header seksi kecil tanpa wadah; thumb gelap besar di track biru terasa berat.
   - Usulan: kelompokkan dalam kartu tonal (surfaceContainerLow, radius 24) per seksi, baris 56 dp, pemisah 1 dp outlineVariant inset 16; SwitchDefaults.colors dengan thumb putih/onPrimary kecil, track tercentang primaryContainer; header seksi 12 sp Medium huruf kapital kecil berwarna primary (contoh "SALURAN").

12. Ikon manual path, satu bobot, 24 dp semua, ambigu
   - Bukti: Icons.kt:1-54 (41 ikon), Icons.kt:32 (TouchpadIcon = kotak); gambar 377ef12a.
   - Mengapa: bentuk tidak seragam bobotnya (isi vs garis), kotak kosong tidak komunikatif.
   - Usulan: pakai satu keluarga ikon konsisten (Material Symbols Rounded, bobot 400, optical size 24) sebagai vector drawable atau dependensi material-icons-extended (kompromi ukuran APK; PRD menyatakan "tanpa dependensi ikon besar", Icons.kt:9, jadi ekspor 41 ikon yang dipakai saja ke XML). Ganti TouchpadIcon dengan "touch_app"; DpadIcon "gamepad".

### Inferences
- Urutan dampak 1-4 menentukan sekitar 70% persepsi (perkiraan; tidak ada uji pengguna). Butir 1, 2, 3, 6 murni di tingkat token/komponen dasar sehingga satu perubahan memengaruhi seluruh aplikasi dengan sedikit baris kode (kurang lebih 60-100 baris di Theme.kt, DesignTokens.kt, Components.kt).
- Risiko: menghapus border berpotensi melanggar NFR kontras komponen non-teks (3:1). Mitigasi: tangga tonal tidak memenuhi 3:1 dari latar; pertahankan border tipis hanya untuk kolom input dan fokus, dan cabang PaletteHc tetap memakai border; atau pastikan ikon/teks di atas fill memenuhi 3:1 (WCAG 1.4.11 mensyaratkan kontras batas hanya bila batas dibutuhkan untuk mengenali kontrol; ini pengetahuan umum, tidak diverifikasi dari sumber di sesi ini).
- Ada tes di controller (UiModelsTest.kt:155-156) yang menjamin keyHeightDp >= MIN_TOUCH; mengubah KEY_HEIGHT visual ke 44 perlu memisahkan nilai tinggi visual dari target sentuh agar tes ini tetap bermakna.

### Gaps
- Nilai hex tangga tonal dan ukuran sp usulan adalah titik awal rancangan, belum diuji kontras maupun di perangkat.
- Tidak ada data pengguna (analitik, uji kegunaan) untuk memastikan peringkat dampak; peringkat berdasarkan penilaian visual atas lima gambar.
- Usulan font baru dan bobot Medium belum diverifikasi ketersediaannya pada perangkat target (Android 8+?), belum dicek minSdk.
