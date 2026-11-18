# ADR 0001 — Struktur modul, namespace, dan urutan build

**Konteks.** PRD §9/§16 menetapkan modul `app`, `core-protocol`, `driver-*`, `data`, `ir-db`. Lingkungan kerja agent tidak punya
perangkat/emulator; JDK 21, Gradle, dan Android SDK dapat dipasang. Logika yang tidak butuh Android lebih cepat diuji di JVM.

**Keputusan.**
1. Namespace/paket: `id.byremote.tv` (dapat diganti pemilik sebelum rilis).
2. `core-protocol` adalah modul Kotlin JVM murni dengan protobuf **lite** (`protobuf-javalite`) agar kecil di APK (NFR-SIZE-01).
3. Mesin keadaan dan protokol dibuat **tanpa I/O** (pesan masuk → daftar balasan + event) sehingga dapat diuji tanpa soket/Android.
4. Versi Gradle 9.9.1, Kotlin 2.4.21, protobuf 4.36.2: stabil terbaru dari metadata Maven pada 2026-11-18.
5. Injeksi dependensi manual (tanpa Hilt/Koin) demi ukuran APK.
6. Modul `:host-tv` dan `:adb-shizuku` tidak dibuat di v1.

**Alternatif.** Satu modul `app` saja (ditolak: tes JVM lambat, batas lisensi/clean-room kabur).

**Konsekuensi.** Modul Android ditambahkan bertahap setelah toolchain AGP terverifikasi dapat membangun di lingkungan ini.
