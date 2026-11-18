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
