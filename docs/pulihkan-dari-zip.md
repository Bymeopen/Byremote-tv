# Memulihkan proyek dari zip sumber

Setiap build pasangan menghasilkan dua zip di `dist/` (`scripts/make-source-zips.sh`, dipanggil `scripts/build-both.sh`):
- `byremote-tv-source-<kode>.zip`: seluruh proyek (Byremote + Probe + modul + docs + skrip), hanya berkas yang dilacak git. Tanpa keystore, `local.properties`, build, atau APK.
- `hidprobe-<versi>-source.zip`: Probe mandiri (hidprobe + driver-bthid + controller + core-protocol).

Membangun ulang: ekstrak zip, buat `local.properties` berisi `sdk.dir=/jalur/ke/Android/Sdk` (atau set `ANDROID_HOME`), lalu `./gradlew :app:assembleDebug :hidprobe:assembleDebug` (zip Probe: `./gradlew :hidprobe:assembleDebug`). Keduanya sudah dibuktikan terbangun dari zip hasil ekstrak (tanpa riwayat git).
Untuk melanjutkan di sesi baru: unggah zip penuh, lalu baca `CHANGELOG.md`, `PROGRESS.md`, dan `docs/`.
