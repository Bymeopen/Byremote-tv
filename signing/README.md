# Tanda tangan APK

## Build debug / uji
- Bila ada berkas **`signing/debug.keystore`** (alias `androiddebugkey`, sandi `android`), build debug memakainya. Berkas itu **PRIVAT milik pemilik dan di-ignore git (`*.keystore`); jangan dikomit**. Dengan berkas yang sama di tiap mesin build, tanda tangan APK uji sama, sehingga HP memperbarui tanpa mencopot dan pairing TV tidak hilang.
- Bila berkas itu tidak ada (clone bersih, CI), AGP memakai keystore debug bawaannya (`~/.android/debug.keystore`) dan build tetap berhasil. Tanda tangannya berbeda per mesin: HP yang sudah memasang build bertanda tangan lain harus mencopot dulu sekali.
- Mengapa tidak dikomit: bila kunci debug berada di repositori publik, siapa pun dapat menandatangani APK lain berpaket sama dengan `versionCode` lebih tinggi dan HP penguji akan menerimanya sebagai pembaruan sah (mewarisi data lama). Keystore uji cukup disalin manual ke mesin yang membangun APK uji.
- Sidik jari SHA-256 kunci uji yang berlaku SAAT INI (build 106 ke atas; cocokkan dengan `scripts/verify-signing.sh <apk>`): `B3:10:A1:32:12:D1:B2:E6:E0:2B:C5:E8:C6:04:9F:CF:92:2B:63:CE:CB:15:AB:33:85:62:E8:94:B9:EE:6B:23`. Kunci ini dibuat otomatis oleh AGP di kontainer baru pada 19 Desember 2026 (lihat insiden di bawah), bukan kunci debug "standar Android" yang beredar. Kunci LAMA (build ≤105, `04:74:F5:F3:6A:7E:03:35:A0:13:09:8F:A9:3D:CB:89:4E:05:F6:E9:18:5D:C0:5A:9A:FD:66:D7:7D:B8:FB:E3`, dibuat 18 November 2026) sudah hilang dan tidak berlaku lagi.
- APK debug bersifat `debuggable` dan memuat komponen uji (`ComponentActivity` dari `ui-test-manifest`); hanya untuk uji pribadi, jangan dibagikan sebagai rilis.

## Build rilis
Kunci rilis dibuat dan disimpan pemilik (di luar repositori, dengan cadangan). Gradle membacanya dari variabel lingkungan:

```
BYREMOTE_KEYSTORE=/jalur/kunci-rilis.jks
BYREMOTE_KEYSTORE_PASSWORD=...
BYREMOTE_KEY_ALIAS=...
BYREMOTE_KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

Untuk Play Console, bangun bundel: `./gradlew :app:bundleRelease` (dengan variabel di atas) menghasilkan `app/build/outputs/bundle/release/app-release.aab`. Tanpa variabel, bundel tidak bertanda tangan dan tidak bisa diunggah. Pakai Play App Signing; kunci ini adalah kunci unggahan.

Tanpa variabel itu, `assembleRelease` menghasilkan `app-release-unsigned.apk` (tidak bisa dipasang; hanya untuk gerbang audit). Dengan variabel itu hasilnya `app-release.apk`; `scripts/audit-release.sh` memakai berkas itu bila ada dan menjalankan `verify-signing.sh --release` terhadapnya.
Membuat kunci: `keytool -genkeypair -v -keystore kunci-rilis.jks -alias byremote -keyalg RSA -keysize 4096 -validity 36500`.
Kunci hilang berarti pengguna tidak bisa memperbarui aplikasi; simpan cadangan terenkripsi di dua tempat.

Verifikasi: `scripts/verify-signing.sh <apk> [--release]` (skema tanda tangan, sidik jari, bukan kunci debug untuk rilis, SHA-256 berkas).

## Insiden 19 Des 2026: build 106–109 tidak bisa memperbarui build ≤105
Lingkungan build berganti (kontainer baru) dan `signing/debug.keystore` tidak ikut, jadi AGP membuat kunci debug baru (SHA-256 `B3:10:A1:32:12:D1:B2:E6:E0:2B:C5:E8:C6:04:9F:CF:92:2B:63:CE:CB:15:AB:33:85:62:E8:94:B9:EE:6B:23`), berbeda dari kunci lama (`04:74:F5:…`, lihat di atas; tidak lagi berlaku). Akibatnya HP yang memasang build ≤105 menolak pembaruan (tanda tangan berbeda) dan satu-satunya jalan adalah mencopot. Kunci lama hilang bersama kontainer lama dan tidak dapat dipulihkan.
Pencegahan: simpan `signing/debug.keystore` di luar kontainer (unggah kembali ke sesi baru sebelum membangun) dan cocokkan dengan `scripts/verify-signing.sh <apk>` sebelum mengirim APK.
