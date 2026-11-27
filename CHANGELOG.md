# Changelog
Format mengikuti Keep a Changelog; versi mengikuti SemVer.

## [Belum dirilis]
### Ditambahkan
- Verifikasi checksum dependensi Gradle (`gradle/verification-metadata.xml`), Dependabot, dan token CI read-only (riset standar global R06/R07).
- Log alasan proses sebelumnya berakhir (`process_exit`, ApplicationExitInfo) untuk mendiagnosis penghemat baterai OEM dan crash tanpa SDK pihak ketiga.
- Penjelasan mikrofon sebelum dialog izin sistem pada perintah suara.
- Lima tema warna (Biru terang, Biru gelap, Krem, Zamrud, Senja) dengan pemilih tema berpratinjau di Pengaturan; ikon status bar mengikuti tema yang dipilih.
- Fondasi repo dan modul `core-protocol` (framing, pairing, mesin Remote v2, parser TXT mDNS).
