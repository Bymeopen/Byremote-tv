# ADR 0003 — Sumber database IR: flipperdevices/IRDB (MIT), bukan Lucaslhm/Flipper-IRDB (CC0)

**Konteks.** PRD FR-IR-004 mengizinkan Lucaslhm/Flipper-IRDB (CC0, hanya commit setelah 2319685) dan flipperdevices/IRDB (MIT, Q-17).
Pengukuran 2026-11-18 pada klon Lucaslhm/Flipper-IRDB (HEAD d126fb1): README menyatakan *"Commits prior to 2319685 are not covered"*.
Dengan `git log --follow`, hanya **3 dari 397** berkas `TVs/*.ir` yang seluruh riwayatnya setelah commit itu (ContinentalEdison, Grundig, Hotels):
tidak ada Samsung/LG/Sharp/TCL. Basis CC0 praktis tidak dapat dipakai untuk target pasar.

Q-17 dijawab: `flipperdevices/IRDB` (HEAD f7b15366521cc81ba11b341538f0097bddbb748b) memuat `LICENSE` **MIT, "Copyright (c) Flipper Zero"** untuk seluruh repo
(10.903 berkas di `database/`, 3.051 berkas TV).

**Keputusan.** Impor subset terkurasi dari `flipperdevices/IRDB` lewat `scripts/import-flipper-irdb.py` (≤8 berkas per merek, hanya berkas yang seluruh sinyal
`parsed`-nya memakai protokol yang didukung encoder dan punya Power + Vol_up). Setiap berkas punya entri `PROVENANCE.json` (sumber, path asal, commit, lisensi MIT);
teks MIT disimpan di `ir-db/LICENSES/`; NOTICE memuat atribusinya.

**Caveat [Belum diverifikasi].** Lisensi MIT milik repo; kami tidak dapat membuktikan bahwa setiap berkas di dalamnya bebas dari klaim pihak ketiga
(sebagian data mungkin turunan dari basis lain). Pemilik sebaiknya meninjau sebelum rilis stabil. Kode IR adalah data fungsional, tetapi ini bukan nasihat hukum.

**Hasil impor.** 85 berkas: Samsung 8, LG 8, Sharp 2, TCL 5, Hisense 8, Sony 8, Panasonic 4, Toshiba 8, Changhong 8, Skyworth 8, Philips 2, Haier 8, Konka 8.
**Polytron, Xiaomi, Aqua, Coocaa: 0 berkas** yang memenuhi syarat (R10 terwujud; mereka mengandalkan kontribusi komunitas).
Panasonic (Kaseikyo), TV RC6, dan RCA tidak dapat dipakai sebelum encoder-nya ditambah.
