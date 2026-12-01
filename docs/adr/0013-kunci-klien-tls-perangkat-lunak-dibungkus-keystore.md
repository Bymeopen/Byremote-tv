# ADR 0013: Kunci klien TLS berupa kunci perangkat lunak yang dibungkus Android Keystore

Status: diterima (2026-12-01). Menutup Q-16 dan TODO di ADR 0005.

## Konteks
Identitas klien Remote v2 sebelumnya berupa kunci RSA 2048 di Android Keystore (tidak dapat diekspor). Uji nyata ke TV Polytron
(Android TV 14, Android TV Remote Service 7.00, port 6467 terbuka) dari dua HP Xiaomi menunjukkan jabat tangan TLS gagal dalam
60-300 ms, pada TLS 1.3 maupun TLS 1.2, dengan galat BoringSSL kelompok RSA (`error:04…`). Varian tanpa sertifikat klien memberi
alert TLS yang sah dari TV (`SSLV3_ALERT_HANDSHAKE_FAILURE`, kelompok SSL, `error:10…`). Artinya kegagalan ada pada operasi
penandatanganan RSA kunci Keystore di sisi HP, bukan pada TV. Klien Remote v2 lain yang berfungsi memakai kunci perangkat lunak
(androidtvremote2 di Python; kunal52/AndroidTvRemote di Java menonaktifkan AndroidKeyStore dengan sengaja).

## Keputusan
- Identitas baru: kunci RSA 2048 perangkat lunak + sertifikat X.509 v3 self-signed (SHA256withRSA) yang dibuat sendiri dengan penulis DER
  minimal (`SoftwareIdentity`, tanpa pustaka tambahan).
- Penyimpanan: `noBackupFilesDir/identities/tv-<id>.bin`, dienkripsi AES-256-GCM; kunci pembungkus AES-256 ada di Android Keystore
  (non-exportable) dan tidak ikut cadangan. Berkas rusak atau kunci pembungkus hilang: identitas dibuat ulang (TV dipasangkan ulang).
- Identitas lama di Keystore (alias per TV) tetap dipakai bila ada, supaya pairing yang sudah ada tidak putus.

## Konsekuensi
- Kunci privat klien ada di memori proses saat dipakai dan tersimpan terenkripsi di penyimpanan privat aplikasi: lebih lemah
  daripada kunci Keystore berbasis perangkat keras, setara klien Remote v2 lain. Dampak: seseorang dengan akses root ke HP bisa
  mengambil identitas klien dan memakainya ke TV yang sudah dipasangkan di jaringan yang sama.
- `allowBackup=false` dan `noBackupFilesDir` mencegah identitas ikut cadangan.
- Perlu dibuktikan di TV nyata: tes JVM membuktikan pairing penuh ke TV tiruan dengan identitas ini, bukan ke TV Polytron.
