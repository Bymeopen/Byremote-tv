# Tanda tangan APK

## Build debug / uji (`signing/debug.keystore`)
Keystore **debug standar Android** (alias `androiddebugkey`, sandi `android`) yang sengaja ada di repositori supaya semua build uji
memakai tanda tangan yang SAMA di mesin mana pun: HP bisa memperbarui APK uji tanpa mencopot (pairing TV tersimpan) dan tidak ada
konflik tanda tangan antar mesin build. Sidik jari SHA-256: `04:74:F5:F3:6A:7E:03:35:A0:13:09:8F:A9:3D:CB:89:4E:05:F6:E9:18:5D:C0:5A:9A:FD:66:D7:7D:B8:FB:E3`.

**Kunci ini publik. Jangan pernah dipakai untuk rilis.** Siapa pun bisa menandatangani APK dengan kunci ini, jadi APK ber-tanda-tangan debug hanya untuk
pengujian pribadi. Aplikasi rilis memakai kunci pemilik yang tidak masuk repositori.

## Build rilis
Kunci rilis dibuat dan disimpan pemilik (di luar repositori, dengan cadangan). Gradle membacanya dari variabel lingkungan:

```
BYREMOTE_KEYSTORE=/jalur/kunci-rilis.jks
BYREMOTE_KEYSTORE_PASSWORD=...
BYREMOTE_KEY_ALIAS=...
BYREMOTE_KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

Tanpa variabel itu, `assembleRelease` menghasilkan `app-release-unsigned.apk` (tidak bisa dipasang; hanya untuk gerbang audit).
Membuat kunci: `keytool -genkeypair -v -keystore kunci-rilis.jks -alias byremote -keyalg RSA -keysize 4096 -validity 36500`.
Kunci hilang berarti pengguna tidak bisa memperbarui aplikasi; simpan cadangan terenkripsi di dua tempat.

Verifikasi: `scripts/verify-signing.sh <apk>` (skema tanda tangan, sidik jari, bukan kunci debug untuk rilis, SHA-256 berkas).
