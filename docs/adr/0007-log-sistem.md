# ADR 0007 — Log sistem lokal

Permintaan pemilik: fitur "log full system". Diartikan sebagai log lintas sistem yang bertahan setelah proses mati, dengan layar untuk melihat, menyaring, menyalin, membagikan, dan menghapus. Tetap lokal (PRD §15: tanpa jaringan, tanpa analitik).

| Keputusan | Alasan |
|---|---|
| Satu `DiagLog` dengan level DEBUG/INFO/WARN/ERROR; DEBUG hanya bila "Log rinci" dinyalakan (mati default) | Log rinci mencatat tiap tombol dan perintah; tidak semua orang menginginkannya |
| Redaksi tidak berubah dan berlaku di semua level (nama field sensitif, IP/MAC, token 6-hex, hex ≥32); karakter kontrol di nilai diganti spasi | Mencegah pemalsuan baris log lewat `\n` |
| Persistensi: dua berkas bergilir ≤1 MB di `filesDir/logs` (`LogFile`); ditulis di thread latar; dikecualikan dari backup (aturan backup sudah mengecualikan `file`) | Bertahan setelah crash; tidak membebani thread utama |
| Crash: hanya nama kelas + 6 frame (`CrashFormat`), **tanpa pesan pengecualian**; ditulis ke berkas sebelum proses mati; penangan bawaan tetap dipanggil | Pesan pengecualian bisa memuat data pengguna |
| `AppLog` dipisah dari `AppContainer` | Penangan crash tidak boleh membangun graf berat (Keystore, Room, Bluetooth), apalagi saat sedang crash |
| Bagikan lewat `FileProvider` (`cache/logs`, tidak diekspor) dengan pemilih sistem; papan klip dibatasi 200.000 karakter terakhir | Batas Binder ±1 MB; berkas memuat semuanya |
| Laporan memuat potret sistem (versi, SDK, model, izin, Wi-Fi/Bluetooth/IR, status saluran, pengaturan, flag) **tanpa** serial/ID perangkat/IP/MAC | Berguna untuk diagnosis tanpa mengidentifikasi |
| Layar menampilkan maks 500 baris terbaru; tingkat ditulis sebagai teks selain warna | Performa dan keterbacaan |

Batas yang jujur: isi log tidak dijamin bebas dari data pribadi pada versi mana pun; redaksi bersifat best-effort dan pengguna diingatkan memeriksa sebelum membagikan. Perilaku penulisan berkas pada perangkat nyata, sistem berbagi, dan ukuran log pada pemakaian panjang: PENDING-DEVICE.
