# ADR 0005 — Identitas klien di Keystore dan R8

**Keputusan.** `AndroidCredentialStore` membuat kunci RSA 2048 non-exportable per TV di Android Keystore (sertifikat self-signed dibuat Keystore)
dan memakainya langsung untuk TLS client auth lewat `X509ExtendedKeyManager` sendiri. Apakah Conscrypt/JSSE menerima kunci Keystore untuk client auth ke TV
nyata **[Belum diverifikasi]** (Q-16, diuji di S-01). Bila gagal, fallback: kunci perangkat lunak terenkripsi dengan kunci Keystore
(`TODO(Q-16)`; butuh pembuat sertifikat X.509 sendiri atau pustaka, ukuran APK naik).

R8: shrink aktif, `-dontobfuscate`, aturan keep untuk field `GeneratedMessageLite`. Kebenaran runtime protobuf-lite di bawah R8 belum dijalankan tanpa perangkat.
