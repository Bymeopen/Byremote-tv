# Ringkasan perbaikan review lanjutan (27 November 2026)

Empat reviewer independen (UI Remote, tema dan ikon, build/keamanan/dokumen, tes/logika) menghasilkan laporan di folder ini. Temuan diverifikasi sebelum diperbaiki.

## Diperbaiki (dengan tes; tes regresi baru dipastikan gagal pada kode lama bila perlu)
| Area | Temuan | Perbaikan |
|---|---|---|
| Build | Kunci debug di-ignore git sehingga build debug/CI di mesin lain gagal | Fallback ke keystore debug bawaan AGP bila `signing/debug.keystore` tidak ada; README diluruskan (kunci PRIVAT, tidak dikomit) |
| Build | `debug-version-code.txt` hilang/rusak: pesan buruk, nilai ≤0 diterima | Pesan galat jelas, nilai harus bilangan bulat ≥ 1 |
| Audit | `audit-release.sh` hanya APK tak bertanda tangan | Memakai `app-release.apk` bila ada dan memanggil `verify-signing.sh --release` |
| CI | `gen-icons.py --check` tidak dijalankan | Ditambahkan di `ci.yml` |
| Dokumen | Klaim salah: kunci debug "di repositori", "idle 5 menit", "dua komponen diekspor", "log tidak memuat", clipboard | Dikoreksi (`security-posture.md`, `signing/README.md`, `SECURITY.md`, draf privasi/Play) |
| Privasi | Suara lewat Bluetooth/IR memakai `SpeechRecognizer` sistem (audio bisa diproses penyedia) | Diungkapkan di draf kebijakan privasi dan Data safety (kode belum diubah, lihat "Belum") |
| UI | Terputus + mode touchpad: touchpad tanpa jalan kembali | Saat terputus D-pad dipaksa tampil; tes |
| UI | Banner terputus bisa menyempit di 320 dp/font besar | Teks di atas, aksi di bawah pada <360 dp atau font ≥1,3x |
| UI | Draf lama bisa terkirim ulang setelah tersambung | Draf dikosongkan setelah kirim; satu jalur `send()`; penjaga kemampuan di `AppViewModel.sendText`; tes |
| Tema | Tombol teks dialog gagal kontras pada Biru terang/Krem/Zamrud | `Themes.containerHigh` memilih wadah yang terbaca; tes lintas semua tema |
| Tema | Garis fokus kolom ketik <3:1 pada Krem/Zamrud | Memakai warna aksen; tes |
| Tema | Pemilih tema memecah nama di 320 dp/font besar | Satu kolom pada <380 dp atau font ≥1,3x; `selectableGroup`; tes yang gagal bila kembali ke dua kolom |
| Tema | `window_bg` tidak sama dengan palet (kilatan putih) | Disamakan dengan `Palette.LIGHT/DARK` |
| Pencarian TV | Verdict menuduh `seen_but_unresolved` pada pencarian singkat | Urutan prioritas diperbaiki; 4 tes prioritas baru |
| Pencarian TV | Hitungan resolve naik sebelum alamat dipilih, tanpa cadangan ke `host`, multicast lock bisa bocor | `HostChoice` murni + tes, cadangan alamat, log `nsd_resolve_no_address`, lock dilepas di `finally` |
| Tes | Persistensi tema tak diuji; HC/keunikan/mix/preview lemah; SizeMatrix hanya `assertExists` | Tes persistensi + fallback tema tak dikenal, tes tambahan `ThemesTest`, `visible = true` pada 5 ukuran tak menggulir |
| Skrip | Regex pola terlarang bisa dilewati (spasi, huruf kecil, listener clipboard) | Diperketat, 4 kasus uji baru; entri mutasi usang diperbarui |

## Belum diperbaiki (perlu perangkat, keputusan pemilik, atau di luar lingkup ini)
- `REMOTE_FIXED_ROWS_DP=300` meleset ±56 dp menurut hitungan reviewer; butuh pengukuran di perangkat/emulator.
- Snackbar di 112 dp dari atas bisa menutupi bagian atas cincin pada layar sangat pendek dan di mode dua panel selama 1 detik.
- Dugaan ketukan di zona OK memicu OK dan arah sekaligus (`Dpad.kt`), dan zona TalkBack <48 dp pada cincin <155 dp: perlu uji perangkat.
- Suara jalur Bluetooth/IR tanpa `PREFER_OFFLINE`: keputusan pemilik (offline saja bisa menurunkan akurasi/ketersediaan).
- Kontras minor: bulatan sakelar mati pada tema gelap (2,4–3,0:1), tombol bahaya tonal pada Krem/Terang lama (4,10:1); pemilih tema tetap interaktif saat Kontras tinggi aktif.
- Jalur tanpa tes sama sekali: `TvSessionManager`, `AppViewModel`, `NsdDiscovery` (Android), `HidPlatformAdapter`, `IrTransmitterAdapter`, `AndroidCredentialStore`, service. Ini celah terbesar; tes sambungan Android perlu emulator/instrumentasi.
- `check-test-counts.py` bisa lulus dengan XML usang; `mutate.py` tidak dijalankan gerbang; `check-permissions.sh` tidak memeriksa `maxSdkVersion`; APK debug tidak diperiksa `check-manifest.py` (debuggable dan `ComponentActivity` uji, hanya untuk uji pribadi).
- `IconsTest` hanya SDK 34; validitas ikon di API 28 hanya dari pembacaan kode.
