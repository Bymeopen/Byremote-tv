# ADR 0010: Deviasi PRD-UIUX-v2 pada UXR-105, UXR-107, UXR-112, dan UXR-127

Status: diterima (2026-11-19). Menutup Fase 1 dengan deviasi yang tertulis, bukan diam-diam.

| Butir | PRD meminta | Yang dikerjakan | Alasan |
|---|---|---|---|
| 105 | D-pad ≥45% dan kontrol non-D-pad ≤40% tinggi aman | cincin 300-320 dp (±39% tinggi 800 dp), tinggi visual tombol 44 dp dengan area sentuh 48 dp; kriteria diganti dengan geometri terukur (tes `remoteGeometry...`) | kriteria PRD saling bertentangan: cincin ≤320 dp pada layar 800 dp tidak bisa ≥45%; sisa tinggi dipakai panel ketik, baris tombol, volume |
| 107 | `IconButton` polos 40 dp untuk Kembali/Pengaturan; tanpa teks penjelas permanen di Remote; ikon diekspor ke XML | tombol Kembali/Pengaturan memakai tombol taktil (sesuai mockup Konsep A yang dipilih pemilik); satu baris status IR tetap ada ("IR: perintah dikirim tanpa konfirmasi dari TV"); ikon tetap path manual yang konsisten, tanpa dependensi | mockup terpilih bertentangan dengan butir literal; baris status IR adalah informasi fungsional satu baris (mencegah salah paham "tombol rusak"); ekspor XML tidak menambah nilai |
| 112 | sans + mono bundel bila lisensi/ukuran memadai | font sistem (sans) + `FontFamily.Monospace` sistem; tanpa font bundel | tidak ada kebutuhan yang terbukti; menghindari kenaikan APK dan beban lisensi; fallback otomatis; label mono diuji pada fontScale 2,0 |
| 127 | dua baris tautan buka URL | **tidak dikerjakan**: URL repositori resmi tidak ada di aplikasi | tidak mengarang URL; butuh keputusan pemilik. Butir dihitung 0,5 |
| 120 | izin pencarian terhubung | jalur UI+VM tersambung; daftar izin kosong selama `targetSdk` 36 | `ACCESS_LOCAL_NETWORK` hanya berlaku bagi target SDK ≥37 (dokumentasi resmi); aktif otomatis saat target dinaikkan (FR-SET-003); perilaku nyata PENDING-DEVICE |
