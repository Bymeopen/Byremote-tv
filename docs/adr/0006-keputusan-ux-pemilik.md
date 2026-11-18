# ADR 0006 — Keputusan UX pemilik dan deviasi dari PRD

Keputusan pemilik (instruksi sesi, 2026-11-18) berada di atas PRD (AGENT_PROMPT §1 urutan 1).

| Keputusan | Efek |
|---|---|
| Teks UI **tanpa kata ganti** (Anda/kamu) | Kalimat pendek: apa yang terjadi + apa yang dilakukan. Teks galat wajib PRD §10 yang memuat kata ganti ("TV Anda" tidak ada; "Ponsel dan TV…" tanpa kata ganti) dipakai apa adanya. |
| Power: **tahan 0,5 detik** | Tap singkat tidak mengirim apa pun; ada umpan balik progres dan getar. Aksesibilitas: aksi kustom "Kirim Power" untuk TalkBack. |
| Volume fisik ponsel → TV: **mati default** | Sakelar di Pengaturan; hanya aktif saat layar Remote terlihat. |
| M6: **semua 9 layar** sekaligus | Tidak ada irisan bertahap. |
| Aksi notifikasi (Vol±/Play): **mati default** | **Menyimpang dari FR-QS-001** (notifikasi berisi Vol+/Vol−/Play/Pause/Putuskan). Notifikasi FGS tetap ada (syarat Android); "Putuskan" selalu ada; Vol±/Play muncul bila diaktifkan di Pengaturan. |

Konsekuensi: KT FR-QS-001 diuji pada kondisi sakelar aktif; `docs/traceability.md` mencatat deviasi ini.

## Pembaruan 2026-11-18 (contoh desain pemilik, tampilan awal)

Pemilik menilai tampilan awal "jelek, tidak sesuai ekspektasi" lalu memberi contoh desain (sepuluh layar, dark UI dengan aksen biru). Perubahan:

| Perubahan | Alasan |
|---|---|
| Palet mengikuti contoh: latar `#0F1014`, kartu `#161A1E`, permukaan `#202329`, aksen `#7CC4FF` (terang: padanan biru tua); palet kontras tinggi diselaraskan | Warna diambil dari piksel contoh; gerbang kontras (teks ≥4,5:1, garis ≥3:1; AAA untuk kontras tinggi) tetap lulus |
| `android:theme` NoActionBar ditetapkan (penyebab bilah hitam ganda berjudul nama aplikasi) | Tanpa tema, Android memakai tema bawaan dengan ActionBar; `check-manifest.py` kini menggagalkan manifest tanpa tema |
| Layar awal: indikator "Langkah n dari N", kartu pilihan (radio) + tombol "Lanjut", status pemancar IR, tautan Pengaturan/Log sistem/Tentang | Mengikuti contoh; log dan pengaturan kini terjangkau sebelum ada TV |
| Layar "Nama ruangan" dihapus; nama bawaan dipakai | Contoh menunjukkan 3 langkah; menutup temuan U-11 (FR-ONB-001 ≤3). Konsekuensi: ruangan tidak bisa diganti namanya saat onboarding |
| Teks contoh "TV apa yang kamu punya?" ditulis ulang "Jenis TV apa yang dipakai?" | Keputusan pemilik sebelumnya: teks UI tanpa kata ganti |
| Layar Remote: nama TV berupa pil, power netral (ikon merah), OK gelap bertulisan, tombol berlabel, volume di bawah dengan "Volume N", tab berlabel, keypad kode 1-2-3-A | Mengikuti contoh |
| Lapisan gerak (belum ada sebelumnya): sentuh berpegas, sorotan D-pad, transisi layar menurut arah, pemilihan kartu dan kolom kode beranimasi, bilah volume mulus, panel tumbuh lembut; semua ≤200 ms (`Motion`) | Keluhan "kaku dan belum fluid": aplikasi sebelumnya tanpa animasi sama sekali |

