Database IR offline untuk TV. Isi diimpor dari `flipperdevices/IRDB` (MIT, Copyright (c) Flipper Zero) lewat
`scripts/import-flipper-irdb.py`; alasan pemilihan sumber dan hasil impor ada di `docs/adr/0003-sumber-database-ir.md`.

- Setiap berkas di `tv/` wajib punya entri di `PROVENANCE.json` (`source`, `path`, `commit`, `license`); `scripts/check-ir-provenance.py` memeriksanya di CI.
- Teks lisensi: `LICENSES/flipperdevices-IRDB-MIT.txt`.
- Hanya berkas yang seluruh sinyal `parsed`-nya memakai protokol yang didukung encoder dan memuat Power + Vol_up yang diimpor.

## AC (`ac-smartir/`)
Kode AC dari SmartIR (`smartHomeHub/SmartIR`, MIT; teks di `LICENSES/smartHomeHub-SmartIR-MIT.txt`) lewat `scripts/import-smartir-ac.py`: 396 model berformat Broadlink Base64 (28 berkas lain yang bukan Broadlink/Base64 dilewati). Satu berkas = satu model; satu kode per keadaan (mode/kipas/suhu), jadi aplikasi hanya meneruskan kode yang cocok. Pembawa 38 kHz diasumsikan (format Broadlink tidak menyimpannya). Berkas Flipper-IRDB AC (CC0, 13 berkas) pernah diimpor di build 86 lalu dihapus karena tidak cocok dengan AC uji dan diganti sumber yang lebih lengkap.
