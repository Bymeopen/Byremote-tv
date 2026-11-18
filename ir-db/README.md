Database IR offline untuk TV. Isi diimpor dari `flipperdevices/IRDB` (MIT, Copyright (c) Flipper Zero) lewat
`scripts/import-flipper-irdb.py`; alasan pemilihan sumber dan hasil impor ada di `docs/adr/0003-sumber-database-ir.md`.

- Setiap berkas di `tv/` wajib punya entri di `PROVENANCE.json` (`source`, `path`, `commit`, `license`); `scripts/check-ir-provenance.py` memeriksanya di CI.
- Teks lisensi: `LICENSES/flipperdevices-IRDB-MIT.txt`.
- Hanya berkas yang seluruh sinyal `parsed`-nya memakai protokol yang didukung encoder dan memuat Power + Vol_up yang diimpor.
