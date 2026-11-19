# ADR 0008: Tipografi Konsep A (enam tingkat, Medium, label mono)

Status: diterima (2026-11-19), mengubah batasan "tepat tiga tingkat" dari PRD v1 §10.1.

Konteks: audit UI menemukan hierarki rata (tiga ukuran 22/16/14, semua label Bold, subjudul sama besar dengan judul). PRD-UIUX-v2 (UXR-103/112) meminta skala lebih halus dan label mono kapital untuk Konsep A.

Keputusan: `TypeScale` = TITLE 22, SUBTITLE 16, BODY 14, LABEL 13, CAPTION 12, MONO 11 (`TypeScale.LEVELS`, urut menurun, berbeda). Bobot Medium (bukan Bold). Label tombol/status memakai `labelSmall` = mono sistem (`FontFamily.Monospace`) kapital, ≤12 karakter; kalimat dan judul sans sistem. Tidak ada font bundel (PRD-UIUX-v2 §3: bundel hanya bila lisensi, ≤200 KB APK, dan fallback terpenuhi; belum dievaluasi).

Alternatif: mempertahankan tiga tingkat (ditolak: tidak memecahkan hierarki); font bundel Inter/JetBrains Mono (ditunda: ukuran APK dan lisensi belum diukur).

Konsekuensi: tes `typographyHasExactlyThreeLevels...` diganti `typographyHasSixDistinctLevels...` dengan tujuan sama (urut menurun, tanpa duplikat, terkecil ≥11). Teks isi kini 14 sp (sebelumnya 16): terbaca pada fontScale 2,0 diverifikasi lewat tes layar (PENDING-DEVICE untuk keterbacaan nyata). Label mono ditampilkan huruf besar, sehingga tes yang mencari teks label harus memakai `uppercase()`; isi buatan pengguna (nama pintasan) tidak diubah (`monoCaps=false`).
