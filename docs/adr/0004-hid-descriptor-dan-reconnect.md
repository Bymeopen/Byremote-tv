# ADR 0004 — Descriptor HID dan kebijakan reconnect

**Konteks.** FR-BT-003 meminta (a) tersambung ulang ≤10 detik bila TV kembali ≤60 detik, dan (b) setelah 3 kegagalan berturut-turut berhenti
mencoba agresif dengan pesan "sambungkan dari menu Bluetooth TV". Dua syarat ini tegang: 3 percobaan dengan backoff minimum 2 detik habis dalam ±14 detik.

**Keputusan.**
1. Percobaan agresif: jeda 2 s, 4 s, 8 s (minimum 2 s karena Google TV dapat me-restart aplikasi saat `Configuration.keyboard` berubah [Komunitas]).
   Gagal ke-3 → `HidNotice.ReconnectGaveUp`, tujuan dilupakan, tidak ada percobaan lagi.
2. Setelah menyerah, koneksi **yang diinisiasi TV tetap diterima** (state REGISTERED menerima `CONNECTED`). Jalur ini yang diandalkan untuk "TV kembali ≤60 detik";
   apakah host benar-benar menyambung otomatis = PENDING-DEVICE (S-07). Bila S-07 menunjukkan H-02 tidak tercapai, tambahkan mode percobaan lambat (tidak diimplementasikan sekarang).
3. Descriptor: keyboard 8 byte tanpa output LED (ID 1), consumer 16-bit usage ≤0x03FF (ID 2), mouse relatif 4 byte (ID 3); profil `CONSUMER_ONLY` hanya ID 2.
   Disusun dari HID 1.11/Usage Tables dan divalidasi oleh parser item independen di tes; kecocokan dengan TV nyata = PENDING-DEVICE.
4. Status hanya dari callback; token generasi naik pada `start`, re-register, `stop`, dan pelepasan paksa; callback dengan token lama diabaikan.

**Konsekuensi.** Perilaku nyata (profil dinonaktifkan OEM, konflik `registerApp`, restart app TV) tidak terbukti oleh tes JVM.

## Pembaruan 2026-11-18 (review independen)

Review menemukan bahwa penundaan 8 detik tidak pernah terpakai dan urutan efektif setelah putus dari Connected adalah 2, 2, 4. Perilaku kini didefinisikan per episode
sambung ulang (`retryIndex`, direset oleh koneksi sukses atau perintah pengguna):

| Episode | Urutan | Menyerah |
|---|---|---|
| Putus dari Connected (TV keluar jangkauan) | tunggu 2 s, coba; gagal: tunggu 4 s, coba; gagal: tunggu 8 s, coba | pada kegagalan ke-3 (14 s penundaan ditambah hingga 3 timeout koneksi masing-masing 15 s) |
| Sambung awal oleh pengguna | coba langsung; gagal: tunggu 2 s, coba; gagal: tunggu 4 s, coba | pada kegagalan ke-3 |

Koneksi yang diinisiasi TV tetap diterima setelah menyerah. Dibuktikan dengan waktu virtual (JVM); kecocokan dengan TV nyata (S-07) tetap PENDING-DEVICE.

