# ADR 0002 — `driver-atv` sebagai modul JVM murni; pin TOFU per koneksi

**Konteks.** Transport TLS, sesi pairing/kontrol, backoff, dan probe hanya butuh `java.*`/JSSE. Menjadikannya modul Android
memperlambat tes dan memaksa emulator/Robolectric tanpa manfaat.

**Keputusan.**
1. `driver-atv` = Kotlin JVM. Adaptor Android tipis (`NsdManager`, multicast lock, identitas Android Keystore) berada di `app`.
2. Verifikasi sertifikat memakai `PinningTrustManager` per koneksi: dengan pin hanya sidik jari SHA-256 yang sama diterima
   (berbeda → `TvIdentityChangedException`, `CloseCause.IDENTITY_CHANGED`, tidak ada reconnect otomatis); tanpa pin hanya saat
   pairing. Tidak ada `TrustManager` permisif global.
3. Mesin pesan (`core-protocol`) tidak mengenal I/O; sesi hanya merangkai soket dengan mesin.
4. Tes memakai TV palsu TLS (`MockTv`, BouncyCastle hanya di tes) yang menulis ulang rumus pairing secara independen.
5. `scripts/check-test-counts.py` menjamin setiap `@Test` dijalankan (JUnit 5 mengabaikan metode non-`Unit` secara diam-diam).

**Konsekuensi.** Perilaku TV nyata (port, wake 6465, counter IME YouTube) tetap PENDING-DEVICE; tes mock hanya membuktikan
konsistensi dengan spesifikasi yang kami baca, bukan dengan firmware TV.
