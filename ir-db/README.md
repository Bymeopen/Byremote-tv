Database IR offline untuk TV. Isi diimpor dari `flipperdevices/IRDB` (MIT, Copyright (c) Flipper Zero) lewat
`scripts/import-flipper-irdb.py`; alasan pemilihan sumber dan hasil impor ada di `docs/adr/0003-sumber-database-ir.md`.

- Setiap berkas di `tv/` wajib punya entri di `PROVENANCE.json` (`source`, `path`, `commit`, `license`); `scripts/check-ir-provenance.py` memeriksanya di CI.
- Teks lisensi: `LICENSES/flipperdevices-IRDB-MIT.txt`.
- Hanya berkas yang seluruh sinyal `parsed`-nya memakai protokol yang didukung encoder dan memuat Power + Vol_up yang diimpor.

## AC (`ac/`)
Berkas AC dari `Lucaslhm/Flipper-IRDB` (CC0-1.0; teks di `LICENSES/Lucaslhm-Flipper-IRDB-CC0.txt`) lewat `scripts/import-flipper-ac.py`. README sumber menyatakan CC0 hanya untuk commit setelah 2319685, jadi hanya berkas yang pertama kali ditambahkan setelah commit itu yang diimpor (13 berkas; 156 berkas lama dilewati karena lisensinya tidak dinyatakan). Berkas AC memuat satu sinyal per keadaan; aplikasi hanya meneruskan sinyal rekaman.
