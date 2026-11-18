# Berkontribusi

## Aturan clean-room (wajib)
- Implementasi protokol ditulis dari spesifikasi/README/.proto publik. **Dilarang** menyalin kode dari:
  `mahmedraza1/TvRemoteApp` (tanpa lisensi), Atharok BtRemote dan turunannya (GPL-3.0+), samsungtvws ≥2.7.0
  dan IRremoteESP8266 (LGPL), vidaa-control (membundel sertifikat), maupun hasil dekompilasi APK.
- Setiap PR menyebut sumber rujukan yang dibaca.
- Dilarang: sertifikat/kunci pihak lain, manifest LG bertanda tangan, SDK analitik/iklan/crash-reporting,
  AccessibilityService, `QUERY_ALL_PACKAGES`, izin lokasi/kontak/SMS.

## DCO
Setiap commit memakai `Signed-off-by:` (`git commit -s`), artinya Anda menyatakan Developer Certificate of Origin 1.1.

## Kode IR
Kontribusi berkas IR dilepas **CC0-1.0** dan harus punya entri di `ir-db/PROVENANCE.json`
(`source`, `commit`, `license`). `scripts/check-ir-provenance.py` dijalankan di CI.

## Kualitas
`./gradlew testDebugUnitTest lintDebug` hijau, tanpa `!!`/`GlobalScope`/`Thread.sleep` di kode produksi,
tes memverifikasi perilaku (bukan implementasi), dan setiap bug punya tes regresi.
